"use client";

import { ChevronLeft, MapPin, Plus } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useId, useMemo, useState } from "react";
import { clearCart, useCart, useHydrated } from "@/features/table/cart";
import { Line } from "@/features/table/cart-view";
import { MesaNotice } from "@/features/table/mesa-notice";
import { formatCents, parseCents } from "@/lib/format";
import { deliveryPage } from "@/messages/delivery.pt-BR";
import { cn } from "cn";
import { quoteText } from "./address-view";
import {
  bagKey,
  currentCustomer,
  listAddresses,
  placeDeliveryOrder,
  type DeliveryAddress,
  type DeliveryCustomer,
  type DeliveryKind,
  type PaymentMethod,
} from "./storefront-api";
import type { Storefront } from "./storefront-data";

const t = deliveryPage.bag;

const focus = "focus-visible:ring-3 focus-visible:ring-(--brand) focus-visible:outline-none";
const primary =
  "flex h-14 w-full items-center justify-center rounded-2xl bg-(--brand) font-semibold text-white focus-visible:ring-3 focus-visible:ring-(--brand-text) focus-visible:ring-offset-2 focus-visible:ring-offset-(--mesa-bg) focus-visible:outline-none disabled:opacity-70";
const card = "flex flex-col gap-3 rounded-3xl border border-(--mesa-stroke) bg-(--mesa-glass) p-4.5";

const option =
  "flex min-h-12 cursor-pointer items-center gap-3 rounded-2xl border border-(--mesa-stroke) px-4 py-2 has-checked:border-(--brand-text)/60 has-checked:bg-(--brand)/15 has-focus-visible:ring-3 has-focus-visible:ring-(--brand) has-disabled:cursor-not-allowed has-disabled:opacity-60";

/**
 * "Sua sacola" (desenho "Delivery · Sacola"): as linhas, entrega ou retirada, como vai pagar (com o
 * troco no dinheiro) e o total. Na entrega (D2.2), o endereço salvo com a taxa da faixa e o pedido
 * mínimo. Sem o celular confirmado, "Continuar" leva ao código e volta para cá; com ele, "Enviar
 * pedido" manda e abre a página do pedido.
 *
 * @param addressId o endereço escolhido na tela de endereços (?endereco=), que já vem marcado
 */
export function BagView({
  slug,
  storefront,
  addressId = null,
}: {
  slug: string;
  storefront: Storefront;
  addressId?: string | null;
}) {
  const key = bagKey(slug);
  const { lines, count, totalCents } = useCart(key);
  const hydrated = useHydrated();
  const router = useRouter();
  const id = useId();
  const [customer, setCustomer] = useState<DeliveryCustomer | null>(null);
  const [kind, setKind] = useState<DeliveryKind>(storefront.delivers ? "DELIVERY" : "PICKUP");
  const [addresses, setAddresses] = useState<DeliveryAddress[] | null>(null);
  const [chosen, setChosen] = useState<string | null>(addressId);
  const [picked, setPicked] = useState<PaymentMethod | null>(null);
  const [change, setChange] = useState("");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const menu = `/d/${slug}`;

  useEffect(() => {
    let cancelled = false;
    currentCustomer(slug).then(async (c) => {
      if (cancelled) return;
      setCustomer(c);
      if (!c.identified || !storefront.delivers) return;
      const saved = await listAddresses(slug).catch(() => []);
      if (!cancelled) setAddresses(saved);
    });
    return () => {
      cancelled = true;
    };
  }, [slug, storefront.delivers]);

  const delivery = kind === "DELIVERY";
  const methods = delivery ? storefront.payOnDelivery : storefront.payOnPickup;
  // A forma escolhida, se ainda vale para o jeito de receber; senão, a primeira aceita.
  const payment = picked && methods.includes(picked) ? picked : (methods[0] ?? null);
  // O endereço: o escolhido, se entrega nele; senão, o primeiro em que entrega (o usado por último).
  const address = useMemo(() => {
    const delivering = (addresses ?? []).filter((a) => a.status === "DELIVERS");
    return delivering.find((a) => a.id === chosen) ?? delivering[0] ?? null;
  }, [addresses, chosen]);
  const feeCents = delivery ? (address?.feeCents ?? 0) : 0;
  const amountCents = totalCents + feeCents;
  const missingCents = delivery ? storefront.minimumOrderCents - totalCents : 0;
  const changeCents = payment === "CASH" ? parseCents(change) : null;
  const changeInvalid = changeCents !== null && (Number.isNaN(changeCents) || changeCents <= amountCents);
  const blocked = storefront.payOnPickupKnownOnly && customer?.identified === true && !customer.known;
  const addressPage = `/d/${slug}/endereco?depois=sacola`;

  async function send() {
    if (!payment) return;
    setSending(true);
    setError(null);
    try {
      const placed = await placeDeliveryOrder(
        slug,
        kind,
        delivery ? (address?.id ?? null) : null,
        lines,
        payment,
        changeCents,
      );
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

          {storefront.delivers && (
            <fieldset className={card}>
              <legend className="float-left mb-1 font-semibold">{t.kindTitle}</legend>
              <div className="clear-both grid grid-cols-2 gap-2">
                {(["DELIVERY", "PICKUP"] as const).map((value) => (
                  <label key={value} className={cn(option, "justify-center font-semibold")}>
                    <input
                      type="radio"
                      name={`${id}kind`}
                      value={value}
                      checked={kind === value}
                      onChange={() => setKind(value)}
                      className="sr-only"
                    />
                    {t.kind[value]}
                  </label>
                ))}
              </div>
            </fieldset>
          )}

          {delivery ? (
            <DeliveryChoice
              id={id}
              customer={customer}
              addresses={addresses}
              selected={address}
              onSelect={setChosen}
              addressPage={addressPage}
            />
          ) : (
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
          )}

          <fieldset className={card}>
            <legend className="float-left mb-1 font-semibold">
              {delivery ? t.paymentTitleDelivery : t.paymentTitle}
            </legend>
            <div className="clear-both flex flex-col gap-2">
              {methods.map((method) => (
                <label key={method} className={option}>
                  <input
                    type="radio"
                    name={`${id}payment`}
                    value={method}
                    checked={payment === method}
                    onChange={() => setPicked(method)}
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
          {missingCents > 0 && (
            <MesaNotice tone="warning">
              {t.minimum(formatCents(missingCents), formatCents(storefront.minimumOrderCents))}
            </MesaNotice>
          )}
          {blocked && <MesaNotice tone="warning">{t.knownOnly}</MesaNotice>}

          <section className={card}>
            {delivery && address && (
              <dl className="flex flex-col gap-1 text-sm text-(--mesa-muted)">
                <div className="flex justify-between">
                  <dt>{t.subtotal}</dt>
                  <dd>{formatCents(totalCents)}</dd>
                </div>
                <div className="flex justify-between">
                  <dt>{t.deliveryFee}</dt>
                  <dd>{feeCents > 0 ? formatCents(feeCents) : t.free}</dd>
                </div>
              </dl>
            )}
            <div className="flex items-baseline justify-between">
              <span className="font-semibold">{t.total}</span>
              <span className="text-2xl font-bold">{formatCents(amountCents)}</span>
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
                disabled={
                  sending ||
                  !customer ||
                  !payment ||
                  changeInvalid ||
                  blocked ||
                  !storefront.open ||
                  (delivery && (!address || missingCents > 0))
                }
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

/**
 * O endereço da entrega: os salvos, com a taxa de cada um (os que não dão para entregar aparecem com o
 * motivo, sem poder escolher), e o caminho para adicionar outro ou confirmar o pino de novo.
 */
function DeliveryChoice({
  id,
  customer,
  addresses,
  selected,
  onSelect,
  addressPage,
}: {
  id: string;
  customer: DeliveryCustomer | null;
  addresses: DeliveryAddress[] | null;
  selected: DeliveryAddress | null;
  onSelect: (id: string) => void;
  addressPage: string;
}) {
  const manage = cn(
    "flex h-12 w-full items-center justify-center gap-2 rounded-2xl border border-(--mesa-stroke) text-sm font-semibold",
    focus,
  );
  if (!customer?.identified) {
    return (
      <section className={card}>
        <h2 className="font-semibold">{t.deliveryTitle}</h2>
        <p className="text-sm text-(--mesa-muted)">{customer ? t.deliveryIdentify : t.loadingAddresses}</p>
      </section>
    );
  }
  return (
    <fieldset className={card}>
      <legend className="float-left mb-1 font-semibold">{t.deliveryTitle}</legend>
      <div className="clear-both flex flex-col gap-2">
        {addresses === null ? (
          <p className="text-sm text-(--mesa-muted)">{t.loadingAddresses}</p>
        ) : addresses.length === 0 ? (
          <p className="text-sm text-(--mesa-muted)">{t.noAddress}</p>
        ) : (
          addresses.map((address) => (
            <label key={address.id} className={option}>
              <input
                type="radio"
                name={`${id}address`}
                value={address.id}
                checked={selected?.id === address.id}
                disabled={address.status !== "DELIVERS"}
                onChange={() => onSelect(address.id)}
                className="size-4 shrink-0 accent-(--brand)"
              />
              <span className="flex flex-col">
                <span className="text-sm font-medium">{address.oneLine}</span>
                <span className="text-xs text-(--mesa-muted)">{quoteText(address)}</span>
              </span>
            </label>
          ))
        )}
        <Link href={addressPage} className={manage}>
          <Plus aria-hidden className="size-4" />
          {addresses?.length ? t.manageAddresses : t.addAddress}
        </Link>
      </div>
    </fieldset>
  );
}
