"use client";

import { ChevronLeft, MapPin, Plus, Trash2 } from "lucide-react";
import dynamic from "next/dynamic";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useId, useState } from "react";
import { MesaNotice } from "@/features/table/mesa-notice";
import { formatCents, formatDistance } from "@/lib/format";
import { formatPostalCode } from "@/lib/masks";
import { deliveryPage } from "@/messages/delivery.pt-BR";
import { cn } from "cn";
import {
  addAddress,
  currentCustomer,
  listAddresses,
  locateAddress,
  lookUpPostalCode,
  removeAddress,
  repinAddress,
  type AddressLines,
  type DeliveryAddress,
  type DeliveryCustomer,
  type GeoPoint,
} from "./storefront-api";
import type { Storefront } from "./storefront-data";

const t = deliveryPage.address;

const field =
  "h-13 w-full rounded-2xl border border-(--mesa-stroke) bg-(--mesa-glass) px-4 text-base text-(--mesa-fg) outline-none placeholder:text-(--mesa-muted) focus-visible:ring-3 focus-visible:ring-(--brand)";
const primary =
  "flex h-14 w-full items-center justify-center gap-2 rounded-2xl bg-(--brand) font-semibold text-white focus-visible:ring-3 focus-visible:ring-(--brand-text) focus-visible:ring-offset-2 focus-visible:ring-offset-(--mesa-bg) focus-visible:outline-none disabled:opacity-70";
const secondary =
  "flex h-12 w-full items-center justify-center gap-2 rounded-2xl border border-(--mesa-stroke) bg-(--mesa-glass) text-sm font-semibold text-(--mesa-fg) focus-visible:ring-3 focus-visible:ring-(--brand) focus-visible:outline-none disabled:opacity-60";
const card = "flex flex-col gap-3 rounded-3xl border border-(--mesa-stroke) bg-(--mesa-glass) p-4.5";
const focus = "focus-visible:ring-3 focus-visible:ring-(--brand) focus-visible:outline-none";

/** O Leaflet só existe no navegador e só no passo do mapa: carregado à parte, depois do resto. */
const PinMap = dynamic(() => import("@/features/maps/pin-map"), {
  ssr: false,
  loading: () => <div className="h-80 w-full animate-pulse rounded-3xl bg-(--mesa-glass)" />,
});

const EMPTY: AddressLines = {
  postalCode: "",
  street: "",
  number: "",
  complement: "",
  neighborhood: "",
  city: "",
  state: "",
  reference: "",
};

type PinStep = { point: GeoPoint; lines: AddressLines; addressId: string | null };

/** O que o endereço diz sobre a entrega: a taxa e a distância, ou por que não dá. */
export function quoteText(address: DeliveryAddress): string {
  const distance = address.distanceMeters == null ? "" : formatDistance(address.distanceMeters);
  switch (address.status) {
    case "DELIVERS":
      return t.status.DELIVERS(address.feeCents ? formatCents(address.feeCents) : t.free, distance);
    case "OUT_OF_AREA":
      return t.status.OUT_OF_AREA(distance);
    default:
      return t.status[address.status];
  }
}

/**
 * "Onde entregar?" (ADR 0016, seção 5; D2.1): os endereços salvos, com a taxa de cada um, e o novo
 * endereço: o CEP traz a rua, o cliente completa o número, vê o ponto no mapa e confirma o pino. É por
 * ele que a distância pela rota (e a taxa) é calculada. O pino vale 30 dias; depois, o cliente só
 * confirma no mapa de novo.
 *
 * @param backToBag veio da sacola: o endereço confirmado (em que o restaurante entrega) volta para ela
 */
export function AddressView({
  slug,
  storefront,
  backToBag = false,
}: {
  slug: string;
  storefront: Storefront;
  backToBag?: boolean;
}) {
  const router = useRouter();
  const [customer, setCustomer] = useState<DeliveryCustomer | null>(null);
  const [addresses, setAddresses] = useState<DeliveryAddress[] | null>(null);
  const [step, setStep] = useState<"list" | "form" | "pin">("list");
  const [lines, setLines] = useState<AddressLines>(EMPTY);
  const [pin, setPin] = useState<PinStep | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const bag = `/d/${slug}/sacola`;

  useEffect(() => {
    let cancelled = false;
    currentCustomer(slug).then(async (c) => {
      if (cancelled) return;
      setCustomer(c);
      if (!c.identified) return;
      const saved = await listAddresses(slug).catch(() => []);
      if (!cancelled) setAddresses(saved);
    });
    return () => {
      cancelled = true;
    };
  }, [slug]);

  async function openMap(target: AddressLines, addressId: string | null) {
    setBusy(true);
    setError(null);
    try {
      setPin({ point: await locateAddress(slug, target), lines: target, addressId });
      setStep("pin");
    } catch (e) {
      setError((e as Error).message);
    }
    setBusy(false);
  }

  async function confirmPin() {
    if (!pin) return;
    setBusy(true);
    setError(null);
    try {
      const saved = pin.addressId
        ? await repinAddress(slug, pin.addressId, pin.point)
        : await addAddress(slug, pin.lines, pin.point);
      if (backToBag && saved.status === "DELIVERS") {
        router.push(`${bag}?endereco=${saved.id}`);
        return;
      }
      setAddresses((current) => [saved, ...(current ?? []).filter((a) => a.id !== saved.id)]);
      setNotice(quoteText(saved));
      setLines(EMPTY);
      setPin(null);
      setStep("list");
    } catch (e) {
      setError((e as Error).message);
    }
    setBusy(false);
  }

  async function remove(address: DeliveryAddress) {
    setError(null);
    try {
      await removeAddress(slug, address.id);
      setAddresses((current) => (current ?? []).filter((a) => a.id !== address.id));
      setNotice(t.removed);
    } catch (e) {
      setError((e as Error).message);
    }
  }

  const title = step === "pin" ? t.pin.title : step === "form" ? t.form.title : t.title;

  return (
    <>
      <header className="flex items-center gap-3">
        {step === "list" ? (
          <Link
            href={bag}
            aria-label={t.back}
            className={cn(
              "flex size-11 shrink-0 items-center justify-center rounded-full border border-(--mesa-stroke) bg-(--mesa-glass)",
              focus,
            )}
          >
            <ChevronLeft aria-hidden className="size-5" />
          </Link>
        ) : (
          <button
            type="button"
            aria-label={step === "pin" ? t.pin.back : t.form.cancel}
            onClick={() => {
              setError(null);
              setStep(step === "pin" && pin && !pin.addressId ? "form" : "list");
            }}
            className={cn(
              "flex size-11 shrink-0 items-center justify-center rounded-full border border-(--mesa-stroke) bg-(--mesa-glass)",
              focus,
            )}
          >
            <ChevronLeft aria-hidden className="size-5" />
          </button>
        )}
        <div className="flex flex-col">
          <h1 className="text-2xl font-bold tracking-tight">{title}</h1>
          <span className="text-sm text-(--mesa-muted)">{storefront.establishmentName}</span>
        </div>
      </header>

      {error && (
        <p role="alert" className="text-sm font-medium text-(--mesa-danger)">
          {error}
        </p>
      )}

      {customer === null ? (
        <p className="text-(--mesa-muted)">{deliveryPage.loading}</p>
      ) : !customer.identified ? (
        <section className={card}>
          <p>{t.identify}</p>
          <Link href={`/d/${slug}/entrar?depois=endereco`} className={primary}>
            {t.identifyAction}
          </Link>
        </section>
      ) : step === "form" ? (
        <AddressForm slug={slug} lines={lines} onChange={setLines} busy={busy} onSubmit={() => openMap(lines, null)} />
      ) : step === "pin" && pin ? (
        <section className="flex flex-col gap-4">
          <p className="text-(--mesa-muted)">{t.pin.text}</p>
          <p className="flex items-start gap-2 text-sm">
            <MapPin aria-hidden className="mt-0.5 size-4 shrink-0 text-(--brand-text)" />
            <span>
              {pin.lines.street}, {pin.lines.number}
              {pin.lines.complement ? `, ${pin.lines.complement}` : ""} - {pin.lines.neighborhood}
            </span>
          </p>
          <PinMap
            latitude={pin.point.latitude}
            longitude={pin.point.longitude}
            label={t.pin.map}
            pinLabel={t.pin.pin}
            onMove={(latitude, longitude) => setPin({ ...pin, point: { latitude, longitude } })}
            className="z-0 h-80 w-full overflow-hidden rounded-3xl border border-(--mesa-stroke)"
          />
          <button type="button" onClick={confirmPin} disabled={busy} className={primary}>
            {busy ? t.pin.confirming : t.pin.confirm}
          </button>
        </section>
      ) : (
        <>
          {!storefront.delivers && <MesaNotice tone="warning">{t.notDelivering}</MesaNotice>}
          {notice && (
            <p role="status" className="text-sm font-medium">
              {notice}
            </p>
          )}
          <section aria-labelledby="saved-addresses" className="flex flex-col gap-3">
            <h2 id="saved-addresses" className="font-semibold">
              {t.saved}
            </h2>
            {addresses === null ? (
              <p className="text-(--mesa-muted)">{deliveryPage.loading}</p>
            ) : addresses.length === 0 ? (
              <p className="text-(--mesa-muted)">{t.empty}</p>
            ) : (
              <ul className="flex flex-col gap-2.5">
                {addresses.map((address) => (
                  <li key={address.id} className={card}>
                    <div className="flex items-start gap-3">
                      <MapPin aria-hidden className="mt-0.5 size-5 shrink-0 text-(--brand-text)" />
                      <div className="flex flex-1 flex-col gap-1">
                        <span className="font-medium">{address.oneLine}</span>
                        <span
                          className={cn(
                            "text-sm",
                            address.status === "DELIVERS" ? "text-(--mesa-fg)" : "text-(--mesa-muted)",
                          )}
                        >
                          {quoteText(address)}
                        </span>
                      </div>
                      <button
                        type="button"
                        aria-label={t.remove(address.oneLine)}
                        onClick={() => remove(address)}
                        className={cn(
                          "flex size-11 shrink-0 items-center justify-center rounded-full text-(--mesa-muted)",
                          focus,
                        )}
                      >
                        <Trash2 aria-hidden className="size-4.5" />
                      </button>
                    </div>
                    {(address.status === "NEEDS_PIN" || address.status === "NO_ROUTE") && (
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() => {
                          if (!address.pin) {
                            openMap(address.address, address.id);
                            return;
                          }
                          setPin({ point: address.pin, lines: address.address, addressId: address.id });
                          setStep("pin");
                        }}
                        className={secondary}
                      >
                        <MapPin aria-hidden className="size-4" />
                        {t.confirmPin}
                      </button>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </section>
          {(addresses?.length ?? 0) < 10 && (
            <button
              type="button"
              onClick={() => {
                setError(null);
                setNotice(null);
                setStep("form");
              }}
              className={secondary}
            >
              <Plus aria-hidden className="size-4" />
              {t.add}
            </button>
          )}
        </>
      )}
    </>
  );
}

/** O endereço escrito: o CEP preenche a rua, o bairro e a cidade; o resto o cliente completa. */
function AddressForm({
  slug,
  lines,
  onChange,
  busy,
  onSubmit,
}: {
  slug: string;
  lines: AddressLines;
  onChange: (lines: AddressLines) => void;
  busy: boolean;
  onSubmit: () => void;
}) {
  const id = useId();
  const f = t.form;
  const [searching, setSearching] = useState(false);
  const [notFound, setNotFound] = useState(false);

  async function changePostalCode(value: string) {
    const masked = formatPostalCode(value);
    onChange({ ...lines, postalCode: masked });
    setNotFound(false);
    if (masked.length !== 9) return;
    setSearching(true);
    const found = await lookUpPostalCode(slug, masked);
    setSearching(false);
    if (!found) {
      setNotFound(true);
      return;
    }
    onChange({
      ...lines,
      postalCode: masked,
      street: found.street || lines.street,
      neighborhood: found.neighborhood || lines.neighborhood,
      city: found.city,
      state: found.state,
    });
  }

  const set = (key: keyof AddressLines) => (event: React.ChangeEvent<HTMLInputElement>) =>
    onChange({ ...lines, [key]: event.target.value });

  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        onSubmit();
      }}
      className="flex flex-col gap-4"
    >
      <Field id={`${id}cep`} label={f.postalCode} hint={searching ? f.searching : f.postalCodeHint}>
        <input
          id={`${id}cep`}
          value={lines.postalCode}
          onChange={(event) => changePostalCode(event.target.value)}
          required
          inputMode="numeric"
          autoComplete="postal-code"
          pattern="\d{5}-\d{3}"
          placeholder="00000-000"
          aria-describedby={`${id}cepHint`}
          aria-invalid={notFound || undefined}
          className={field}
        />
      </Field>
      {notFound && (
        <p role="alert" className="-mt-2 text-sm font-medium text-(--mesa-danger)">
          {f.postalCodeNotFound}
        </p>
      )}
      <Field id={`${id}street`} label={f.street}>
        <input
          id={`${id}street`}
          value={lines.street}
          onChange={set("street")}
          required
          maxLength={120}
          autoComplete="address-line1"
          className={field}
        />
      </Field>
      <div className="grid grid-cols-[7rem_1fr] gap-3">
        <Field id={`${id}number`} label={f.number}>
          <input
            id={`${id}number`}
            value={lines.number}
            onChange={set("number")}
            required
            maxLength={10}
            aria-describedby={`${id}numberHint`}
            className={field}
          />
        </Field>
        <Field id={`${id}complement`} label={f.complement}>
          <input
            id={`${id}complement`}
            value={lines.complement ?? ""}
            onChange={set("complement")}
            maxLength={60}
            autoComplete="address-line2"
            placeholder={f.complementPlaceholder}
            className={field}
          />
        </Field>
      </div>
      <span id={`${id}numberHint`} className="-mt-2 text-xs text-(--mesa-muted)">
        {f.numberHint}
      </span>
      <Field id={`${id}neighborhood`} label={f.neighborhood}>
        <input
          id={`${id}neighborhood`}
          value={lines.neighborhood}
          onChange={set("neighborhood")}
          required
          maxLength={80}
          className={field}
        />
      </Field>
      <div className="grid grid-cols-[1fr_5rem] gap-3">
        <Field id={`${id}city`} label={f.city}>
          <input
            id={`${id}city`}
            value={lines.city}
            onChange={set("city")}
            required
            maxLength={80}
            autoComplete="address-level2"
            className={field}
          />
        </Field>
        <Field id={`${id}state`} label={f.state}>
          <input
            id={`${id}state`}
            value={lines.state}
            onChange={(event) => onChange({ ...lines, state: event.target.value.toUpperCase().slice(0, 2) })}
            required
            pattern="[A-Za-z]{2}"
            autoComplete="address-level1"
            className={cn(field, "text-center uppercase")}
          />
        </Field>
      </div>
      <Field id={`${id}reference`} label={f.reference}>
        <input
          id={`${id}reference`}
          value={lines.reference ?? ""}
          onChange={set("reference")}
          maxLength={100}
          placeholder={f.referencePlaceholder}
          className={field}
        />
      </Field>
      <button type="submit" disabled={busy || searching} className={primary}>
        <MapPin aria-hidden className="size-5" />
        {busy ? f.locating : f.locate}
      </button>
    </form>
  );
}

function Field({ id, label, hint, children }: { id: string; label: string; hint?: string; children: React.ReactNode }) {
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm font-semibold">
        {label}
      </label>
      {children}
      {hint && (
        <span id={`${id}Hint`} className="text-xs text-(--mesa-muted)">
          {hint}
        </span>
      )}
    </div>
  );
}
