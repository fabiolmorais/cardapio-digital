import { api, type Schemas } from "@/lib/api/client";
import { messages } from "@/messages/pt-BR";

export type CourierDeliveries = Schemas["CourierDeliveries"];
export type CourierTripStop = Schemas["CourierTripStop"];
export type CourierReadyOrder = Schemas["CourierReadyOrder"];

export const COURIER_DELIVERIES_KEY = ["courier-deliveries"] as const;

/** A mensagem do back (já foi entregue, ele já está na rua) ou a genérica. */
function failure(error: unknown): Error {
  const detail = (error as { detail?: unknown } | undefined)?.detail;
  return new Error(typeof detail === "string" ? detail : messages.courier.error);
}

export async function fetchCourierDeliveries(): Promise<CourierDeliveries> {
  const { data, error } = await api.GET("/api/v1/courier/deliveries");
  if (data) return data;
  throw failure(error);
}

/** O entregador sai com os pedidos escolhidos, na ordem (só com a opção do restaurante ligada). */
export async function assembleCourierTrip(stops: string[]): Promise<void> {
  const { error, response } = await api.POST("/api/v1/courier/trips", { body: { stops } });
  if (!response.ok) throw failure(error);
}

export async function deliverCourierStop(id: string): Promise<void> {
  const { error, response } = await api.POST("/api/v1/courier/stops/{id}/deliver", { params: { path: { id } } });
  if (!response.ok) throw failure(error);
}
