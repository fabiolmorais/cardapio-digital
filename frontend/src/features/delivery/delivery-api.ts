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
