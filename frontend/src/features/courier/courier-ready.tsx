"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { useNow } from "@/features/calls/call-queue";
import { formatDistance } from "@/lib/format";
import { messages } from "@/messages/pt-BR";
import { cn } from "cn";
import { assembleCourierTrip, COURIER_DELIVERIES_KEY, type CourierReadyOrder } from "./courier-api";

const t = messages.courier.ready;

/**
 * "Prontos para levar" (desenho "Entregador · Pedidos prontos"): com a opção do restaurante ligada, o
 * entregador escolhe os pedidos prontos e sai com eles. A ordem das paradas é a da lista (o mais antigo
 * primeiro); cada cliente recebe o aviso de saída, como na viagem montada no painel.
 */
export function CourierReady({ ready }: { ready: CourierReadyOrder[] }) {
  const queryClient = useQueryClient();
  const now = useNow();
  const [picked, setPicked] = useState<string[]>([]);
  const chosen = ready.filter((order) => picked.includes(order.id));
  const go = useMutation({
    mutationFn: () => assembleCourierTrip(chosen.map((order) => order.id)),
    onSuccess: () => setPicked([]),
    onSettled: () => queryClient.invalidateQueries({ queryKey: COURIER_DELIVERIES_KEY }),
  });
  const toggle = (id: string) =>
    setPicked((current) => (current.includes(id) ? current.filter((other) => other !== id) : [...current, id]));

  return (
    <>
      <div className="flex flex-col gap-1">
        <h1 className="text-2xl font-bold tracking-tight">{t.title}</h1>
        <p className="text-sm text-muted-foreground">{t.hint}</p>
      </div>
      <ul className="flex flex-col gap-2.5">
        {ready.map((order) => {
          const on = picked.includes(order.id);
          const minutes = order.readyAt ? Math.floor((now - Date.parse(order.readyAt)) / 60_000) : 0;
          return (
            <li key={order.id}>
              <label
                className={cn(
                  "flex min-h-18 cursor-pointer items-center gap-3 rounded-2xl border border-border bg-card p-3.5",
                  on && "border-primary/50 ring-3 ring-primary/15",
                )}
              >
                <Checkbox
                  className="size-5"
                  checked={on}
                  onCheckedChange={() => toggle(order.id)}
                  aria-label={t.pick(order.number, order.customerName)}
                />
                <span className="flex min-w-0 flex-1 flex-col gap-0.5">
                  <span className="font-semibold">{t.line(order.number, order.customerName)}</span>
                  <span className="text-sm text-muted-foreground">
                    {order.address} · {formatDistance(order.distanceMeters)}
                  </span>
                </span>
                <span className="shrink-0 text-sm text-muted-foreground">{t.since(Math.max(0, minutes))}</span>
              </label>
            </li>
          );
        })}
      </ul>
      <p className="text-sm text-muted-foreground">{t.order}</p>
      {go.error && (
        <p role="alert" className="text-sm text-destructive">
          {go.error.message}
        </p>
      )}
      <Button size="xl" disabled={chosen.length === 0 || go.isPending} onClick={() => go.mutate()}>
        {go.isPending ? t.going : chosen.length === 0 ? t.none : t.go(chosen.length)}
      </Button>
    </>
  );
}
