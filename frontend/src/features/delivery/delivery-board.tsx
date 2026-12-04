"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useCallback, useState } from "react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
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
  type DeliveryBoardTrip,
} from "./delivery-api";
import { RefuseDeliveryDialog } from "./refuse-delivery-dialog";
import { TripDialog } from "./trip-dialog";
import { useDeliveryBoard } from "./use-delivery-board";

const t = messages.panel.delivery;
const tc = messages.panel.calls;
const tt = t.trip;
/** Os tempos de preparo num toque; o padrão do restaurante entra na lista se não for um deles. */
const PREP_CHOICES = [15, 20, 30, 45];

type Column = "received" | "accepted" | "ready" | "out";

function columnOf(order: DeliveryBoardOrder): Column {
  if (order.status === "RECEIVED") return "received";
  if (order.status === "ACCEPTED") return "accepted";
  if (order.status === "OUT_FOR_DELIVERY") return "out";
  return "ready";
}

/** As iniciais do entregador no avatar ("Diego" → "DI", "Ana Paula" → "AP"). */
function initials(name: string) {
  const words = name.trim().split(/\s+/);
  return (words.length > 1 ? words[0][0] + words[words.length - 1][0] : words[0].slice(0, 2)).toUpperCase();
}

/** O que falta cobrar: "Dinheiro na retirada, troco para R$ 100,00" (ou "na entrega", no delivery). */
function paymentText(order: DeliveryBoardOrder) {
  const method = (order.kind === "DELIVERY" ? t.paymentOnDelivery : t.payment)[order.payment];
  return order.changeForCents ? `${method}, ${t.change(formatCents(order.changeForCents))}` : method;
}

/**
 * O painel Delivery (desenho "Painel · Pedidos de delivery"): os pedidos do link em três colunas.
 * Os novos se aceitam com o tempo de preparo (vão para a cozinha) ou se recusam com o motivo; em
 * preparo, mostra quanto a cozinha já fez; pronto (a cozinha terminou), a retirada termina quando
 * a equipe recebe e entrega. Atualiza pelo tempo real e toca o som a cada pedido novo.
 *
 * A viagem do entregador (D3.2): com entregadores na equipe, os pedidos de entrega prontos ganham a
 * marcação; "Montar viagem" escolhe quem leva e a ordem, e todos saem juntos para a coluna "Na rua",
 * onde a viagem mostra as paradas até a última ser entregue.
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
  const [picked, setPicked] = useState<string[]>([]);
  const [assembling, setAssembling] = useState(false);
  const columns: Record<Column, DeliveryBoardOrder[]> = { received: [], accepted: [], ready: [], out: [] };
  board.orders.forEach((order) => columns[columnOf(order)].push(order));
  const state = board.paused ? "paused" : board.open ? "open" : "closed";
  const byId = new Map(board.orders.map((order) => [order.id, order]));
  // Com entregadores, os pedidos de entrega prontos podem ir numa viagem; a marcação some se o pedido sai.
  const canPick = board.couriers.length > 0;
  const pickable = (order: DeliveryBoardOrder) => canPick && order.kind === "DELIVERY" && order.status === "READY";
  const chosen = picked
    .map((id) => byId.get(id))
    .filter((order): order is DeliveryBoardOrder => order !== undefined && pickable(order));
  const onTrip = new Set(board.trips.flatMap((trip) => trip.stops.map((stop) => stop.id)));
  const loose = columns.out.filter((order) => !onTrip.has(order.id));
  const toggle = (id: string) =>
    setPicked((current) => (current.includes(id) ? current.filter((other) => other !== id) : [...current, id]));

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

      <div className="grid gap-4 lg:grid-cols-2 2xl:grid-cols-4">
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
        <Lane
          column="ready"
          title={t.columns.ready}
          hint={t.columns.readyHint}
          orders={columns.ready}
          footer={
            columns.ready.some(pickable) && (
              <Button className="h-12" disabled={chosen.length === 0} onClick={() => setAssembling(true)}>
                {chosen.length === 0 ? tt.none : tt.assemble(chosen.length)}
              </Button>
            )
          }
        >
          {(order) => (
            <ReadyOrder
              key={order.id}
              order={order}
              picked={pickable(order) ? picked.includes(order.id) : undefined}
              onPick={() => toggle(order.id)}
            />
          )}
        </Lane>
        <Lane
          column="out"
          title={t.columns.out}
          orders={loose}
          count={board.trips.length + loose.length}
          before={board.trips.map((trip) => (
            <TripCard key={trip.id} trip={trip} orders={byId} />
          ))}
        >
          {(order) => <ReadyOrder key={order.id} order={order} />}
        </Lane>
      </div>

      <RefuseDeliveryDialog order={refusing} onClose={() => setRefusing(null)} />
      <TripDialog
        open={assembling && chosen.length > 0}
        orders={chosen}
        couriers={board.couriers}
        trips={board.trips}
        onClose={() => setAssembling(false)}
        onDispatched={() => {
          setAssembling(false);
          setPicked([]);
        }}
      />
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
  count = orders.length,
  before,
  footer,
  children,
}: {
  column: Column;
  title: string;
  hint?: string;
  tone?: Tone;
  orders: DeliveryBoardOrder[];
  /** Quantos cartões a coluna tem, se não forem só os pedidos (as viagens na rua). */
  count?: number;
  before?: React.ReactNode;
  footer?: React.ReactNode;
  children: (order: DeliveryBoardOrder) => React.ReactNode;
}) {
  const id = `delivery-${column}`;
  return (
    <section aria-labelledby={id} className="flex flex-col rounded-3xl border border-border bg-card">
      <ColumnHead id={id} title={title} count={count} hint={hint} tone={count > 0 ? tone : undefined} />
      <div className="flex flex-col gap-3 px-3 pb-3">
        {count === 0 && <p className="px-1 pb-2 text-sm text-muted-foreground">{t.empty[column]}</p>}
        {before}
        {orders.map(children)}
        {footer}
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

/**
 * O pedido pronto (ou que saiu sozinho, sem viagem). Com {@code picked} definido, é um pedido de entrega
 * que pode ir na viagem: a marcação aparece ao lado do número.
 */
function ReadyOrder({ order, picked, onPick }: { order: DeliveryBoardOrder; picked?: boolean; onPick?: () => void }) {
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
  const head = (
    <Head
      order={order}
      tone={out ? undefined : "info"}
      detail={detail}
      side={<Badge tone={out ? "neutral" : "info"}>{out ? t.kitchen.out : t.kitchen.ready}</Badge>}
    />
  );
  return (
    <Card order={order} highlight={picked}>
      {picked === undefined ? (
        head
      ) : (
        <div className="flex items-center gap-3">
          <Checkbox
            className="size-5"
            checked={picked}
            onCheckedChange={() => onPick?.()}
            aria-label={tt.pick(order.number, order.customerName)}
          />
          <div className="min-w-0 flex-1">{head}</div>
        </div>
      )}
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

/** A viagem na rua (desenho): quem leva, quando saiu, quantas já entregou e as paradas na ordem. */
function TripCard({ trip, orders }: { trip: DeliveryBoardTrip; orders: Map<string, DeliveryBoardOrder> }) {
  const done = trip.stops.filter((stop) => stop.status === "DELIVERED").length;
  return (
    <article
      aria-label={tt.card(trip.courierName, trip.stops.length)}
      className="flex flex-col gap-3 rounded-[20px] border border-border bg-background p-3.5"
    >
      <div className="flex items-center gap-2.5">
        <span
          aria-hidden
          className="flex size-10 shrink-0 items-center justify-center rounded-full bg-secondary text-[13px] font-bold"
        >
          {initials(trip.courierName)}
        </span>
        <span className="flex min-w-0 flex-1 flex-col gap-0.5">
          <span className="truncate font-semibold">{trip.courierName}</span>
          <span className="text-[13px] text-muted-foreground">
            {tt.progress(clock(trip.dispatchedAt), done, trip.stops.length)}
          </span>
        </span>
        <Badge tone="warn">{tt.out}</Badge>
      </div>
      <ol className="flex flex-col gap-2">
        {trip.stops.map((stop, index) => (
          <TripStop key={stop.id} position={index + 1} stop={stop} order={orders.get(stop.id)} />
        ))}
      </ol>
    </article>
  );
}

function TripStop({
  position,
  stop,
  order,
}: {
  position: number;
  stop: DeliveryBoardTrip["stops"][number];
  order: DeliveryBoardOrder | undefined;
}) {
  const queryClient = useQueryClient();
  const deliver = useMutation({
    mutationFn: () => deliverDeliveryOrder(stop.id),
    onSettled: () => queryClient.invalidateQueries({ queryKey: DELIVERY_BOARD_KEY }),
  });
  const label = tt.stop(position, stop.number, stop.customerName);
  if (stop.status !== "OUT_FOR_DELIVERY" || !order) {
    return (
      <li className="flex justify-between gap-3 text-[13px]">
        <span>{label}</span>
        <span className="text-muted-foreground">{stop.finishedAt ? tt.deliveredAt(clock(stop.finishedAt)) : ""}</span>
      </li>
    );
  }
  return (
    <li className="flex flex-col gap-1.5 text-[13px]">
      <div className="flex items-center justify-between gap-3">
        <span className="flex min-w-0 flex-col">
          <span>{label}</span>
          {order.destination && <span className="text-muted-foreground">{order.destination.address}</span>}
          <span className="text-muted-foreground">{paymentText(order)}</span>
        </span>
        <span className="flex shrink-0 items-center gap-2">
          <span className="font-mono tabular-nums">{formatCents(order.totalCents)}</span>
          <Button
            variant="outline"
            className="h-11"
            aria-label={tt.deliverStop(stop.number, stop.customerName)}
            disabled={deliver.isPending}
            onClick={() => deliver.mutate()}
          >
            {deliver.isPending ? t.delivering : tt.deliver}
          </Button>
        </span>
      </div>
      {deliver.error && (
        <p role="alert" className="text-sm text-destructive">
          {deliver.error.message}
        </p>
      )}
    </li>
  );
}
