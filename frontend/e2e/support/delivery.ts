import { expect, request as playwrightRequest, type APIRequestContext } from "@playwright/test";
import { API_URL, apiLogin, PASSWORD } from "./account";

/** A hora de São Paulo (o fuso do restaurante), em "HH:mm", e o dia da semana em inglês, como a API. */
function saoPaulo(date: Date) {
  const parts = new Intl.DateTimeFormat("en-US", {
    timeZone: "America/Sao_Paulo",
    weekday: "long",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(date);
  const part = (type: string) => parts.find((p) => p.type === type)!.value;
  return { day: part("weekday").toUpperCase(), time: `${part("hour")}:${part("minute")}` };
}

/** Um restaurante com o delivery aberto agora (de 1 h atrás a 2 h na frente) e dois pratos. */
export async function restaurantWithDelivery(request: APIRequestContext) {
  const id = `${Date.now()}-${Math.round(Math.random() * 1e6)}`;
  const email = `dono-${id}@teste.com`;
  const signup = await request.post(`${API_URL}/api/v1/signup`, {
    data: {
      establishmentName: `Sakura ${id}`,
      ownerName: "Marina Tanaka",
      document: "11222333000181",
      whatsapp: "81999999999",
      email,
      password: PASSWORD,
      acceptedTerms: true,
    },
  });
  expect(signup.status()).toBe(201);
  const slug = (await signup.json()).slug as string;
  const auth = { Authorization: `Bearer ${await apiLogin(request, email)}` };

  const products: Record<string, string> = {};
  const category = await request.post(`${API_URL}/api/v1/menu-categories`, {
    headers: auth,
    data: { name: "Quentes" },
  });
  const categoryId = (await category.json()).id as string;
  for (const [name, priceCents, availableForDelivery] of [
    ["Guioza", 2490, true],
    // O ceviche não viaja bem: fica "Só no salão".
    ["Ceviche", 4290, false],
  ] as const) {
    const product = await request.post(`${API_URL}/api/v1/products`, {
      headers: auth,
      data: { categoryId, name, priceCents, featured: false, available: true, availableForDelivery },
    });
    expect(product.status()).toBe(201);
    products[name] = (await product.json()).id as string;
  }

  const now = Date.now();
  const opens = saoPaulo(new Date(now - 60 * 60_000));
  const closes = saoPaulo(new Date(now + 2 * 60 * 60_000));
  const settings = await request.put(`${API_URL}/api/v1/delivery-settings`, {
    headers: auth,
    data: {
      enabled: true,
      pickupAddress: "Rua das Flores, 120",
      prepMinutes: 25,
      payOnPickup: ["PIX", "CASH"],
      autoAccept: false,
      payOnPickupKnownOnly: false,
      hours: [{ day: opens.day, opens: opens.time, closes: closes.time }],
    },
  });
  expect(settings.status()).toBe(200);
  return { slug, email, auth, products };
}

/** O código que o restaurante "mandou": a caixa de saída local do back (só com banco local). */
export async function lastCode(request: APIRequestContext, phone: string) {
  const outbox = await request.get(`${API_URL}/api/v1/dev/outbox`, { params: { phone } });
  expect(outbox.status()).toBe(200);
  const messages = (await outbox.json()) as { text: string }[];
  return /para pedir é (\d{6})/.exec(messages[0].text)![1];
}

/**
 * Um cliente pede pela API do link: pede o código, confirma e manda a sacola, pagando em dinheiro
 * com troco para R$ 100. Cada cliente num contexto próprio (o cookie do celular confirmado é dele).
 * O cookie é Secure e o teste fala HTTP: vai à mão. Devolve o token da página do pedido.
 */
export async function placePickupOrder(slug: string, productId: string, name: string, quantity = 1) {
  const customer = await playwrightRequest.newContext();
  try {
    const base = `${API_URL}/api/v1/public/delivery/${slug}`;
    const phone = `119${String(Math.floor(Math.random() * 1e8)).padStart(8, "0")}`;
    expect((await customer.post(`${base}/phone-codes`, { data: { phone, name } })).status()).toBe(202);
    const confirmed = await customer.post(`${base}/phone-codes/confirm`, {
      data: { phone, code: await lastCode(customer, phone) },
    });
    expect(confirmed.ok()).toBe(true);
    const cookie = confirmed
      .headersArray()
      .filter((h) => h.name.toLowerCase() === "set-cookie")
      .map((h) => h.value.split(";")[0])
      .join("; ");
    const placed = await customer.post(`${base}/orders`, {
      headers: { Cookie: cookie },
      data: { items: [{ productId, quantity }], payment: "CASH", changeForCents: 10000 },
    });
    expect(placed.status()).toBe(201);
    return (await placed.json()).token as string;
  } finally {
    await customer.dispose();
  }
}
