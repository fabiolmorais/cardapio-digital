"use client";

import { ChevronLeft, MapPin } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useId, useState } from "react";
import { clearCart, useCart, useHydrated } from "@/features/table/cart";
import { Line } from "@/features/table/cart-view";
import { MesaNotice } from "@/features/table/mesa-notice";
import { formatCents, parseCents } from "@/lib/format";
import { deliveryPage } from "@/messages/delivery.pt-BR";
import { cn } from "cn";
import {
  bagKey,
  currentCustomer,
  placeDeliveryOrder,
  type DeliveryCustomer,
  type PaymentMethod,
} from "./storefront-api";
import type { Storefront } from "./storefront-data";

const t = deliveryPage.bag;

const focus = "focus-visible:ring-3 focus-visible:ring-(--brand) focus-visible:outline-none";
const primary =
  "flex h-14 w-full items-center justify-center rounded-2xl bg-(--brand) font-semibold text-white focus-visible:ring-3 focus-visible:ring-(--brand-text) focus-visible:ring-offset-2 focus-visible:ring-offset-(--mesa-bg) focus-visible:outline-none disabled:opacity-70";
const card = "flex flex-col gap-3 rounded-3xl border border-(--mesa-stroke) bg-(--mesa-glass) p-4.5";

/**
 * "Sua sacola" (desenho "Delivery · Sacola"): as linhas, onde retirar, como vai pagar (com o troco no
 * dinheiro) e o total. Sem o celular confirmado, "Continuar" leva ao código e volta para cá; com ele,
 * "Enviar pedido" manda e abre a página do pedido.
 */
export function BagView({ slug, storefront }: { slug: string; storefront: Storefront }) {
  const key = bagKey(slug);
  const { lines, count, totalCents } = useCart(key);
  const hydrated = useHydrated();
  const router = useRouter();
  const id = useId();
  const [customer, setCustomer] = useState<DeliveryCustomer | null>(null);
  const [payment, setPayment] = useState<PaymentMethod | null>(storefront.payOnPickup[0] ?? null);
  const [change, setChange] = useState("");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const menu = `/d/${slug}`;

  useEffect(() => {
    let cancelled = false;
    currentCustomer(slug).then((c) => {
      if (!cancelled) setCustomer(c);
    });
    return () => {
      cancelled = true;
    };
  }, [slug]);

  const changeCents = payment === "CASH" ? parseCents(change) : null;
  const changeInvalid = changeCents !== null && (Number.isNaN(changeCents) || changeCents <= totalCents);
  const blocked = storefront.payOnPickupKnownOnly && customer?.identified === true && !customer.known;

  async function send() {
    if (!payment) return;
    setSending(true);
    setError(null);
    try {
      const placed = await placeDeliveryOrder(slug, lines, payment, changeCents);
      clearCart(key);
      router.push(`/p/${placed.token}`);
    } catch (e) {
      setError((e as Error).message);
      setSending(false);
    }
  }

  if (!hydrated) return <p className="text-(--mesa-muted)">{deliveryPage.loading}</p>;

  return (
    <>
      <header className="flex items-center gap-3">
        <Link
          href={menu}
          aria-label={t.back}
          className={cn(
            "flex size-11 items-center justify-center rounded-full border border-(--mesa-stroke) bg-(--mesa-glass)",
            focus,
          )}
        >
          <ChevronLeft aria-hidden className="size-5" />
        </Link>
        <div className="flex flex-1 flex-col">
          <h1 className="text-2xl font-bold tracking-tight">{t.title}</h1>
          <span className="text-sm text-(--mesa-muted)">
            {storefront.establishmentName}
            {count > 0 && ` · ${deliveryPage.bagBar.items(count)}`}
          </span>
        </div>
        {lines.length > 0 && (
          <button
            type="button"
            onClick={() => clearCart(key)}
            className={cn("h-11 rounded-xl px-3 text-sm font-semibold text-(--mesa-muted)", focus)}
          >
            {t.clear}
          </button>
        )}
      </header>

      {lines.length === 0 ? (
        <section className="flex flex-col items-center gap-3 pt-10 text-center">
          <p className="text-lg font-semibold">{t.empty}</p>
          <p className="text-(--mesa-muted)">{t.emptyHint}</p>
          <Link href={menu} className={cn(primary, "mt-4")}>
            {t.seeMenu}
          </Link>
        </section>
      ) : (
        <>
          <ul className="flex flex-col gap-2.5">
            {lines.map((line) => (
              <Line key={line.key} token={key} line={line} />
            ))}
          </ul>

          <section className={card}>
            <h2 className="font-semibold">{t.pickupTitle}</h2>
            <p className="flex items-start gap-2 text-sm text-(--mesa-muted)">
              <MapPin aria-hidden className="mt-0.5 size-4 shrink-0 text-(--brand-text)" />
              <span>
                {storefront.pickupAddress}
                <br />
                {deliveryPage.prep(storefront.prepMinutes)}
              </span>
            </p>
          </section>

          <fieldset className={card}>
            <legend className="float-left mb-1 font-semibold">{t.paymentTitle}</legend>
            <div className="clear-both flex flex-col gap-2">
              {storefront.payOnPickup.map((method) => (
                <label
                  key={method}
                  className={cn(
                    "flex h-12 cursor-pointer items-center gap-3 rounded-2xl border border-(--mesa-stroke) px-4 has-checked:border-(--brand-text)/60 has-checked:bg-(--brand)/15 has-focus-visible:ring-3 has-focus-visible:ring-(--brand)",
                  )}
                >
                  <input
                    type="radio"
                    name={`${id}payment`}
                    value={method}
                    checked={payment === method}
                    onChange={() => setPayment(method)}
                    className="size-4 accent-(--brand)"
                  />
                  {t.payment[method]}
                </label>
              ))}
            </div>
            {payment === "CASH" && (
              <div className="flex flex-col gap-1.5">
                <label htmlFor={`${id}change`} className="text-sm font-semibold">
                  {t.changeFor}
                </label>
                <input
                  id={`${id}change`}
                  value={change}
                  onChange={(event) => setChange(event.target.value)}
                  inputMode="decimal"
                  autoComplete="off"
                  placeholder="R$ 100,00"
                  aria-invalid={changeInvalid || undefined}
                  aria-describedby={`${id}changeHint`}
                  className="h-12 rounded-2xl border border-(--mesa-stroke) bg-(--mesa-bg) px-4 text-base outline-none focus-visible:ring-3 focus-visible:ring-(--brand)"
                />
                <span
                  id={`${id}changeHint`}
                  className={cn("text-xs", changeInvalid ? "text-(--mesa-danger)" : "text-(--mesa-muted)")}
                >
                  {changeInvalid ? t.changeInvalid : t.changeHint}
                </span>
              </div>
            )}
          </fieldset>

          {!storefront.open && <MesaNotice tone="warning">{deliveryPage.closedText}</MesaNotice>}
          {blocked && <MesaNotice tone="warning">{t.knownOnly}</MesaNotice>}

          <section className={card}>
            <div className="flex items-baseline justify-between">
              <span className="font-semibold">{t.total}</span>
              <span className="text-2xl font-bold">{formatCents(totalCents)}</span>
            </div>
            {customer?.identified && customer.name && customer.maskedPhone && (
              <p className="text-sm text-(--mesa-muted)">{t.who(customer.name, customer.maskedPhone)}</p>
            )}
            {error && (
              <p role="alert" className="text-sm font-medium text-(--mesa-danger)">
                {error}
              </p>
            )}
            {customer && !customer.identified ? (
              <Link href={`/d/${slug}/entrar`} className={primary}>
                {t.identify}
              </Link>
            ) : (
              <button
                type="button"
                onClick={send}
                disabled={sending || !customer || !payment || changeInvalid || blocked || !storefront.open}
                className={primary}
              >
                {sending ? t.sending : t.send}
              </button>
            )}
          </section>
        </>
      )}
    </>
  );
}
