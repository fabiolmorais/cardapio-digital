"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { MapPin, Plus, X } from "lucide-react";
import dynamic from "next/dynamic";
import { useId, useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { centsToInput, parseCents } from "@/lib/format";
import { messages } from "@/messages/pt-BR";
import {
  DELIVERY_AREA_KEY,
  fetchDeliveryArea,
  locateRestaurant,
  updateDeliveryArea,
  type DeliveryArea,
} from "./delivery-api";

const t = messages.deliverySettings.area;
/** O mesmo limite do back. */
const MAX_BANDS = 10;
const MAX_MINIMUM_CENTS = 100_000;
const PAYMENTS = ["PIX", "CARD", "CASH"] as const;
type Payment = (typeof PAYMENTS)[number];

/** O Leaflet só existe no navegador e só quando há um ponto: carregado à parte, depois do resto. */
const PinMap = dynamic(() => import("@/features/maps/pin-map"), {
  ssr: false,
  loading: () => <div className="h-72 w-full animate-pulse rounded-xl bg-muted" />,
});

type BandRow = { key: number; km: string; fee: string };
type Point = { latitude: number; longitude: number };

const km = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 });

/**
 * Gestão · Delivery · Entrega (ADR 0016, seção 4; D2.1 e D2.2): ligar a entrega, marcar de onde o
 * motoboy sai, as faixas de taxa pela distância da rota, o pedido mínimo e as formas de pagamento na
 * entrega. Fica dentro do formulário do delivery, mas salva à parte
 * (botões, não outro formulário), como o WhatsApp.
 */
export function DeliveryAreaSettings({ pickupAddress }: { pickupAddress: string }) {
  const area = useQuery({ queryKey: DELIVERY_AREA_KEY, queryFn: fetchDeliveryArea });

  if (area.isPending) return <p className="text-sm text-muted-foreground">{t.loading}</p>;
  if (area.isError) {
    return (
      <p role="alert" className="text-sm text-destructive">
        {t.loadError}
      </p>
    );
  }
  return <AreaForm area={area.data} pickupAddress={pickupAddress} />;
}

function toRows(area: DeliveryArea): BandRow[] {
  return area.bands.map((band, index) => ({
    key: index,
    km: km.format(band.upToMeters / 1000),
    fee: centsToInput(band.feeCents),
  }));
}

/** "2,5" km vira 2500 m; o que não é número vira NaN (o back recusa fora de 0,1 a 50 km). */
function toMeters(text: string): number {
  const value = Number(text.replace(/\s/g, "").replace(",", "."));
  return text.trim() === "" || Number.isNaN(value) ? Number.NaN : Math.round(value * 1000);
}

function AreaForm({ area, pickupAddress }: { area: DeliveryArea; pickupAddress: string }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [delivers, setDelivers] = useState(area.delivers);
  const [origin, setOrigin] = useState<Point | null>(area.origin ?? null);
  const [address, setAddress] = useState(pickupAddress);
  const [rows, setRows] = useState<BandRow[]>(() => toRows(area));
  const [nextKey, setNextKey] = useState(area.bands.length);
  const [minimum, setMinimum] = useState(area.minimumOrderCents ? centsToInput(area.minimumOrderCents) : "");
  const [payments, setPayments] = useState<Payment[]>(area.payOnDelivery);
  const [saved, setSaved] = useState(false);
  const [invalid, setInvalid] = useState<string | null>(null);

  function changed() {
    setSaved(false);
    setInvalid(null);
  }

  function togglePayment(payment: Payment, on: boolean) {
    changed();
    setPayments((current) =>
      on ? PAYMENTS.filter((p) => p === payment || current.includes(p)) : current.filter((p) => p !== payment),
    );
  }

  const locate = useMutation({
    mutationFn: () => locateRestaurant(address),
    onSuccess: (point) => {
      changed();
      setOrigin(point);
    },
  });

  const save = useMutation({
    mutationFn: (body: DeliveryArea) => updateDeliveryArea(body),
    onSuccess: (data) => {
      queryClient.setQueryData(DELIVERY_AREA_KEY, data);
      setDelivers(data.delivers);
      setOrigin(data.origin ?? null);
      setRows(toRows(data));
      setNextKey(data.bands.length);
      setMinimum(data.minimumOrderCents ? centsToInput(data.minimumOrderCents) : "");
      setPayments(data.payOnDelivery);
      setSaved(true);
    },
  });

  function submit() {
    const bands = rows.map((row) => ({ upToMeters: toMeters(row.km), feeCents: parseCents(row.fee) ?? 0 }));
    if (bands.some((b) => Number.isNaN(b.upToMeters) || Number.isNaN(b.feeCents))) {
      setInvalid(t.bandInvalid);
      return;
    }
    const minimumOrderCents = minimum.trim() === "" ? 0 : (parseCents(minimum) ?? Number.NaN);
    if (Number.isNaN(minimumOrderCents) || minimumOrderCents < 0 || minimumOrderCents > MAX_MINIMUM_CENTS) {
      setInvalid(t.minimumInvalid);
      return;
    }
    save.mutate({ delivers, origin: origin ?? undefined, bands, minimumOrderCents, payOnDelivery: payments });
  }

  function addRow() {
    changed();
    setRows((current) => [...current, { key: nextKey, km: "", fee: "" }]);
    setNextKey((key) => key + 1);
  }

  function updateRow(key: number, field: "km" | "fee", value: string) {
    changed();
    setRows((current) => current.map((row) => (row.key === key ? { ...row, [field]: value } : row)));
  }

  return (
    <div className="flex flex-col gap-5">
      <label className="flex items-start gap-4">
        <span className="flex flex-1 flex-col gap-0.5">
          <span className="font-medium">{t.delivers}</span>
          <span className="text-sm text-muted-foreground">{t.deliversHint}</span>
        </span>
        <input
          type="checkbox"
          role="switch"
          checked={delivers}
          onChange={(event) => {
            changed();
            setDelivers(event.target.checked);
          }}
          className="mt-1 size-5 shrink-0 accent-primary"
        />
      </label>

      <div role="group" aria-labelledby={`${id}origin`} className="flex flex-col gap-3 border-t border-border pt-4">
        <h3 id={`${id}origin`} className="font-semibold">
          {t.origin}
        </h3>
        <p className="text-sm text-muted-foreground">{t.originHint}</p>
        <div className="flex flex-col gap-2">
          <Label htmlFor={`${id}address`} className="text-muted-foreground">
            {t.originAddress}
          </Label>
          <div className="flex flex-wrap gap-2">
            <Input
              id={`${id}address`}
              value={address}
              maxLength={200}
              placeholder={t.originPlaceholder}
              onChange={(event) => setAddress(event.target.value)}
              className="h-11 min-w-0 flex-1 basis-64"
            />
            <Button
              type="button"
              variant="outline"
              className="h-11"
              disabled={locate.isPending || address.trim() === ""}
              onClick={() => locate.mutate()}
            >
              <MapPin aria-hidden />
              {locate.isPending ? t.locating : t.locate}
            </Button>
          </div>
        </div>
        {locate.isError && (
          <p role="alert" className="text-sm text-destructive">
            {locate.error.message}
          </p>
        )}
        {origin ? (
          <>
            <PinMap
              latitude={origin.latitude}
              longitude={origin.longitude}
              label={t.map}
              pinLabel={t.pin}
              onMove={(latitude, longitude) => {
                changed();
                setOrigin({ latitude, longitude });
              }}
            />
            <p className="text-sm text-muted-foreground">{t.originSet}</p>
          </>
        ) : (
          <p className="text-sm text-muted-foreground">{t.originMissing}</p>
        )}
      </div>

      <div role="group" aria-labelledby={`${id}bands`} className="flex flex-col gap-3 border-t border-border pt-4">
        <h3 id={`${id}bands`} className="font-semibold">
          {t.bands}
        </h3>
        <p className="text-sm text-muted-foreground">{t.bandsHint}</p>
        {rows.length === 0 ? (
          <p className="text-sm text-muted-foreground">{t.bandsEmpty}</p>
        ) : (
          <ul className="flex flex-col gap-2">
            {rows.map((row, index) => (
              <li key={row.key} className="flex flex-wrap items-end gap-2">
                <div className="flex flex-col gap-1">
                  <Label htmlFor={`${id}km${row.key}`} className="text-xs text-muted-foreground">
                    {t.upTo}
                  </Label>
                  <Input
                    id={`${id}km${row.key}`}
                    value={row.km}
                    inputMode="decimal"
                    autoComplete="off"
                    placeholder={String(index + 2)}
                    onChange={(event) => updateRow(row.key, "km", event.target.value)}
                    className="h-11 w-24"
                  />
                </div>
                <div className="flex flex-col gap-1">
                  <Label htmlFor={`${id}fee${row.key}`} className="text-xs text-muted-foreground">
                    {t.fee}
                  </Label>
                  <Input
                    id={`${id}fee${row.key}`}
                    value={row.fee}
                    inputMode="decimal"
                    autoComplete="off"
                    placeholder="0,00"
                    onChange={(event) => updateRow(row.key, "fee", event.target.value)}
                    className="h-11 w-28"
                  />
                </div>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="size-11"
                  aria-label={t.removeBand(row.km || "?")}
                  onClick={() => {
                    changed();
                    setRows((current) => current.filter((r) => r.key !== row.key));
                  }}
                >
                  <X aria-hidden />
                </Button>
              </li>
            ))}
          </ul>
        )}
        {rows.length < MAX_BANDS && (
          <Button type="button" variant="outline" className="h-11 self-start" onClick={addRow}>
            <Plus aria-hidden />
            {t.addBand}
          </Button>
        )}
      </div>

      <div role="group" aria-labelledby={`${id}rules`} className="flex flex-col gap-3 border-t border-border pt-4">
        <h3 id={`${id}rules`} className="font-semibold">
          {t.rules}
        </h3>
        <div className="flex flex-col gap-1">
          <Label htmlFor={`${id}minimum`} className="text-muted-foreground">
            {t.minimum}
          </Label>
          <Input
            id={`${id}minimum`}
            value={minimum}
            inputMode="decimal"
            autoComplete="off"
            placeholder="0,00"
            aria-describedby={`${id}minimumHint`}
            onChange={(event) => {
              changed();
              setMinimum(event.target.value);
            }}
            className="h-11 w-32"
          />
          <span id={`${id}minimumHint`} className="text-sm text-muted-foreground">
            {t.minimumHint}
          </span>
        </div>
        <fieldset className="flex flex-col gap-2">
          <legend className="mb-2 text-sm text-muted-foreground">{t.payments}</legend>
          <div className="flex flex-wrap gap-2">
            {PAYMENTS.map((payment) => (
              <label
                key={payment}
                className="flex h-11 items-center gap-2 rounded-full bg-muted px-4 text-sm font-medium"
              >
                <input
                  type="checkbox"
                  checked={payments.includes(payment)}
                  onChange={(event) => togglePayment(payment, event.target.checked)}
                  className="size-4 accent-primary"
                />
                {t.pay[payment]}
              </label>
            ))}
          </div>
        </fieldset>
      </div>

      {invalid && (
        <p role="alert" className="text-sm text-destructive">
          {invalid}
        </p>
      )}
      {save.isError && (
        <p role="alert" className="text-sm text-destructive">
          {save.error.message}
        </p>
      )}
      {saved && (
        <p role="status" className="text-sm text-success">
          {t.saved}
        </p>
      )}
      <Button type="button" className="h-11 self-start" disabled={save.isPending} onClick={submit}>
        {save.isPending ? t.saving : t.save}
      </Button>
    </div>
  );
}
