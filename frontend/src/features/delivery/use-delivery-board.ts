"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useRef, useState } from "react";
import { liveRefreshMs } from "@/lib/realtime/missed-events";
import { subscribeStaffEvents } from "@/lib/realtime/shared-staff-events";
import { DELIVERY_BOARD_KEY, fetchDeliveryBoard } from "./delivery-api";

/** O pedido muda ("delivery") ou a conexão volta ("ready"). */
const EVENTS = ["ready", "delivery"];

/**
 * O painel Delivery ao vivo: busca pela API e de novo a cada aviso do canal da equipe. Serve à tela
 * e ao número no menu (mesma chave, sem buscar duas vezes). `onNew` toca quando chega um pedido
 * para aceitar que a tela ainda não tinha visto; os que já estavam ao abrir, não.
 */
export function useDeliveryBoard(enabled: boolean, onNew?: () => void) {
  const queryClient = useQueryClient();
  const [connected, setConnected] = useState(false);
  const board = useQuery({
    queryKey: DELIVERY_BOARD_KEY,
    queryFn: fetchDeliveryBoard,
    refetchInterval: liveRefreshMs(connected),
    retry: false,
    enabled,
  });

  // A cozinha andando com os itens ("order") só muda o painel com pedido do delivery em preparo:
  // o salão manda muitos, e o menu de toda tela da equipe usa esta consulta.
  const cooking = board.data?.orders.some((order) => order.status === "ACCEPTED") === true;
  const cookingRef = useRef(cooking);
  useEffect(() => {
    cookingRef.current = cooking;
  }, [cooking]);

  useEffect(() => {
    if (!enabled) return;
    return subscribeStaffEvents((event) => {
      if (EVENTS.includes(event.name) || (event.name === "order" && cookingRef.current)) {
        void queryClient.invalidateQueries({ queryKey: DELIVERY_BOARD_KEY });
      }
    }, setConnected);
  }, [queryClient, enabled]);

  const seen = useRef<Set<string> | null>(null);
  const notify = useRef(onNew);
  useEffect(() => {
    notify.current = onNew;
  }, [onNew]);
  useEffect(() => {
    if (!board.data) return;
    const first = seen.current === null;
    seen.current ??= new Set();
    let fresh = false;
    for (const order of board.data.orders) {
      if (order.status === "RECEIVED" && !seen.current.has(order.id)) {
        seen.current.add(order.id);
        fresh = true;
      }
    }
    if (fresh && !first) notify.current?.();
  }, [board.data]);

  return { board, connected };
}
