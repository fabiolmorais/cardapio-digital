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
export type WhatsAppConfirmation = components["schemas"]["WhatsAppConfirmation"];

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

/** O link da resposta automática do WhatsApp (?c=...): identifica o celular, uma vez só. */
export async function claimCustomerLink(slug: string, token: string): Promise<DeliveryCustomer | null> {
  const response = await call(slug, "/customer-links", { method: "POST", body: JSON.stringify({ token }) }).catch(
    () => null,
  );
  return response?.ok ? response.json() : null;
}

/** "Confirmar pelo WhatsApp": a mensagem pronta, o link do WhatsApp e o token para esperar por ela. */
export async function startWhatsAppConfirmation(
  slug: string,
  phone: string,
  name: string,
): Promise<WhatsAppConfirmation> {
  const response = await call(slug, "/whatsapp-confirmations", {
    method: "POST",
    body: JSON.stringify({ phone, name }),
  });
  if (!response.ok) throw await failure(response, deliveryPage.phone.failed);
  return response.json();
}

/**
 * A mensagem já chegou? true: o celular ficou identificado (o cookie vem junto). Uma falha de rede
 * conta como "ainda não"; a confirmação vencida é um erro.
 */
export async function pollWhatsAppConfirmation(slug: string, pollToken: string): Promise<boolean> {
  const response = await call(slug, "/whatsapp-confirmations/poll", {
    method: "POST",
    body: JSON.stringify({ pollToken }),
  }).catch(() => null);
  if (!response) return false;
  if (!response.ok) throw await failure(response, deliveryPage.phone.expired);
  return (await response.json()).confirmed === true;
}

/** Envia a sacola: só o produto, a quantidade, a observação e as escolhas; o back copia nome e preço. */
export type DeliveryKind = PlaceOrderBody["kind"];

/** Envia a sacola: para entregar no endereço salvo (addressId) ou para retirar no balcão. */
export async function placeDeliveryOrder(
  slug: string,
  kind: DeliveryKind,
  addressId: string | null,
  lines: Pick<CartLine, "productId" | "quantity" | "note" | "variantId" | "options">[],
  payment: PaymentMethod,
  changeForCents: number | null,
): Promise<Placed> {
  const body: PlaceOrderBody = {
    kind,
    addressId: addressId ?? undefined,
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

export type DeliveryAddress = components["schemas"]["DeliveryAddress"];
export type AddressLines = components["schemas"]["DeliveryAddressLines"];
export type PostalCodeAddress = components["schemas"]["PostalCodeAddress"];
export type GeoPoint = components["schemas"]["GeoPoint"];

const failedAddress = deliveryPage.address.failed;

/** A rua, o bairro e a cidade do CEP; null quando o CEP não existe (ou o serviço não respondeu). */
export async function lookUpPostalCode(slug: string, postalCode: string): Promise<PostalCodeAddress | null> {
  const response = await call(slug, `/postal-codes/${encodeURIComponent(postalCode)}`).catch(() => null);
  return response?.ok ? response.json() : null;
}

/** Os endereços salvos, com a taxa de cada um. Sem o celular identificado, nenhum. */
export async function listAddresses(slug: string): Promise<DeliveryAddress[]> {
  const response = await call(slug, "/addresses");
  if (response.status === 422) return [];
  if (!response.ok) throw await failure(response, failedAddress);
  return response.json();
}

/** O ponto aproximado do endereço, para o pino começar perto. */
export async function locateAddress(slug: string, lines: AddressLines): Promise<GeoPoint> {
  const response = await call(slug, "/addresses/locate", { method: "POST", body: JSON.stringify(lines) });
  if (!response.ok) throw await failure(response, failedAddress);
  return response.json();
}

export async function addAddress(slug: string, address: AddressLines, pin: GeoPoint): Promise<DeliveryAddress> {
  const response = await call(slug, "/addresses", { method: "POST", body: JSON.stringify({ address, pin }) });
  if (!response.ok) throw await failure(response, failedAddress);
  return response.json();
}

export async function repinAddress(slug: string, id: string, pin: GeoPoint): Promise<DeliveryAddress> {
  const response = await call(slug, `/addresses/${encodeURIComponent(id)}/pin`, {
    method: "PUT",
    body: JSON.stringify(pin),
  });
  if (!response.ok) throw await failure(response, failedAddress);
  return response.json();
}

export async function removeAddress(slug: string, id: string): Promise<void> {
  const response = await call(slug, `/addresses/${encodeURIComponent(id)}`, { method: "DELETE" });
  if (!response.ok) throw await failure(response, failedAddress);
}
