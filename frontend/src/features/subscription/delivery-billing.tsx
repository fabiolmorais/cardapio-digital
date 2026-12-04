"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Bike } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Label } from "@/components/ui/label";
import { Select } from "@/components/ui/select";
import { formatCents } from "@/lib/format";
import { messages } from "@/messages/pt-BR";
import { cn } from "cn";
import {
  changeDeliveryBillingDay,
  DELIVERY_BILLING_KEY,
  DELIVERY_INVOICES_KEY,
  fetchDeliveryBilling,
  fetchDeliveryInvoices,
  formatDate,
  type DeliveryBilling as Billing,
  type DeliveryInvoice,
} from "./subscription-api";

const t = messages.subscription.delivery;
const DAYS = Array.from({ length: 28 }, (_, i) => ({ value: String(i + 1), label: t.dayOption(i + 1) }));

/** Um dia do calendário (2026-11-17) como 17/11/2026, sem passar por fuso. */
function formatDay(ymd: string) {
  const [year, month, day] = ymd.split("-");
  return `${day}/${month}/${year}`;
}

/** O último dia de um período que fecha à meia-noite: o dia anterior ao fechamento. */
function lastDay(end: string, timeZone: string) {
  return formatDate(new Date(Date.parse(end) - 1).toISOString(), timeZone);
}

/**
 * A cobrança do delivery na tela Assinatura (ADR 0017): o período aberto com a estimativa, o dia do
 * fechamento (o dono escolhe) e as faturas fechadas.
 */
export function DeliveryBilling({ timeZone, isOwner }: { timeZone: string; isOwner: boolean }) {
  const billing = useQuery({ queryKey: DELIVERY_BILLING_KEY, queryFn: fetchDeliveryBilling, retry: false });
  const invoices = useQuery({ queryKey: DELIVERY_INVOICES_KEY, queryFn: fetchDeliveryInvoices, retry: false });

  return (
    <section aria-label={t.title} className="flex flex-col gap-4 rounded-2xl border border-border bg-card p-5">
      <div className="flex items-center gap-3">
        <span className="flex size-10 shrink-0 items-center justify-center rounded-xl bg-primary/15 text-brand-text">
          <Bike aria-hidden className="size-5" />
        </span>
        <h2 className="text-lg font-semibold">{t.title}</h2>
      </div>
      {billing.isError ? (
        <p role="alert" className="text-destructive">
          {t.loadError}
        </p>
      ) : billing.data ? (
        <>
          <Period billing={billing.data} timeZone={timeZone} />
          <ClosingDay billing={billing.data} isOwner={isOwner} />
          {invoices.data && invoices.data.length > 0 && <Invoices invoices={invoices.data} timeZone={timeZone} />}
        </>
      ) : (
        <p className="text-muted-foreground">{messages.subscription.loading}</p>
      )}
    </section>
  );
}

function Period({ billing, timeZone }: { billing: Billing; timeZone: string }) {
  const price = formatCents(billing.pricePerOrderCents);
  const { estimate, periodStart, periodEnd } = billing;
  return (
    <>
      {billing.overdue && (
        <p
          role="alert"
          className="rounded-xl border border-destructive/40 bg-destructive/10 p-3 text-sm text-destructive"
        >
          {t.overdue}
        </p>
      )}
      <p className="text-sm text-muted-foreground">{t.pitch(price, formatCents(billing.minimumCents))}</p>
      {periodStart && periodEnd && estimate && (
        <div className="flex flex-col gap-2">
          <p className="font-medium">
            {t.period(formatDate(periodStart, timeZone), lastDay(periodEnd, timeZone))} ·{" "}
            {t.closesOn(formatDate(periodEnd, timeZone))}
          </p>
          {billing.trial ? (
            <p className="text-sm text-muted-foreground">{t.trial}</p>
          ) : (
            <dl className="flex flex-col gap-1.5 text-sm">
              <Row label={t.orders(estimate.orders, price)} value={formatCents(estimate.ordersCents)} />
              <Row
                label={t.minimum}
                value={estimate.minimumCents > 0 ? formatCents(estimate.minimumCents) : t.minimumOff}
              />
              <Row label={t.estimate} value={formatCents(estimate.amountCents)} strong />
            </dl>
          )}
          <p className="text-xs text-muted-foreground">{t.rule}</p>
        </div>
      )}
    </>
  );
}

function Row({ label, value, strong }: { label: string; value: string; strong?: boolean }) {
  return (
    <div className={cn("flex items-center justify-between gap-4", strong && "border-t border-border pt-1.5")}>
      <dt className={cn(strong ? "font-semibold" : "text-muted-foreground")}>{label}</dt>
      <dd className={cn("tabular-nums", strong && "font-semibold")}>{value}</dd>
    </div>
  );
}

function ClosingDay({ billing, isOwner }: { billing: Billing; isOwner: boolean }) {
  const queryClient = useQueryClient();
  const change = useMutation({
    mutationFn: changeDeliveryBillingDay,
    onSuccess: (updated) => queryClient.setQueryData(DELIVERY_BILLING_KEY, updated),
  });
  const upcoming = billing.nextBillingDay ?? billing.billingDay;
  return (
    <div className="flex flex-col gap-2">
      {isOwner ? (
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="delivery-billing-day">{t.dayLabel}</Label>
          <Select
            id="delivery-billing-day"
            options={DAYS}
            value={String(upcoming)}
            onValueChange={(value) => change.mutate(Number(value))}
            className="sm:max-w-56"
          />
        </div>
      ) : (
        <p className="text-sm">{t.dayFixed(billing.billingDay)}</p>
      )}
      {billing.nextBillingDay !== null && billing.nextBillingDay !== undefined && (
        <p role="status" className="text-sm text-muted-foreground">
          {t.nextDay(billing.nextBillingDay)}
        </p>
      )}
      {!isOwner && <p className="text-xs text-muted-foreground">{t.dayOwnerOnly}</p>}
      {change.isError && (
        <p role="alert" className="text-sm text-destructive">
          {t.dayError}
        </p>
      )}
    </div>
  );
}

function Invoices({ invoices, timeZone }: { invoices: DeliveryInvoice[]; timeZone: string }) {
  return (
    <div className="flex flex-col gap-2">
      <h3 className="font-semibold">{t.invoices}</h3>
      <ul className="flex flex-col divide-y divide-border">
        {invoices.map((invoice) => (
          <li key={invoice.id} className="flex flex-wrap items-center gap-x-4 gap-y-1 py-2.5 text-sm">
            <span className="mr-auto flex flex-col">
              <span className="font-medium">
                {t.invoice(formatDate(invoice.periodStart, timeZone), lastDay(invoice.periodEnd, timeZone))}
              </span>
              <span className="text-muted-foreground">
                {t.invoiceOrders(invoice.orders)} ·{" "}
                {invoice.paidAt ? t.paid(formatDate(invoice.paidAt, timeZone)) : t.due(formatDay(invoice.dueDate))}
              </span>
            </span>
            <span className="font-semibold tabular-nums">{formatCents(invoice.amountCents)}</span>
            <Badge
              variant={
                invoice.status === "OVERDUE" ? "destructive" : invoice.status === "OPEN" ? "outline" : "secondary"
              }
            >
              {t.status[invoice.status]}
            </Badge>
          </li>
        ))}
      </ul>
    </div>
  );
}
