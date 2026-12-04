import { api, type Schemas } from "@/lib/api/client";
import { messages } from "@/messages/pt-BR";

export type Device = Schemas["Device"];
export type DeviceType = Device["type"];
export type DevicePage = Schemas["PageResponseDevice"];
export type PairingStarted = Schemas["PairingStarted"];
export type ClaimPairingResponse = Schemas["ClaimPairingResponse"];
export type LinkDeviceRequest = Schemas["LinkDeviceRequest"];
export type DeviceInvite = Schemas["DeviceInvite"];
export type InviteDeviceRequest = Schemas["InviteDeviceRequest"];

const t = messages.devices.errors;

/** Pedido de vínculo que não existe mais (vencido, desvinculado ou já usado). */
export class PairingGoneError extends Error {}

function failure(response: Response | undefined, error: unknown): Error {
  const problem = error as { detail?: string; fields?: string[] } | undefined;
  if (response?.status === 400 && problem?.fields) return new Error(t.fields);
  if (response && [400, 403, 404, 422, 429].includes(response.status) && problem?.detail) {
    return new Error(problem.detail);
  }
  return new Error(t.generic);
}

// Lado do aparelho novo (sem login).

export async function startPairing(): Promise<PairingStarted> {
  const { data, error, response } = await api.POST("/api/v1/device-pairings");
  if (data) return data;
  throw failure(response, error);
}

/** O token chega no cookie HttpOnly device_token; o JavaScript nunca o vê. */
export async function claimPairing(id: string, secret: string): Promise<ClaimPairingResponse> {
  const { data, error, response } = await api.POST("/api/v1/device-pairings/{id}/claim", {
    params: { path: { id } },
    body: { secret },
  });
  if (data) return data;
  if (response.status === 404) throw new PairingGoneError();
  throw failure(response, error);
}

// Lado do painel (dono e gerente).

export async function fetchDevices(): Promise<DevicePage> {
  const { data, error, response } = await api.GET("/api/v1/devices", { params: { query: { page: 0, size: 100 } } });
  if (data) return data;
  throw failure(response, error);
}

export async function linkDevice(body: LinkDeviceRequest): Promise<Device> {
  const { data, error, response } = await api.POST("/api/v1/devices", { body });
  if (data) return data;
  throw failure(response, error);
}

/** O QR Code que vincula o aparelho novo sem digitar nada: ele só escaneia. */
export async function inviteDevice(body: InviteDeviceRequest): Promise<DeviceInvite> {
  const { data, error, response } = await api.POST("/api/v1/devices/invites", { body });
  if (data) return data;
  throw failure(response, error);
}

export async function unlinkDevice(id: string): Promise<void> {
  const { error, response } = await api.DELETE("/api/v1/devices/{id}", { params: { path: { id } } });
  if (!response.ok) throw failure(response, error);
}

/** O convite que veio no QR Code: "#convite=<id>.<segredo>" no endereço de /aparelho. */
export function inviteFromHash(hash: string): { id: string; secret: string } | null {
  const match = /^#convite=([0-9a-f-]{36})\.([\w-]+)$/i.exec(hash);
  return match ? { id: match[1], secret: match[2] } : null;
}

// Aparelho vinculado (cookie device_token): a tela do PIN.

export type CurrentDevice = Schemas["CurrentDevice"];
export type PinMember = Schemas["PinMember"];
export type LoginResponse = Schemas["LoginResponse"];

/** O aparelho não está vinculado (sem cookie, cookie desconhecido ou desvinculado). */
export class DeviceNotLinkedError extends Error {}

/** Erro do login por PIN, com o status para a tela decidir o que fazer. */
export class PinLoginError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
  }
}

/**
 * O aparelho e a equipe. No app do entregador, courier diz qual vínculo usar (o celular dele
 * guarda um cookie por restaurante); sem ele, vale o cookie device_token.
 */
export async function fetchCurrentDevice(courier?: string): Promise<CurrentDevice> {
  const { data, error, response } = await api.GET("/api/v1/auth/device", { params: { query: { courier } } });
  if (data) return data;
  if (response.status === 401) throw new DeviceNotLinkedError();
  throw failure(response, error);
}

export async function fetchPinMembers(courier?: string): Promise<PinMember[]> {
  const { data, error, response } = await api.GET("/api/v1/auth/device/team-members", {
    params: { query: { courier, page: 0, size: 100 } },
  });
  if (data) return data.content;
  if (response.status === 401) throw new DeviceNotLinkedError();
  throw failure(response, error);
}

export async function pinLogin(memberId: string, pin: string, courierDeviceId?: string): Promise<LoginResponse> {
  const { data, error, response } = await api.POST("/api/v1/auth/pin", { body: { memberId, pin, courierDeviceId } });
  if (data) return data;
  const problem = error as { detail?: string } | undefined;
  throw new PinLoginError(problem?.detail ?? messages.pin.errors.generic, response.status);
}

/** Os restaurantes em que este celular é do entregador (lista vazia se nenhum). */
export async function fetchCourierDevices(): Promise<CurrentDevice[]> {
  const { data, error, response } = await api.GET("/api/v1/auth/courier-devices");
  if (data) return data;
  throw failure(response, error);
}
