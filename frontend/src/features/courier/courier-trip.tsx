"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { MapPin, Phone } from "lucide-react";
import { useState } from "react";
import { Button, buttonVariants } from "@/components/ui/button";
import { Dialog, DialogClose, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { clock } from "@/features/tabs/open-tabs";
import { formatCents } from "@/lib/format";
import { messages } from "@/messages/pt-BR";
import { cn } from "cn";
import {
  COURIER_DELIVERIES_KEY,
  deliverCourierStop,
  type CourierDeliveries,
  type CourierTripStop,
} from "./courier-api";
import { useWakeLock } from "./use-wake-lock";

const t = messages.courier.trip;

type Trip = NonNullable<CourierDeliveries["trip"]>;

/** O que receber na porta: "Receber em dinheiro, troco para R$ 100,00". */
function payText(stop: CourierTripStop) {
  if (!stop.payment) return "";
  const method = t.pay[stop.payment];
  return stop.changeForCents ? `${method}, ${t.change(formatCents(stop.changeForCents))}` : method;
}

/** O mapa do celular no pino do pedido (ou no endereço escrito, se o pino já foi apagado). */
function mapUrl(stop: CourierTripStop) {
  const query =
    stop.latitude != null && stop.longitude != null ? `${stop.latitude},${stop.longitude}` : (stop.address ?? "");
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(query)}`;
}

/**
 * A viagem em andamento (desenho "Entregador · Viagem em andamento"): as paradas na ordem, a próxima
 * em destaque, com o endereço, o que receber, o mapa e a ligação. "Entregue" pede confirmação (não dá
 * para desfazer: a comanda fecha e o cliente é avisado). A tela fica acesa durante a viagem.
 */
export function CourierTrip({ trip }: { trip: Trip }) {
  useWakeLock(true);
  const [confirming, setConfirming] = useState<CourierTripStop | null>(null);
  const done = trip.stops.filter((stop) => stop.status !== "OUT_FOR_DELIVERY").length;
  const next = trip.stops.find((stop) => stop.status === "OUT_FOR_DELIVERY");

  return (
    <>
      <div className="flex flex-col gap-1">
        <h1 className="text-2xl font-bold tracking-tight">{t.title(done, trip.stops.length)}</h1>
        <p className="text-sm text-muted-foreground">{t.since(clock(trip.dispatchedAt))}</p>
      </div>
      <ol className="flex flex-col gap-2.5">
        {trip.stops.map((stop, index) => {
          const open = stop.status === "OUT_FOR_DELIVERY";
          const current = stop.id === next?.id;
          return (
            <li key={stop.id}>
              <article
                aria-label={t.stopLabel(index + 1, stop.customerName)}
                className={cn(
                  "flex flex-col gap-2.5 rounded-2xl border border-border bg-card p-3.5",
                  current && "border-primary/50 ring-3 ring-primary/15",
                  !open && "opacity-60",
                )}
              >
                <div className="flex items-center gap-2.5">
                  <span
                    aria-hidden
                    className={cn(
                      "flex size-8 shrink-0 items-center justify-center rounded-full bg-secondary text-sm font-bold",
                      current && "bg-primary text-primary-foreground",
                    )}
                  >
                    {index + 1}
                  </span>
                  <span className="flex min-w-0 flex-1 flex-col gap-0.5">
                    <span className="font-semibold">{t.line(stop.customerName, stop.number)}</span>
                    <span className="text-sm text-muted-foreground">
                      {open ? stop.address : stop.finishedAt ? t.deliveredAt(clock(stop.finishedAt)) : ""}
                    </span>
                  </span>
                </div>
                {open && (
                  <>
                    {stop.reference && (
                      <span className="text-sm text-muted-foreground">{t.reference(stop.reference)}</span>
                    )}
                    <div className="flex items-center justify-between gap-3 rounded-xl bg-primary/15 px-3 py-2.5 text-sm font-semibold text-brand-text">
                      <span>{payText(stop)}</span>
                      <span className="font-mono tabular-nums">{formatCents(stop.totalCents)}</span>
                    </div>
                    <div className="flex gap-2">
                      <a
                        href={mapUrl(stop)}
                        target="_blank"
                        rel="noopener noreferrer"
                        className={cn(buttonVariants({ variant: "outline" }), "h-11 flex-1")}
                      >
                        <MapPin aria-hidden />
                        {t.map}
                      </a>
                      {stop.customerPhone && (
                        <a
                          href={`tel:+55${stop.customerPhone}`}
                          className={cn(buttonVariants({ variant: "outline" }), "h-11 flex-1")}
                        >
                          <Phone aria-hidden />
                          {t.call}
                        </a>
                      )}
                    </div>
                    <Button
                      size="xl"
                      className="bg-success text-white hover:bg-success/90"
                      onClick={() => setConfirming(stop)}
                    >
                      {t.deliver(stop.customerName)}
                    </Button>
                  </>
                )}
              </article>
            </li>
          );
        })}
      </ol>
      <p className="text-center text-sm text-muted-foreground">{t.awake}</p>
      <ConfirmDelivery stop={confirming} onClose={() => setConfirming(null)} />
    </>
  );
}

function ConfirmDelivery({ stop, onClose }: { stop: CourierTripStop | null; onClose: () => void }) {
  const queryClient = useQueryClient();
  const deliver = useMutation({
    mutationFn: (id: string) => deliverCourierStop(id),
    onSuccess: onClose,
    onSettled: () => queryClient.invalidateQueries({ queryKey: COURIER_DELIVERIES_KEY }),
  });
  return (
    <Dialog
      open={stop !== null}
      onOpenChange={(open) => {
        if (!open) {
          deliver.reset();
          onClose();
        }
      }}
    >
      <DialogContent showCloseButton={false} className="gap-4 rounded-3xl border border-border bg-card p-6 ring-0">
        {stop && (
          <>
            <DialogTitle className="text-xl font-semibold tracking-tight">
              {t.confirmTitle(stop.customerName)}
            </DialogTitle>
            <DialogDescription className="text-sm">
              {t.confirmText(formatCents(stop.totalCents), payText(stop))}
            </DialogDescription>
            {deliver.error && (
              <p role="alert" className="text-sm text-destructive">
                {deliver.error.message}
              </p>
            )}
            <div className="flex justify-end gap-2">
              <DialogClose render={<Button variant="ghost" className="h-11" />}>{t.back}</DialogClose>
              <Button className="h-11" disabled={deliver.isPending} onClick={() => deliver.mutate(stop.id)}>
                {deliver.isPending ? t.delivering : t.confirm}
              </Button>
            </div>
          </>
        )}
      </DialogContent>
    </Dialog>
  );
}
