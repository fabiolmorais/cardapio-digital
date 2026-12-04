"use client";

import { Bike, PackageOpen } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { Button } from "@/components/ui/button";
import { useLogout } from "@/lib/auth/use-logout";
import { useRequiredSession } from "@/lib/auth/use-required-session";
import { messages } from "@/messages/pt-BR";

const t = messages.courier;

/**
 * O início do entregador depois do PIN (/entregador/inicio). Na D3.1 só confirma quem entrou e
 * em que restaurante; as viagens chegam na D3.2. Quem não é entregador vai para o painel.
 */
export function CourierHome() {
  const router = useRouter();
  const { status, session } = useRequiredSession();
  const { leaving, logout } = useLogout();
  const notCourier = status === "authenticated" && session.establishment.role !== "COURIER";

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
      <h1 className="text-2xl font-bold tracking-tight">{t.title}</h1>
      <section className="flex flex-col items-center gap-3 rounded-2xl border border-border bg-card px-6 py-10 text-center">
        <PackageOpen aria-hidden className="size-10 text-muted-foreground" />
        <p className="font-semibold">{t.noTrips}</p>
        <p className="text-sm text-muted-foreground">{t.noTripsHint}</p>
      </section>
      <div className="mt-auto flex flex-col gap-2.5">
        <Button variant="outline" size="xl" disabled={leaving} onClick={() => void logout()}>
          {leaving ? t.leaving : t.switchRestaurant}
        </Button>
      </div>
    </main>
  );
}
