import { api, type Schemas } from "@/lib/api/client";
import { messages } from "@/messages/pt-BR";

export type DeliverySettings = Schemas["DeliverySettings"];
export type DeliverySettingsRequest = Schemas["DeliverySettingsRequest"];
export type DeliveryHours = Schemas["DeliveryHours"];
export type Weekday = DeliveryHours["day"];

export const DELIVERY_SETTINGS_KEY = ["delivery-settings"] as const;

/** Problem Details do back (o endereço faltando, os horários que se cruzam) vira a mensagem pronta. */
function failure(response: Response | undefined, error: unknown): Error {
  const detail = (error as { detail?: unknown } | undefined)?.detail;
  if (response && [400, 403].includes(response.status) && typeof detail === "string") return new Error(detail);
  return new Error(messages.deliverySettings.error);
}

export async function fetchDeliverySettings(): Promise<DeliverySettings> {
  const { data, error, response } = await api.GET("/api/v1/delivery-settings");
  if (data) return data;
  throw failure(response, error);
}

export async function updateDeliverySettings(body: DeliverySettingsRequest): Promise<DeliverySettings> {
  const { data, error, response } = await api.PUT("/api/v1/delivery-settings", { body });
  if (data) return data;
  throw failure(response, error);
}

export type WhatsApp = Schemas["WhatsApp"];
export const WHATSAPP_KEY = ["whatsapp"] as const;

export async function fetchWhatsApp(): Promise<WhatsApp> {
  const { data } = await api.GET("/api/v1/whatsapp");
  if (data) return data;
  throw new Error(messages.deliverySettings.whatsapp.loadError);
}

export async function updateWhatsAppAutoReply(autoReply: boolean, replyText: string | null): Promise<WhatsApp> {
  const { data, error, response } = await api.PUT("/api/v1/whatsapp/auto-reply", {
    body: { autoReply, replyText: replyText ?? undefined },
  });
  if (data) return data;
  const detail = (error as { detail?: unknown } | undefined)?.detail;
  throw new Error(
    response.status === 400 && typeof detail === "string" ? detail : messages.deliverySettings.whatsapp.error,
  );
}

export type DeliveryBoard = Schemas["DeliveryBoard"];
export type DeliveryBoardOrder = Schemas["DeliveryBoardOrder"];
export type DeliveryBoardItem = Schemas["DeliveryBoardItem"];
export type DeliveryBoardTrip = Schemas["DeliveryBoardTrip"];
export type DeliveryBoardCourier = Schemas["DeliveryBoardCourier"];

export const DELIVERY_BOARD_KEY = ["delivery-board"] as const;

/** A mensagem do back (já foi respondido, ainda não está pronto) ou a genérica do painel. */
function boardFailure(error: unknown): Error {
  const detail = (error as { detail?: unknown } | undefined)?.detail;
  return new Error(typeof detail === "string" ? detail : messages.panel.delivery.error);
}

export async function fetchDeliveryBoard(): Promise<DeliveryBoard> {
  const { data, error } = await api.GET("/api/v1/delivery-orders");
  if (data) return data;
  throw boardFailure(error);
}

export async function acceptDeliveryOrder(id: string, prepMinutes: number): Promise<void> {
  const { error, response } = await api.POST("/api/v1/delivery-orders/{id}/accept", {
    params: { path: { id } },
    body: { prepMinutes },
  });
  if (!response.ok) throw boardFailure(error);
}

export async function refuseDeliveryOrder(id: string, reason: string): Promise<void> {
  const { error, response } = await api.POST("/api/v1/delivery-orders/{id}/refuse", {
    params: { path: { id } },
    body: { reason },
  });
  if (!response.ok) throw boardFailure(error);
}

export async function pickUpDeliveryOrder(id: string): Promise<void> {
  const { error, response } = await api.POST("/api/v1/delivery-orders/{id}/pickup", { params: { path: { id } } });
  if (!response.ok) throw boardFailure(error);
}

/** O motoboy saiu com o pedido de entrega (até o app do entregador, quem marca é a equipe). */
export async function dispatchDeliveryOrder(id: string): Promise<void> {
  const { error, response } = await api.POST("/api/v1/delivery-orders/{id}/dispatch", { params: { path: { id } } });
  if (!response.ok) throw boardFailure(error);
}

/** O pedido chegou ao cliente: a comanda fecha com a taxa de entrega. */
export async function deliverDeliveryOrder(id: string): Promise<void> {
  const { error, response } = await api.POST("/api/v1/delivery-orders/{id}/deliver", { params: { path: { id } } });
  if (!response.ok) throw boardFailure(error);
}

/** "Sair para entrega" com a viagem: os pedidos marcados saem com o entregador, na ordem das paradas. */
export async function dispatchDeliveryTrip(courierId: string, stops: string[]): Promise<void> {
  const { error, response } = await api.POST("/api/v1/delivery-trips", { body: { courierId, stops } });
  if (!response.ok) throw boardFailure(error);
}

export async function pauseDelivery(paused: boolean): Promise<void> {
  const { error, response } = await api.PUT("/api/v1/delivery-settings/paused", { body: { paused } });
  if (!response.ok) throw boardFailure(error);
}

export type DeliveryArea = Schemas["DeliveryArea"];
export type DeliveryFeeBand = Schemas["DeliveryFeeBand"];
export const DELIVERY_AREA_KEY = ["delivery-area"] as const;

function areaFailure(response: Response | undefined, error: unknown): Error {
  const detail = (error as { detail?: unknown } | undefined)?.detail;
  if (response && [400, 422].includes(response.status) && typeof detail === "string") return new Error(detail);
  return new Error(messages.deliverySettings.area.error);
}

export async function fetchDeliveryArea(): Promise<DeliveryArea> {
  const { data } = await api.GET("/api/v1/delivery-settings/area");
  if (data) return data;
  throw new Error(messages.deliverySettings.area.loadError);
}

export async function updateDeliveryArea(body: DeliveryArea): Promise<DeliveryArea> {
  const { data, error, response } = await api.PUT("/api/v1/delivery-settings/area", { body });
  if (data) return data;
  throw areaFailure(response, error);
}

/** O ponto aproximado do endereço do restaurante (uma consulta ao Google; nada é salvo). */
export async function locateRestaurant(address: string): Promise<Schemas["GeoPoint"]> {
  const { data, error, response } = await api.POST("/api/v1/delivery-settings/area/locate", { body: { address } });
  if (data) return data;
  throw areaFailure(response, error);
}
