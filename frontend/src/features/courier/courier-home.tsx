"use client";

import { useQuery } from "@tanstack/react-query";
import { Bike, PackageOpen } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { Button } from "@/components/ui/button";
import { useLogout } from "@/lib/auth/use-logout";
import { useRequiredSession } from "@/lib/auth/use-required-session";
import { messages } from "@/messages/pt-BR";
import { COURIER_DELIVERIES_KEY, fetchCourierDeliveries, type CourierDeliveries } from "./courier-api";
import { CourierReady } from "./courier-ready";
import { CourierTrip } from "./courier-trip";

const t = messages.courier;
/** O entregador não recebe o tempo real da equipe: a tela confere as entregas a cada 15 s (e ao voltar). */
const REFRESH_MS = 15_000;

/**
 * O início do entregador depois do PIN (/entregador/inicio, D3.3): a viagem dele na rua; sem viagem,
 * os prontos para levar (se o restaurante deixa ele montar) ou "Nenhuma entrega com você agora". Quem
 * não é entregador vai para o painel.
 */
export function CourierHome() {
  const router = useRouter();
  const { status, session } = useRequiredSession();
  const { leaving, logout } = useLogout();
  const notCourier = status === "authenticated" && session.establishment.role !== "COURIER";
  const deliveries = useQuery({
    queryKey: COURIER_DELIVERIES_KEY,
    queryFn: fetchCourierDeliveries,
    enabled: status === "authenticated" && !notCourier,
    refetchInterval: REFRESH_MS,
  });

  useEffect(() => {
    if (notCourier) router.replace("/painel");
  }, [notCourier, router]);

  if (status !== "authenticated" || notCourier) {
    return <p className="p-8 text-muted-foreground">{t.loading}</p>;
  }

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-md flex-col gap-6 px-6 pt-10 pb-8">
      <div className="flex items-center gap-2.5">
        <span className="flex size-10 items-center justify-center rounded-xl bg-primary/15 text-brand-text">
          <Bike aria-hidden className="size-5" />
        </span>
        <span className="flex min-w-0 flex-col">
          <span className="truncate font-semibold">{session.establishment.name}</span>
          <span className="truncate text-sm text-muted-foreground">{t.hello(session.userName)}</span>
        </span>
      </div>
      <Deliveries data={deliveries.data} failed={deliveries.isError} retry={() => void deliveries.refetch()} />
      <div className="mt-auto flex flex-col gap-2.5">
        <Button variant="outline" size="xl" disabled={leaving} onClick={() => void logout()}>
          {leaving ? t.leaving : t.switchRestaurant}
        </Button>
      </div>
    </main>
  );
}

function Deliveries({ data, failed, retry }: { data?: CourierDeliveries; failed: boolean; retry: () => void }) {
  if (!data) {
    return failed ? (
      <div className="flex flex-col items-start gap-3">
        <p role="alert">{t.error}</p>
        <Button variant="outline" size="xl" onClick={retry}>
          {t.retry}
        </Button>
      </div>
    ) : (
      <p className="text-muted-foreground">{t.loading}</p>
    );
  }
  if (data.trip) return <CourierTrip trip={data.trip} />;
  if (data.canAssemble && data.ready.length > 0) return <CourierReady ready={data.ready} />;
  return (
    <>
      <h1 className="text-2xl font-bold tracking-tight">{t.title}</h1>
      <section className="flex flex-col items-center gap-3 rounded-2xl border border-border bg-card px-6 py-10 text-center">
        <PackageOpen aria-hidden className="size-10 text-muted-foreground" />
        <p className="font-semibold">{t.noTrips}</p>
        <p className="text-sm text-muted-foreground">{data.canAssemble ? t.noReady : t.noTripsHint}</p>
      </section>
    </>
  );
}
