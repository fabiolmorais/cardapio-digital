"use client";

import { Check, MapPin } from "lucide-react";
import { useEffect, useState } from "react";
import { Choices } from "@/features/table/choices-line";
import { MesaNotice } from "@/features/table/mesa-notice";
import { formatCents } from "@/lib/format";
import { deliveryPage } from "@/messages/delivery.pt-BR";
import { cn } from "cn";
import { fetchDeliveryOrder, type DeliveryOrder } from "./storefront-api";

const t = deliveryPage.order;

/** O caminho da retirada e o da entrega (o "saiu" e o "entregue" são marcados no painel). */
const PICKUP_STEPS = ["RECEIVED", "ACCEPTED", "READY", "PICKED_UP"] as const;
const DELIVERY_STEPS = ["RECEIVED", "ACCEPTED", "READY", "OUT_FOR_DELIVERY", "DELIVERED"] as const;
/** De quanto em quanto tempo a página pergunta de novo, até o pedido terminar. */
const POLL_MS = 20_000;

const time = (iso: string) => new Date(iso).toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" });

/**
 * A página do pedido (/p/{token}, desenho "Delivery · Acompanhar"): os passos, a previsão, onde
 * retirar ou entregar, os itens, a taxa de entrega e o total. Até o tempo real do painel (D1.3), ela pergunta de novo a cada 20 s,
 * e para quando o pedido termina (retirado, recusado ou cancelado).
 */
export function OrderTracker({ token, initial }: { token: string; initial: DeliveryOrder }) {
  const [order, setOrder] = useState(initial);
  const finished = ["PICKED_UP", "DELIVERED", "REFUSED", "CANCELED"].includes(order.status);

  useEffect(() => {
    if (finished) return;
    const timer = setInterval(async () => {
      if (document.visibilityState !== "visible") return;
      const fresh = await fetchDeliveryOrder(token);
      if (fresh) setOrder(fresh);
    }, POLL_MS);
    return () => clearInterval(timer);
  }, [token, finished]);

  const stopped = order.status === "REFUSED" || order.status === "CANCELED";
  const delivery = order.kind === "DELIVERY";
  const steps: readonly string[] = delivery ? DELIVERY_STEPS : PICKUP_STEPS;
  const labels = delivery ? t.deliverySteps : t.steps;
  const current = steps.indexOf(order.status);
  const headline = delivery && order.status === "READY" ? t.headline.READY_DELIVERY : t.headline[order.status];

  return (
    <>
      <header className="flex flex-col gap-1">
        <span className="text-sm text-(--mesa-muted)">
          {order.establishmentName} · {t.placedAt(time(order.placedAt))}
        </span>
        <h1 className="text-3xl font-bold tracking-tight">{t.title(order.number)}</h1>
      </header>

      <section role="status" aria-live="polite" className="flex flex-col gap-2">
        <p className="text-xl font-semibold">{headline}</p>
        {order.readyBy && !finished && order.status !== "OUT_FOR_DELIVERY" && (
          <p className="text-(--mesa-muted)">
            {delivery ? t.readyByDelivery(time(order.readyBy)) : t.readyBy(time(order.readyBy))}
          </p>
        )}
        {order.status === "OUT_FOR_DELIVERY" && order.dispatchedAt && (
          <p className="text-(--mesa-muted)">{t.dispatchedAt(time(order.dispatchedAt))}</p>
        )}
      </section>

      {stopped ? (
        order.refusalReason && <MesaNotice tone="danger">{t.refusedReason(order.refusalReason)}</MesaNotice>
      ) : (
        <ol className="flex flex-col gap-0 rounded-3xl border border-(--mesa-stroke) bg-(--mesa-glass) p-4.5">
          {steps.map((step, index) => {
            const done = index <= current;
            return (
              <li
                key={step}
                className="flex items-center gap-3 py-2"
                aria-current={index === current ? "step" : undefined}
              >
                <span
                  className={cn(
                    "flex size-8 shrink-0 items-center justify-center rounded-full border",
                    done ? "border-transparent bg-(--brand) text-white" : "border-(--mesa-stroke) text-(--mesa-muted)",
                  )}
                >
                  {done ? (
                    <Check aria-hidden className="size-4" strokeWidth={3} />
                  ) : (
                    <span aria-hidden>{index + 1}</span>
                  )}
                </span>
                <span className={cn(done ? "font-semibold" : "text-(--mesa-muted)")}>{labels[step]}</span>
              </li>
            );
          })}
        </ol>
      )}

      {delivery && order.deliveryAddress && !stopped && (
        <section className="flex flex-col gap-2 rounded-3xl border border-(--mesa-stroke) bg-(--mesa-glass) p-4.5">
          <h2 className="font-semibold">{t.whereDelivery}</h2>
          <p className="flex items-start gap-2 text-sm text-(--mesa-muted)">
            <MapPin aria-hidden className="mt-0.5 size-4 shrink-0 text-(--brand-text)" />
            <span>
              {order.deliveryAddress}
              {order.addressReference && (
                <>
                  <br />
                  {t.reference(order.addressReference)}
                </>
              )}
            </span>
          </p>
        </section>
      )}

      {!delivery && order.pickupAddress && !stopped && (
        <section className="flex flex-col gap-2 rounded-3xl border border-(--mesa-stroke) bg-(--mesa-glass) p-4.5">
          <h2 className="font-semibold">{t.where}</h2>
          <p className="flex items-start gap-2 text-sm text-(--mesa-muted)">
            <MapPin aria-hidden className="mt-0.5 size-4 shrink-0 text-(--brand-text)" />
            {order.pickupAddress}
          </p>
        </section>
      )}

      <section className="flex flex-col gap-3 rounded-3xl border border-(--mesa-stroke) bg-(--mesa-glass) p-4.5">
        <h2 className="font-semibold">{t.items}</h2>
        <ul className="flex flex-col gap-2.5">
          {order.items.map((item, index) => (
            <li key={index} className={cn("flex gap-3 text-sm", item.canceled && "text-(--mesa-muted) line-through")}>
              <span className="flex flex-1 flex-col">
                <span>
                  {item.quantity}× {item.name}
                  {item.canceled && <span className="sr-only"> ({t.canceled})</span>}
                </span>
                <Choices of={item.choices} />
                {item.note && <span className="text-(--mesa-muted)">{item.note}</span>}
              </span>
              <span>{formatCents(item.unitPriceCents * item.quantity)}</span>
            </li>
          ))}
        </ul>
        {delivery && (
          <dl className="flex flex-col gap-1 border-t border-(--mesa-stroke) pt-3 text-sm text-(--mesa-muted)">
            <div className="flex justify-between">
              <dt>{t.subtotal}</dt>
              <dd>{formatCents(order.totalCents - order.deliveryFeeCents)}</dd>
            </div>
            <div className="flex justify-between">
              <dt>{t.deliveryFee}</dt>
              <dd>{order.deliveryFeeCents > 0 ? formatCents(order.deliveryFeeCents) : t.free}</dd>
            </div>
          </dl>
        )}
        <div className="flex items-baseline justify-between border-t border-(--mesa-stroke) pt-3">
          <span className="font-semibold">{t.total}</span>
          <span className="text-2xl font-bold">{formatCents(order.totalCents)}</span>
        </div>
        <p className="text-sm text-(--mesa-muted)">
          {(delivery ? t.paymentDelivery : t.payment)(deliveryPage.bag.payment[order.payment])}
          {order.changeForCents != null && ` · ${t.change(formatCents(order.changeForCents))}`}
        </p>
      </section>

      {!finished && <p className="text-center text-xs text-(--mesa-muted)">{`${t.keepLink} ${t.updating}`}</p>}
    </>
  );
}
