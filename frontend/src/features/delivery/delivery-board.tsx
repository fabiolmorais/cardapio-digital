"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useCallback, useState } from "react";
import { Button } from "@/components/ui/button";
import { playChime } from "@/features/calls/alert-sound";
import { elapsed, useNow } from "@/features/calls/call-queue";
import { Badge, ColumnHead, Timer, TONE, waitLevel, type Tone } from "@/features/live/live-ui";
import { SoundTag } from "@/features/live/sound-tag";
import { ItemChoicesText } from "@/features/orders/item-choices";
import { clock } from "@/features/tabs/open-tabs";
import { useRequiredSession } from "@/lib/auth/use-required-session";
import { formatCents, formatDistance } from "@/lib/format";
import { formatPhone } from "@/lib/masks";
import { messages } from "@/messages/pt-BR";
import { cn } from "cn";
import {
  acceptDeliveryOrder,
  deliverDeliveryOrder,
  DELIVERY_BOARD_KEY,
  dispatchDeliveryOrder,
  pauseDelivery,
  pickUpDeliveryOrder,
  type DeliveryBoard as Board,
  type DeliveryBoardOrder,
} from "./delivery-api";
import { RefuseDeliveryDialog } from "./refuse-delivery-dialog";
import { useDeliveryBoard } from "./use-delivery-board";

const t = messages.panel.delivery;
const tc = messages.panel.calls;
/** Os tempos de preparo num toque; o padrão do restaurante entra na lista se não for um deles. */
const PREP_CHOICES = [15, 20, 30, 45];

type Column = "received" | "accepted" | "ready";

function columnOf(order: DeliveryBoardOrder): Column {
  if (order.status === "RECEIVED") return "received";
  if (order.status === "ACCEPTED") return "accepted";
  return "ready";
}

/** O que falta cobrar: "Dinheiro na retirada, troco para R$ 100,00". */
function paymentText(order: DeliveryBoardOrder) {
  const method = t.payment[order.payment];
  return order.changeForCents ? `${method}, ${t.change(formatCents(order.changeForCents))}` : method;
}

/**
 * O painel Delivery (desenho "Painel · Pedidos de delivery"): os pedidos do link em três colunas.
 * Os novos se aceitam com o tempo de preparo (vão para a cozinha) ou se recusam com o motivo; em
 * preparo, mostra quanto a cozinha já fez; pronto (a cozinha terminou), a retirada termina quando
 * a equipe recebe e entrega. Atualiza pelo tempo real e toca o som a cada pedido novo.
 */
export function DeliveryBoard() {
  const { status } = useRequiredSession();
  const { board, connected } = useDeliveryBoard(
    status === "authenticated",
    useCallback(() => playChime(), []),
  );

  if (board.isError && !board.data) {
    return (
      <div className="flex flex-col items-start gap-3 px-4 py-6 sm:px-7">
        <p role="alert">{t.loadError}</p>
        <Button variant="outline" onClick={() => void board.refetch()}>
          {t.retry}
        </Button>
      </div>
    );
  }
  if (!board.data) {
    return <p className="px-4 py-6 text-muted-foreground sm:px-7">{t.loading}</p>;
  }
  return <BoardView board={board.data} connected={connected} />;
}

function BoardView({ board, connected }: { board: Board; connected: boolean }) {
  const now = useNow();
  const [refusing, setRefusing] = useState<DeliveryBoardOrder | null>(null);
  const columns: Record<Column, DeliveryBoardOrder[]> = { received: [], accepted: [], ready: [] };
  board.orders.forEach((order) => columns[columnOf(order)].push(order));
  const state = board.paused ? "paused" : board.open ? "open" : "closed";

  return (
    <div className="flex flex-col gap-5 px-4 py-6 sm:px-7">
      <header className="flex flex-wrap items-center gap-3">
        <div className="mr-auto flex flex-col gap-1">
          <h1 className="text-[28px] leading-[34px] font-bold tracking-tight">{t.title}</h1>
          <p className="text-sm text-muted-foreground">
            {board.enabled ? t.summary(t.state[state], board.prepMinutes, board.placedToday) : t.off}
          </p>
        </div>
        <SoundTag />
        {!connected && (
          <span role="status" className="text-sm text-muted-foreground">
            {tc.reconnecting}
          </span>
        )}
        {board.enabled && (
          <>
            <Badge tone={state === "open" ? "ok" : "warn"}>{t.badge[state]}</Badge>
            <PauseButton paused={board.paused} />
          </>
        )}
      </header>

      <div className="grid gap-4 xl:grid-cols-3">
        <Lane
          column="received"
          title={t.columns.received}
          hint={t.columns.receivedHint}
          tone="accent"
          orders={columns.received}
        >
          {(order) => (
            <NewOrder key={order.id} order={order} now={now} board={board} onRefuse={() => setRefusing(order)} />
          )}
        </Lane>
        <Lane column="accepted" title={t.columns.accepted} orders={columns.accepted}>
          {(order) => <CookingOrder key={order.id} order={order} />}
        </Lane>
        <Lane column="ready" title={t.columns.ready} hint={t.columns.readyHint} orders={columns.ready}>
          {(order) => <ReadyOrder key={order.id} order={order} />}
        </Lane>
      </div>

      <RefuseDeliveryDialog order={refusing} onClose={() => setRefusing(null)} />
    </div>
  );
}

function PauseButton({ paused }: { paused: boolean }) {
  const queryClient = useQueryClient();
  const pause = useMutation({
    mutationFn: () => pauseDelivery(!paused),
    onSettled: () => queryClient.invalidateQueries({ queryKey: DELIVERY_BOARD_KEY }),
  });
  return (
    <>
      <Button variant="outline" className="h-11" disabled={pause.isPending} onClick={() => pause.mutate()}>
        {paused ? t.resume : t.pause}
      </Button>
      {pause.error && (
        <p role="alert" className="w-full text-sm text-destructive">
          {pause.error.message}
        </p>
      )}
    </>
  );
}

function Lane({
  column,
  title,
  hint,
  tone,
  orders,
  children,
}: {
  column: Column;
  title: string;
  hint?: string;
  tone?: Tone;
  orders: DeliveryBoardOrder[];
  children: (order: DeliveryBoardOrder) => React.ReactNode;
}) {
  const id = `delivery-${column}`;
  return (
    <section aria-labelledby={id} className="flex flex-col rounded-3xl border border-border bg-card">
      <ColumnHead id={id} title={title} count={orders.length} hint={hint} tone={orders.length > 0 ? tone : undefined} />
      <div className="flex flex-col gap-3 px-3 pb-3">
        {orders.length === 0 && <p className="px-1 pb-2 text-sm text-muted-foreground">{t.empty[column]}</p>}
        {orders.map(children)}
      </div>
    </section>
  );
}

/** O número do pedido numa caixa, com "RETIRA" (ou "ENTREGA") em cima. */
function NumberBox({ order, tone }: { order: DeliveryBoardOrder; tone?: Tone }) {
  return (
    <span
      className={cn(
        "flex h-13 min-w-13 shrink-0 flex-col items-center justify-center rounded-[14px] px-2 text-xl leading-5 font-bold",
        tone ? TONE[tone] : "bg-secondary",
      )}
    >
      <span
        className={cn("mb-0.5 text-[9px] leading-3 font-semibold tracking-[.6px]", !tone && "text-muted-foreground")}
      >
        {t.kind[order.kind].toUpperCase()}
      </span>
      {order.number}
    </span>
  );
}

function Card({
  order,
  children,
  highlight,
}: {
  order: DeliveryBoardOrder;
  children: React.ReactNode;
  highlight?: boolean;
}) {
  return (
    <article
      aria-label={t.orderLabel(order.number, t.kind[order.kind].toLowerCase(), order.customerName)}
      className={cn(
        "flex flex-col gap-3 rounded-[20px] border border-border bg-background p-3.5",
        highlight && "border-primary/50 ring-3 ring-primary/15",
      )}
    >
      {children}
    </article>
  );
}

function Head({
  order,
  detail,
  side,
  tone,
}: {
  order: DeliveryBoardOrder;
  detail: string;
  side: React.ReactNode;
  tone?: Tone;
}) {
  return (
    <div className="flex items-center gap-2.5">
      <NumberBox order={order} tone={tone} />
      <span className="flex min-w-0 flex-1 flex-col gap-0.5">
        <span className="truncate font-semibold">{order.customerName}</span>
        <span className="text-[13px] text-muted-foreground">{detail}</span>
      </span>
      {side}
    </div>
  );
}

function Row({ children, strong }: { children: React.ReactNode; strong?: boolean }) {
  return (
    <div
      className={cn("flex justify-between gap-3 text-[13px]", strong && "border-t border-border pt-1 font-semibold")}
    >
      {children}
    </div>
  );
}

/** Para onde entregar: a cópia do endereço do pedido, a referência e a distância pela rota. */
function Destination({ order }: { order: DeliveryBoardOrder }) {
  const to = order.destination;
  if (!to) return null;
  return (
    <p className="flex flex-col gap-0.5 rounded-xl bg-muted px-3 py-2 text-[13px]">
      <span className="text-muted-foreground">{t.destination(formatDistance(to.distanceMeters))}</span>
      <span className="font-medium">{to.address}</span>
      {to.reference && <span className="text-muted-foreground">{t.reference(to.reference)}</span>}
    </p>
  );
}

/** A taxa de entrega, no pedido de entrega. */
function FeeRow({ order }: { order: DeliveryBoardOrder }) {
  if (order.kind !== "DELIVERY") return null;
  return (
    <Row>
      <span className="text-muted-foreground">{t.deliveryFee}</span>
      <span className="font-mono tabular-nums">
        {order.deliveryFeeCents > 0 ? formatCents(order.deliveryFeeCents) : t.free}
      </span>
    </Row>
  );
}

function NewOrder({
  order,
  now,
  board,
  onRefuse,
}: {
  order: DeliveryBoardOrder;
  now: number;
  board: Board;
  onRefuse: () => void;
}) {
  const queryClient = useQueryClient();
  const choices = PREP_CHOICES.includes(board.prepMinutes)
    ? PREP_CHOICES
    : [...PREP_CHOICES, board.prepMinutes].sort((a, b) => a - b);
  const [minutes, setMinutes] = useState(board.prepMinutes);
  const accept = useMutation({
    mutationFn: () => acceptDeliveryOrder(order.id, minutes),
    onSettled: () => queryClient.invalidateQueries({ queryKey: DELIVERY_BOARD_KEY }),
  });
  const waited = (now - Date.parse(order.placedAt)) / 1000;
  const readyAt = clock(new Date(now + minutes * 60_000).toISOString());
  const items = order.items.filter((item) => item.status !== "CANCELED");

  return (
    <Card order={order} highlight>
      <Head
        order={order}
        tone="accent"
        detail={t.customer(formatPhone(order.customerPhone ?? ""), order.finishedOrders)}
        side={<Timer level={waitLevel(waited)}>{elapsed(waited)}</Timer>}
      />
      <div className="flex flex-col gap-1">
        {items.map((item, index) => (
          <Row key={index}>
            <span>
              {item.quantity}× {item.name}
              <ItemChoicesText of={item.choices} className="text-[12px]" />
              {item.note && <span className="block text-[12px] text-muted-foreground">{item.note}</span>}
            </span>
            <span className="font-mono tabular-nums">{formatCents(item.unitPriceCents * item.quantity)}</span>
          </Row>
        ))}
        <FeeRow order={order} />
        <Row strong>
          <span>{paymentText(order)}</span>
          <span className="font-mono tabular-nums">{formatCents(order.totalCents)}</span>
        </Row>
      </div>
      <Destination order={order} />
      <div className="flex flex-col gap-1.5">
        <span className="text-[13px] text-muted-foreground">{t.prepLabel}</span>
        <div role="group" aria-label={t.prepLabel} className="flex flex-wrap gap-1.5">
          {choices.map((option) => (
            <button
              key={option}
              type="button"
              aria-pressed={option === minutes}
              onClick={() => setMinutes(option)}
              className={cn(
                "h-11 rounded-[10px] border border-input bg-muted px-3 text-[13px] font-semibold focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none",
                option === minutes && "border-primary/60 bg-primary/15 text-brand-text",
              )}
            >
              {t.minutes(option)}
            </button>
          ))}
        </div>
      </div>
      {accept.error && (
        <p role="alert" className="text-sm text-destructive">
          {accept.error.message}
        </p>
      )}
      <div className="flex gap-2">
        <Button variant="destructive" className="h-11 flex-1" disabled={accept.isPending} onClick={onRefuse}>
          {t.refuse}
        </Button>
        <Button className="h-11 flex-2" disabled={accept.isPending} onClick={() => accept.mutate()}>
          {accept.isPending ? t.accepting : t.accept(readyAt)}
        </Button>
      </div>
    </Card>
  );
}

function CookingOrder({ order }: { order: DeliveryBoardOrder }) {
  const items = order.items.filter((item) => item.status !== "CANCELED");
  const done = items.filter((item) => item.status === "READY" || item.status === "DELIVERED").length;
  const cooking = done > 0 || items.some((item) => item.status === "PREPARING");
  return (
    <Card order={order}>
      <Head
        order={order}
        detail={t.progress(order.readyBy ? clock(order.readyBy) : "—", done, items.length)}
        side={<Badge tone={cooking ? "warn" : "neutral"}>{cooking ? t.kitchen.cooking : t.kitchen.queued}</Badge>}
      />
      <Destination order={order} />
      <Row>
        <span>{paymentText(order)}</span>
        <span className="font-mono tabular-nums">{formatCents(order.totalCents)}</span>
      </Row>
    </Card>
  );
}

function ReadyOrder({ order }: { order: DeliveryBoardOrder }) {
  const queryClient = useQueryClient();
  const settle = () => queryClient.invalidateQueries({ queryKey: DELIVERY_BOARD_KEY });
  const pickUp = useMutation({ mutationFn: () => pickUpDeliveryOrder(order.id), onSettled: settle });
  const dispatch = useMutation({ mutationFn: () => dispatchDeliveryOrder(order.id), onSettled: settle });
  const deliver = useMutation({ mutationFn: () => deliverDeliveryOrder(order.id), onSettled: settle });
  const out = order.status === "OUT_FOR_DELIVERY";
  const ready = order.status === "READY";
  const error = pickUp.error ?? dispatch.error ?? deliver.error;
  const detail = out
    ? order.dispatchedAt
      ? t.outSince(clock(order.dispatchedAt))
      : ""
    : order.readyAt
      ? t.waitingSince(clock(order.readyAt))
      : "";
  return (
    <Card order={order}>
      <Head
        order={order}
        tone={out ? undefined : "info"}
        detail={detail}
        side={<Badge tone={out ? "neutral" : "info"}>{out ? t.kitchen.out : t.kitchen.ready}</Badge>}
      />
      <Destination order={order} />
      <Row strong>
        <span>{t.receive(paymentText(order))}</span>
        <span className="font-mono tabular-nums">{formatCents(order.totalCents)}</span>
      </Row>
      {error && (
        <p role="alert" className="text-sm text-destructive">
          {error.message}
        </p>
      )}
      {order.kind === "PICKUP" && ready && (
        <Button className="h-11" disabled={pickUp.isPending} onClick={() => pickUp.mutate()}>
          {pickUp.isPending ? t.pickingUp : t.pickUp}
        </Button>
      )}
      {order.kind === "DELIVERY" && ready && (
        <Button className="h-11" disabled={dispatch.isPending} onClick={() => dispatch.mutate()}>
          {dispatch.isPending ? t.dispatching : t.dispatch}
        </Button>
      )}
      {order.kind === "DELIVERY" && out && (
        <Button className="h-11" disabled={deliver.isPending} onClick={() => deliver.mutate()}>
          {deliver.isPending ? t.delivering : t.deliver}
        </Button>
      )}
    </Card>
  );
}
