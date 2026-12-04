"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { ChevronUp } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogClose, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { Badge } from "@/features/live/live-ui";
import { clock } from "@/features/tabs/open-tabs";
import { formatCents } from "@/lib/format";
import { messages } from "@/messages/pt-BR";
import { cn } from "cn";
import {
  DELIVERY_BOARD_KEY,
  dispatchDeliveryTrip,
  type DeliveryBoardCourier,
  type DeliveryBoardOrder,
  type DeliveryBoardTrip,
} from "./delivery-api";

const t = messages.panel.delivery.trip;

/**
 * "Montar a viagem" (desenho "Painel · Montar a viagem do entregador"): quem leva (o entregador que
 * está na rua aparece, mas só sai de novo quando voltar) e a ordem das paradas, que começa na ordem em
 * que os pedidos foram marcados. "Sair para entrega" manda todos de uma vez.
 */
export function TripDialog({
  orders,
  couriers,
  trips,
  open,
  onClose,
  onDispatched,
}: {
  orders: DeliveryBoardOrder[];
  couriers: DeliveryBoardCourier[];
  trips: DeliveryBoardTrip[];
  open: boolean;
  onClose: () => void;
  onDispatched: () => void;
}) {
  return (
    <Dialog open={open} onOpenChange={(next) => !next && onClose()}>
      <DialogContent
        showCloseButton={false}
        className="max-h-[calc(100dvh-2rem)] gap-[18px] overflow-y-auto rounded-3xl border border-border bg-card p-6 ring-0 sm:max-w-[520px]"
      >
        {open && <Body orders={orders} couriers={couriers} trips={trips} onDispatched={onDispatched} />}
      </DialogContent>
    </Dialog>
  );
}

function Body({
  orders,
  couriers,
  trips,
  onDispatched,
}: {
  orders: DeliveryBoardOrder[];
  couriers: DeliveryBoardCourier[];
  trips: DeliveryBoardTrip[];
  onDispatched: () => void;
}) {
  const queryClient = useQueryClient();
  const [stops, setStops] = useState(orders);
  const [courier, setCourier] = useState(couriers.find((c) => !c.tripId)?.id ?? null);
  const go = useMutation({
    mutationFn: () =>
      dispatchDeliveryTrip(
        courier!,
        stops.map((order) => order.id),
      ),
    onSuccess: onDispatched,
    onSettled: () => queryClient.invalidateQueries({ queryKey: DELIVERY_BOARD_KEY }),
  });

  function moveUp(index: number) {
    setStops((current) => {
      const next = [...current];
      [next[index - 1], next[index]] = [next[index], next[index - 1]];
      return next;
    });
  }

  return (
    <>
      <DialogTitle className="text-xl font-semibold tracking-tight">{t.title(stops.length)}</DialogTitle>
      <fieldset className="flex flex-col gap-2">
        <legend className="mb-2 text-sm text-muted-foreground">{t.who}</legend>
        {couriers.map((option) => {
          const trip = option.tripId ? trips.find((candidate) => candidate.id === option.tripId) : undefined;
          const busy = option.tripId != null;
          return (
            <label
              key={option.id}
              className={cn(
                "flex min-h-11 items-center gap-2.5 rounded-xl border border-input px-3 py-2.5",
                busy ? "opacity-60" : "cursor-pointer",
                courier === option.id && "border-primary/60",
              )}
            >
              <input
                type="radio"
                name="courier"
                className="size-4 accent-primary"
                checked={courier === option.id}
                disabled={busy}
                onChange={() => setCourier(option.id)}
              />
              <span className="flex-1 font-medium">{option.name}</span>
              <Badge tone={busy ? "warn" : "ok"}>{busy && trip ? t.busy(clock(trip.dispatchedAt)) : t.free}</Badge>
            </label>
          );
        })}
      </fieldset>
      {courier === null && (
        <p role="status" className="text-sm text-muted-foreground">
          {t.noneFree}
        </p>
      )}
      <div className="flex flex-col gap-2">
        <span className="text-sm text-muted-foreground">{t.stopsLabel}</span>
        <ol className="flex flex-col gap-2">
          {stops.map((order, index) => (
            <li
              key={order.id}
              className="flex items-center gap-2.5 rounded-xl border border-border bg-muted px-3 py-2.5"
            >
              <span
                aria-hidden
                className="flex size-7 shrink-0 items-center justify-center rounded-full bg-secondary text-[13px] font-bold"
              >
                {index + 1}
              </span>
              <span className="flex min-w-0 flex-1 flex-col">
                <span className="font-semibold">
                  nº {order.number} · {order.customerName}
                </span>
                <span className="text-[13px] text-muted-foreground">
                  {order.destination?.address ?? ""} · {formatCents(order.totalCents)}
                </span>
              </span>
              <Button
                variant="outline"
                size="icon"
                className="size-11 shrink-0"
                aria-label={t.moveUp(order.customerName)}
                disabled={index === 0}
                onClick={() => moveUp(index)}
              >
                <ChevronUp aria-hidden />
              </Button>
            </li>
          ))}
        </ol>
      </div>
      <DialogDescription className="text-sm">{t.note}</DialogDescription>
      {go.error && (
        <p role="alert" className="text-sm text-destructive">
          {go.error.message}
        </p>
      )}
      <div className="flex justify-end gap-2">
        <DialogClose render={<Button variant="ghost" className="h-11" />}>{t.back}</DialogClose>
        <Button className="h-11" disabled={courier === null || go.isPending} onClick={() => go.mutate()}>
          {go.isPending ? t.going : t.go}
        </Button>
      </div>
    </>
  );
}
