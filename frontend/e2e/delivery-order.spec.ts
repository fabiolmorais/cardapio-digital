import { expect, test, type APIRequestContext } from "@playwright/test";
import { API_URL, apiLogin, PASSWORD } from "./support/account";

test.describe.configure({ timeout: 90_000 });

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
async function restaurantWithDelivery(request: APIRequestContext) {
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
  return slug;
}

/** O código que o restaurante "mandou": a caixa de saída local do back (só com banco local). */
async function lastCode(request: APIRequestContext, phone: string) {
  const outbox = await request.get(`${API_URL}/api/v1/dev/outbox`, { params: { phone } });
  expect(outbox.status()).toBe(200);
  const messages = (await outbox.json()) as { text: string }[];
  return /para pedir é (\d{6})/.exec(messages[0].text)![1];
}

test("o cliente pede pelo link, confirma o celular pelo código e acompanha o pedido", async ({ page, request }) => {
  const slug = await restaurantWithDelivery(request);
  const phone = `119${String(Math.floor(Math.random() * 1e8)).padStart(8, "0")}`;

  await page.goto(`/d/${slug}`);
  await expect(page.getByRole("heading", { name: "Cardápio", level: 1 })).toBeVisible();
  await expect(page.getByText("Retire em Rua das Flores, 120")).toBeVisible();
  // O que não vai no delivery aparece, mas sem o "Adicionar".
  const ceviche = page.getByRole("article").filter({ hasText: "Ceviche" });
  await expect(ceviche.getByText("Só no salão")).toBeVisible();
  await expect(ceviche.getByRole("button", { name: /Adicionar/ })).toHaveCount(0);

  await page.getByRole("button", { name: /Adicionar Guioza/ }).click();
  await page
    .getByRole("dialog")
    .getByRole("button", { name: /Adicionar/ })
    .click();
  await page.getByRole("link", { name: /Ver sacola/ }).click();

  await expect(page.getByRole("heading", { name: "Sua sacola" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Guioza", level: 2 })).toBeVisible();
  await page.getByRole("link", { name: "Continuar" }).click();

  await expect(page.getByRole("heading", { name: "Quem vai pedir?" })).toBeVisible();
  await page.getByLabel("Seu nome").fill("João");
  await page.getByLabel("Celular com DDD").fill(phone);
  await page.getByRole("button", { name: "Receber o código" }).click();
  await expect(page.getByRole("heading", { name: "Digite o código" })).toBeVisible();

  // Errado primeiro: o back explica.
  await page.getByLabel("Código").fill("000000");
  await page.getByRole("button", { name: "Confirmar" }).click();
  await expect(page.getByRole("alert").filter({ hasText: "Código errado" })).toBeVisible();

  await page.getByLabel("Código").fill(await lastCode(request, phone));
  await page.getByRole("button", { name: "Confirmar" }).click();

  // De volta à sacola, já identificado: paga em dinheiro, com troco.
  await expect(page.getByRole("heading", { name: "Sua sacola" })).toBeVisible();
  await expect(page.getByText(/João · \(11\)/)).toBeVisible();
  await page.getByRole("radio", { name: "Dinheiro" }).check();
  await page.getByLabel("Troco para quanto?").fill("10");
  await expect(page.getByText("O troco precisa ser maior que o total.")).toBeVisible();
  await page.getByLabel("Troco para quanto?").fill("50");
  await page.getByRole("button", { name: "Enviar pedido" }).click();

  await expect(page).toHaveURL(/\/p\/[^/]+$/);
  await expect(page.getByRole("heading", { name: /Pedido nº \d+/ })).toBeVisible();
  await expect(page.getByText("Esperando o restaurante aceitar")).toBeVisible();
  await expect(page.getByText("1× Guioza")).toBeVisible();
  await expect(page.getByText("Pagamento na retirada: Dinheiro · Troco para R$ 50,00")).toBeVisible();

  // O celular fica identificado: o cardápio cumprimenta, e "Não é você?" esquece.
  await page.goto(`/d/${slug}`);
  await expect(page.getByText("Olá, João")).toBeVisible();
  await page.getByRole("button", { name: "Não é você?" }).click();
  await expect(page.getByText("Olá, João")).toHaveCount(0);
  await page.reload();
  await expect(page.getByRole("heading", { name: "Cardápio", level: 1 })).toBeVisible();
  await expect(page.getByText("Olá, João")).toHaveCount(0);
});

test("o link de um restaurante sem delivery e um pedido inventado não abrem", async ({ page }) => {
  await page.goto("/d/restaurante-que-nao-existe");
  await expect(page.getByRole("heading", { name: "Este link não está aceitando pedidos" })).toBeVisible();
  await page.goto("/p/token-inventado");
  await expect(page.getByRole("heading", { name: "Pedido não encontrado" })).toBeVisible();
});
