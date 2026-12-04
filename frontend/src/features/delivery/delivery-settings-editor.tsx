"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, X } from "lucide-react";
import { useId, useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select } from "@/components/ui/select";
import { canManageTeam } from "@/features/team/team-rules";
import { useSession } from "@/lib/auth/use-session";
import { messages } from "@/messages/pt-BR";
import {
  DELIVERY_SETTINGS_KEY,
  fetchDeliverySettings,
  updateDeliverySettings,
  type DeliverySettings,
  type Weekday,
} from "./delivery-api";
import { DeliveryAreaSettings } from "./delivery-area-settings";
import { WhatsAppSettings } from "./whatsapp-settings";

const t = messages.deliverySettings;
const WEEK: Weekday[] = ["MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"];
const PREP_OPTIONS = [10, 15, 20, 25, 30, 35, 40, 45, 50, 60, 75, 90, 120];
const PAYMENTS = ["PIX", "CARD", "CASH"] as const;
type Payment = (typeof PAYMENTS)[number];
/** Uma linha de horário na tela; a chave só serve para o React. */
type Row = { key: number; day: Weekday; opens: string; closes: string };

/**
 * Gestão · Delivery (desenho 15.7, etapa D1.1 do ADR 0016): ligar o delivery, a retirada, os horários
 * e a cobrança; e o WhatsApp do restaurante (D1.4), que salva à parte.
 */
export function DeliverySettingsEditor() {
  const { status, session } = useSession();
  const allowed = status === "authenticated" && canManageTeam(session.establishment.role);
  const settings = useQuery({ queryKey: DELIVERY_SETTINGS_KEY, queryFn: fetchDeliverySettings, enabled: allowed });

  if (status !== "authenticated" || (allowed && settings.isPending)) {
    return <p className="px-4 py-6 text-muted-foreground sm:px-7">{t.loading}</p>;
  }
  if (!allowed) {
    return (
      <p role="alert" className="px-4 py-6 text-muted-foreground sm:px-7">
        {messages.team.noPermission}
      </p>
    );
  }
  if (settings.isError || !settings.data) {
    return (
      <p role="alert" className="px-4 py-6 text-destructive sm:px-7">
        {t.loadError}
      </p>
    );
  }
  return <DeliveryForm settings={settings.data} />;
}

let nextKey = 0;

/** O formulário nasce do que o back tem; a resposta do back, ao salvar, vira o cache. */
function DeliveryForm({ settings }: { settings: DeliverySettings }) {
  const queryClient = useQueryClient();
  const id = useId();
  const [enabled, setEnabled] = useState(settings.enabled);
  const [address, setAddress] = useState(settings.pickupAddress ?? "");
  const [prep, setPrep] = useState(settings.prepMinutes);
  const [payments, setPayments] = useState<Payment[]>(settings.payOnPickup);
  const [autoAccept, setAutoAccept] = useState(settings.autoAccept);
  const [knownOnly, setKnownOnly] = useState(settings.payOnPickupKnownOnly);
  const [courierAssembles, setCourierAssembles] = useState(settings.courierAssembles);
  const [rows, setRows] = useState<Row[]>(() => settings.hours.map((h) => ({ ...h, key: nextKey++ })));
  const [notice, setNotice] = useState<string | null>(null);
  const changed = () => setNotice(null);

  const save = useMutation({
    mutationFn: () =>
      updateDeliverySettings({
        enabled,
        pickupAddress: address.trim() || undefined,
        prepMinutes: prep,
        payOnPickup: payments,
        autoAccept,
        payOnPickupKnownOnly: knownOnly,
        courierAssembles,
        hours: rows.map(({ day, opens, closes }) => ({ day, opens, closes })),
      }),
    onSuccess: (saved) => {
      queryClient.setQueryData(DELIVERY_SETTINGS_KEY, saved);
      setRows(saved.hours.map((h) => ({ ...h, key: nextKey++ })));
      setNotice(t.saved);
    },
  });

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    save.mutate();
  }

  function togglePayment(payment: Payment, on: boolean) {
    changed();
    setPayments((current) =>
      on ? PAYMENTS.filter((p) => p === payment || current.includes(p)) : current.filter((p) => p !== payment),
    );
  }

  function updateRow(key: number, patch: Partial<Row>) {
    changed();
    setRows((current) => current.map((row) => (row.key === key ? { ...row, ...patch } : row)));
  }

  function addRow() {
    changed();
    // O próximo dia sem horário, para o caso comum de preencher a semana de cima para baixo.
    const used = new Set(rows.map((row) => row.day));
    const day = WEEK.find((d) => !used.has(d)) ?? "MONDAY";
    setRows((current) => [...current, { key: nextKey++, day, opens: "18:00", closes: "23:00" }]);
  }

  return (
    <form onSubmit={onSubmit} className="flex flex-col gap-6 px-4 py-6 sm:px-7">
      <header className="flex flex-wrap items-end gap-4">
        <div className="mr-auto flex max-w-2xl flex-col gap-1">
          <h1 className="text-2xl font-bold tracking-tight">{t.title}</h1>
          <p className="text-sm text-muted-foreground">{t.subtitle}</p>
        </div>
        <Button type="submit" size="xl" disabled={save.isPending}>
          {save.isPending ? t.saving : t.save}
        </Button>
      </header>

      {notice && (
        <p role="status" className="text-sm text-success">
          {notice}
        </p>
      )}
      {save.isError && (
        <p role="alert" className="text-sm text-destructive">
          {save.error.message}
        </p>
      )}

      <section className="rounded-2xl border border-border bg-card p-5 sm:p-6">
        <Toggle
          checked={enabled}
          onChange={(value) => {
            changed();
            setEnabled(value);
          }}
          label={t.enabled}
          description={t.enabledHint}
        />
      </section>

      <div className="grid items-start gap-5 xl:grid-cols-2">
        <section
          aria-labelledby={`${id}pickup`}
          className="flex flex-col gap-4 rounded-2xl border border-border bg-card p-5 sm:p-6"
        >
          <h2 id={`${id}pickup`} className="text-lg font-semibold">
            {t.pickup.title}
          </h2>
          <div className="flex flex-col gap-2">
            <Label htmlFor={`${id}address`} className="text-muted-foreground">
              {t.pickup.address}
            </Label>
            <Input
              id={`${id}address`}
              value={address}
              maxLength={200}
              placeholder={t.pickup.addressPlaceholder}
              onChange={(event) => {
                changed();
                setAddress(event.target.value);
              }}
              className="h-11"
            />
            <span className="text-sm text-muted-foreground">{t.pickup.addressHint}</span>
          </div>
          <div className="flex flex-col gap-2">
            <Label htmlFor={`${id}prep`} className="text-muted-foreground">
              {t.pickup.prep}
            </Label>
            <Select
              id={`${id}prep`}
              value={String(prep)}
              onValueChange={(value) => {
                changed();
                setPrep(Number(value));
              }}
              options={(PREP_OPTIONS.includes(prep) ? PREP_OPTIONS : [...PREP_OPTIONS, prep].sort((a, b) => a - b)).map(
                (minutes) => ({ value: String(minutes), label: t.pickup.prepOption(minutes) }),
              )}
              className="h-11 max-w-xs"
            />
            <span className="text-sm text-muted-foreground">{t.pickup.prepHint}</span>
          </div>
          <fieldset className="flex flex-col gap-2">
            <legend className="mb-2 text-sm text-muted-foreground">{t.pickup.payments}</legend>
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
                  {t.pickup.pay[payment]}
                </label>
              ))}
            </div>
          </fieldset>
          <Toggle
            checked={autoAccept}
            onChange={(value) => {
              changed();
              setAutoAccept(value);
            }}
            label={t.pickup.autoAccept}
            description={t.pickup.autoAcceptHint}
          />
          <Toggle
            checked={knownOnly}
            onChange={(value) => {
              changed();
              setKnownOnly(value);
            }}
            label={t.pickup.knownOnly}
            description={t.pickup.knownOnlyHint}
          />
          <Toggle
            checked={courierAssembles}
            onChange={(value) => {
              changed();
              setCourierAssembles(value);
            }}
            label={t.pickup.courierAssembles}
            description={t.pickup.courierAssemblesHint}
          />
        </section>

        <div className="flex flex-col gap-5">
          <section
            aria-labelledby={`${id}hours`}
            className="flex flex-col gap-4 rounded-2xl border border-border bg-card p-5 sm:p-6"
          >
            <div className="flex flex-col gap-1">
              <h2 id={`${id}hours`} className="text-lg font-semibold">
                {t.hours.title}
              </h2>
              <p className="text-sm text-muted-foreground">{t.hours.text}</p>
            </div>
            {rows.length === 0 ? (
              <p className="text-sm text-muted-foreground">{t.hours.empty}</p>
            ) : (
              <ul className="flex flex-col gap-3">
                {rows.map((row) => (
                  <li key={row.key} className="flex flex-wrap items-end gap-2">
                    <div className="flex min-w-36 flex-1 flex-col gap-1">
                      <Label htmlFor={`${id}day${row.key}`} className="text-xs text-muted-foreground">
                        {t.hours.day}
                      </Label>
                      <Select
                        id={`${id}day${row.key}`}
                        value={row.day}
                        onValueChange={(value) => updateRow(row.key, { day: value as Weekday })}
                        options={WEEK.map((day) => ({ value: day, label: t.hours.days[day] }))}
                        className="h-11"
                      />
                    </div>
                    <div className="flex w-28 flex-col gap-1">
                      <Label htmlFor={`${id}opens${row.key}`} className="text-xs text-muted-foreground">
                        {t.hours.opens}
                      </Label>
                      <Input
                        id={`${id}opens${row.key}`}
                        type="time"
                        required
                        value={row.opens}
                        onChange={(event) => updateRow(row.key, { opens: event.target.value })}
                        className="h-11"
                      />
                    </div>
                    <div className="flex w-28 flex-col gap-1">
                      <Label htmlFor={`${id}closes${row.key}`} className="text-xs text-muted-foreground">
                        {t.hours.closes}
                      </Label>
                      <Input
                        id={`${id}closes${row.key}`}
                        type="time"
                        required
                        value={row.closes}
                        onChange={(event) => updateRow(row.key, { closes: event.target.value })}
                        className="h-11"
                      />
                    </div>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-lg"
                      aria-label={t.hours.remove(t.hours.days[row.day], row.opens)}
                      onClick={() => {
                        changed();
                        setRows((current) => current.filter((r) => r.key !== row.key));
                      }}
                    >
                      <X aria-hidden />
                    </Button>
                    {row.closes < row.opens && (
                      <span className="basis-full text-xs text-muted-foreground">{t.hours.overnight}</span>
                    )}
                  </li>
                ))}
              </ul>
            )}
            <Button type="button" variant="outline" className="h-11 self-start" onClick={addRow}>
              <Plus aria-hidden />
              {t.hours.add}
            </Button>
          </section>

          <section
            aria-labelledby={`${id}billing`}
            className="flex flex-col gap-2 rounded-2xl border border-border bg-card p-5 sm:p-6"
          >
            <h2 id={`${id}billing`} className="text-lg font-semibold">
              {t.billing.title}
            </h2>
            <p className="font-semibold">{t.billing.price}</p>
            <p className="text-sm text-muted-foreground">{t.billing.text}</p>
          </section>

          <section
            aria-labelledby={`${id}whatsapp`}
            className="flex flex-col gap-4 rounded-2xl border border-border bg-card p-5 sm:p-6"
          >
            <h2 id={`${id}whatsapp`} className="text-lg font-semibold">
              {t.whatsapp.title}
            </h2>
            <WhatsAppSettings />
          </section>
        </div>
      </div>

      <section
        aria-labelledby={`${id}area`}
        className="flex flex-col gap-4 rounded-2xl border border-border bg-card p-5 sm:p-6"
      >
        <h2 id={`${id}area`} className="text-lg font-semibold">
          {t.area.title}
        </h2>
        <DeliveryAreaSettings pickupAddress={address} />
      </section>
    </form>
  );
}

/** Um interruptor de verdade (checkbox com role="switch"), com o título e a explicação no rótulo. */
function Toggle({
  checked,
  onChange,
  label,
  description,
}: {
  checked: boolean;
  onChange: (value: boolean) => void;
  label: string;
  description: string;
}) {
  return (
    <label className="flex items-start gap-4">
      <span className="flex flex-1 flex-col gap-0.5">
        <span className="font-medium">{label}</span>
        <span className="text-sm text-muted-foreground">{description}</span>
      </span>
      <input
        type="checkbox"
        role="switch"
        checked={checked}
        onChange={(event) => onChange(event.target.checked)}
        className="mt-1 size-5 shrink-0 accent-primary"
      />
    </label>
  );
}
