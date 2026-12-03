import { notFound } from "next/navigation";
import { cache } from "react";
import { api, type Schemas } from "@/lib/api/client";

export type Storefront = Schemas["Storefront"];
export type DeliveryOrder = Schemas["DeliveryOrder"];

/**
 * O link do delivery e a página do pedido, buscados NO SERVIDOR do Next, como a página da mesa.
 * 404 vira a página "link não aceita pedidos" (notFound); outra falha vira null, e a página avisa.
 */
export const getStorefront = cache(async (slug: string): Promise<Storefront | null> => {
  const { data, response } = await api
    .GET("/api/v1/public/delivery/{slug}", { params: { path: { slug } } })
    .catch(() => ({ data: undefined, response: undefined }));
  if (response?.status === 404) notFound();
  return data ?? null;
});

export const getDeliveryOrder = cache(async (token: string): Promise<DeliveryOrder | null> => {
  const { data, response } = await api
    .GET("/api/v1/public/delivery-orders/{token}", { params: { path: { token } } })
    .catch(() => ({ data: undefined, response: undefined }));
  if (response?.status === 404) notFound();
  return data ?? null;
});
