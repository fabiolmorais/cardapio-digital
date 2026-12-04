"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Bike, ChevronRight, Plus } from "lucide-react";
import { useCallback, useState } from "react";
import { Button } from "@/components/ui/button";
import { claimPairing, fetchCourierDevices, inviteFromHash } from "@/features/devices/device-api";
import { PairingScreen } from "@/features/devices/pairing-screen";
import { PinScreen } from "@/features/devices/pin-screen";
import { messages } from "@/messages/pt-BR";

const t = messages.courier;
const COURIER_DEVICES_KEY = ["courier-devices"] as const;

/**
 * A porta de entrada do app do entregador (/entregador, D3.1). O celular dele pode estar
 * vinculado a vários restaurantes, cada um com o seu cookie HttpOnly (que a página não lê):
 * - nenhum vínculo: o código para o gerente vincular como Entregador;
 * - com vínculos: a lista de restaurantes; tocando num, o PIN daquele restaurante (só aparecem os
 *   entregadores dele, e vínculo desfeito volta para a lista);
 * - "Vincular outro restaurante": o código de novo, com volta para a lista.
 *
 * Aberta pelo QR Code do gerente (/entregador#convite=...), primeiro usa o convite.
 */
export function CourierEntry() {
  const queryClient = useQueryClient();
  const [selected, setSelected] = useState<string | null>(null);
  const [adding, setAdding] = useState(false);
  const invite = useQuery({
    queryKey: ["courier-invite"],
    queryFn: claimInvite,
    retry: false,
    staleTime: Infinity,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });
  const devices = useQuery({
    queryKey: COURIER_DEVICES_KEY,
    queryFn: fetchCourierDevices,
    retry: false,
    refetchOnWindowFocus: false,
    enabled: !invite.isPending,
  });

  const recheck = useCallback(() => {
    setSelected(null);
    setAdding(false);
    void queryClient.invalidateQueries({ queryKey: COURIER_DEVICES_KEY });
  }, [queryClient]);

  if (invite.isPending) {
    return <p className="p-8 text-muted-foreground">{t.claiming}</p>;
  }
  if (devices.isPending) {
    return <p className="p-8 text-muted-foreground">{t.loading}</p>;
  }
  if (devices.isError) {
    return (
      <main className="mx-auto flex w-full max-w-md flex-col items-start gap-4 px-6 py-10">
        <p role="alert" className="text-destructive">
          {t.loadError}
        </p>
        <Button variant="outline" size="xl" onClick={recheck}>
          {t.retry}
        </Button>
      </main>
    );
  }
  const linked = devices.data;
  if (adding || linked.length === 0) {
    return (
      <PairingScreen
        onLinked={recheck}
        inviteFailed={invite.isError}
        subtitle={t.pairingSubtitle}
        onCancel={linked.length > 0 ? { label: t.cancelPairing, onClick: () => setAdding(false) } : undefined}
      />
    );
  }
  const current = linked.find((device) => device.device.id === selected);
  if (current) {
    return (
      <PinScreen
        current={current}
        courierDeviceId={current.device.id}
        onBack={() => setSelected(null)}
        onDeviceLost={recheck}
      />
    );
  }

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-md flex-col gap-6 px-6 pt-10 pb-8">
      <div className="flex items-center gap-2.5">
        <span className="flex size-10 items-center justify-center rounded-xl bg-primary/15 text-brand-text">
          <Bike aria-hidden className="size-5" />
        </span>
        <span className="font-semibold">{messages.app.name}</span>
      </div>
      <div className="flex flex-col gap-1">
        <h1 className="text-2xl font-bold tracking-tight">{t.restaurants}</h1>
        <p className="text-muted-foreground">{t.restaurantsHint}</p>
      </div>
      <ul className="flex flex-col gap-2.5">
        {linked.map((device) => (
          <li key={device.device.id}>
            <button
              type="button"
              aria-label={t.enter(device.establishmentName)}
              onClick={() => setSelected(device.device.id)}
              className="flex min-h-16 w-full items-center gap-3 rounded-2xl border border-border bg-card px-4 py-3 text-left transition-colors hover:bg-secondary focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
            >
              <span className="flex min-w-0 flex-1 flex-col">
                <span className="truncate font-semibold">{device.establishmentName}</span>
                <span className="truncate text-sm text-muted-foreground">
                  {messages.pin.linkedAs(device.device.name)}
                </span>
              </span>
              <ChevronRight aria-hidden className="size-5 shrink-0 text-muted-foreground" />
            </button>
          </li>
        ))}
      </ul>
      <Button variant="outline" size="xl" className="mt-auto" onClick={() => setAdding(true)}>
        <Plus aria-hidden />
        {t.addRestaurant}
      </Button>
    </main>
  );
}

/**
 * O convite do QR Code, se a página veio dele. Tira o segredo do endereço antes de usar e busca o
 * token; o cookie do vínculo chega na resposta. Sem convite, não faz nada.
 */
async function claimInvite(): Promise<boolean> {
  const found = inviteFromHash(window.location.hash);
  if (!found) return false;
  window.history.replaceState(null, "", window.location.pathname + window.location.search);
  const result = await claimPairing(found.id, found.secret);
  if (result.status !== "LINKED") throw new Error(messages.pairing.inviteFailed);
  return true;
}
