"use client";

import { baseUrl } from "@/lib/api/base";
import type { components } from "@/lib/api/schema";
import { deliveryPage } from "@/messages/delivery.pt-BR";
import type { CartLine } from "@/features/table/cart";

export type DeliveryCustomer = components["schemas"]["DeliveryCustomer"];
export type DeliveryOrder = components["schemas"]["DeliveryOrder"];
export type PaymentMethod = components["schemas"]["PlaceDeliveryOrderRequest"]["payment"];
type PlaceOrderBody = components["schemas"]["PlaceDeliveryOrderRequest"];
type Placed = components["schemas"]["PlacedDeliveryOrder"];

/** A sacola do link é o carrinho da mesa, guardado com outra chave: um por restaurante. */
export const bagKey = (slug: string) => `dlv:${slug}`;

const ANONYMOUS: DeliveryCustomer = { identified: false, known: false };

/**
 * As chamadas do link do delivery, com fetch direto (como as da mesa): o cliente da API do painel
 * traria junto o login da equipe. O cookie do celular identificado é HttpOnly e vai sozinho.
 */
function call(slug: string, path: string, init: RequestInit = {}) {
  return fetch(`${baseUrl}/api/v1/public/delivery/${encodeURIComponent(slug)}${path}`, {
    ...init,
    credentials: "include",
    headers: init.body ? { "Content-Type": "application/json" } : undefined,
  });
}

async function failure(response: Response, fallback: string): Promise<Error> {
  const body = await response.json().catch(() => null);
  return new Error(typeof body?.detail === "string" ? body.detail : fallback);
}

/** Quem está identificado neste celular. Sem rede, ninguém: o envio confere de novo. */
export async function currentCustomer(slug: string): Promise<DeliveryCustomer> {
  const response = await call(slug, "/customer").catch(() => null);
  if (!response?.ok) return ANONYMOUS;
  return response.json();
}

/** "Não é você?": esquece o celular identificado. */
export async function forgetCustomer(slug: string): Promise<void> {
  await call(slug, "/customer", { method: "DELETE" }).catch(() => null);
}

export async function requestCode(slug: string, phone: string, name: string): Promise<void> {
  const response = await call(slug, "/phone-codes", { method: "POST", body: JSON.stringify({ phone, name }) });
  if (!response.ok) throw await failure(response, deliveryPage.phone.failed);
}

export async function confirmCode(slug: string, phone: string, code: string): Promise<DeliveryCustomer> {
  const response = await call(slug, "/phone-codes/confirm", {
    method: "POST",
    body: JSON.stringify({ phone, code }),
  });
  if (!response.ok) throw await failure(response, deliveryPage.phone.failed);
  return response.json();
}

/** Envia a sacola: só o produto, a quantidade, a observação e as escolhas; o back copia nome e preço. */
export async function placeDeliveryOrder(
  slug: string,
  lines: Pick<CartLine, "productId" | "quantity" | "note" | "variantId" | "options">[],
  payment: PaymentMethod,
  changeForCents: number | null,
): Promise<Placed> {
  const body: PlaceOrderBody = {
    items: lines.map((l) => ({
      productId: l.productId,
      quantity: l.quantity,
      note: l.note || undefined,
      variantId: l.variantId,
      options: l.options,
    })),
    payment,
    changeForCents: changeForCents ?? undefined,
  };
  const response = await call(slug, "/orders", { method: "POST", body: JSON.stringify(body) });
  if (!response.ok) throw await failure(response, deliveryPage.bag.failed);
  return response.json();
}

/** A página do pedido, de novo (ela se atualiza sozinha enquanto o pedido anda). */
export async function fetchDeliveryOrder(token: string): Promise<DeliveryOrder | null> {
  const response = await fetch(`${baseUrl}/api/v1/public/delivery-orders/${encodeURIComponent(token)}`).catch(
    () => null,
  );
  return response?.ok ? response.json() : null;
}
