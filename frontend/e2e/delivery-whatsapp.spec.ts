import { expect, test, type APIRequestContext } from "@playwright/test";
import { API_URL, loginThroughForm } from "./support/account";
import { restaurantWithDelivery } from "./support/delivery";

test.describe.configure({ timeout: 90_000 });

/**
 * O WhatsApp do restaurante (D1.4) sem a Meta: o número é conectado à mão (só com banco local) e a
 * mensagem do cliente entra pelo endpoint de teste; o que o restaurante "manda" fica na caixa de saída.
 */
async function connectWhatsApp(request: APIRequestContext, auth: Record<string, string>) {
  const phoneNumberId = String(Math.floor(1e9 + Math.random() * 8e9));
  const connected = await request.put(`${API_URL}/api/v1/dev/whatsapp/connection`, {
    headers: auth,
    data: { phoneNumberId, displayPhone: "(11) 3456-7890" },
  });
  expect(connected.status()).toBe(200);
  return phoneNumberId;
}

async function customerWrites(request: APIRequestContext, phoneNumberId: string, phone: string, text: string) {
  const sent = await request.post(`${API_URL}/api/v1/dev/whatsapp/messages`, {
    data: { phoneNumberId, from: `55${phone}`, name: "João Silva", text },
  });
  expect(sent.status()).toBe(204);
}

async function outbox(request: APIRequestContext, phone: string) {
  const sent = await request.get(`${API_URL}/api/v1/dev/outbox`, { params: { phone } });
  expect(sent.status()).toBe(200);
  return ((await sent.json()) as { text: string }[]).map((m) => m.text);
}

const newPhone = () => `119${String(Math.floor(Math.random() * 1e8)).padStart(8, "0")}`;

test("o cliente escreve ao restaurante e o link da resposta já o identifica", async ({ page, request }) => {
  const { slug, auth } = await restaurantWithDelivery(request);
  const phoneNumberId = await connectWhatsApp(request, auth);
  const phone = newPhone();

  await customerWrites(request, phoneNumberId, phone, "Quero ver o cardápio");
  const [reply] = await outbox(request, phone);
  expect(reply).toContain("para pedir:");
  const link = new URL(/https?:\/\/\S+/.exec(reply)![0]);
  expect(link.pathname).toBe(`/d/${slug}`);

  await page.goto(`${link.pathname}${link.search}`);
  await expect(page.getByText("Olá, João Silva")).toBeVisible();
  // O link vale uma vez: sai do endereço.
  await expect(page).toHaveURL(new RegExp(`/d/${slug}$`));
});

test("o cliente confirma o celular mandando a mensagem e recebe os avisos do pedido", async ({ page, request }) => {
  const { slug, auth } = await restaurantWithDelivery(request);
  const phoneNumberId = await connectWhatsApp(request, auth);
  const phone = newPhone();

  await page.goto(`/d/${slug}`);
  await page.getByRole("button", { name: /Adicionar Guioza/ }).click();
  await page
    .getByRole("dialog")
    .getByRole("button", { name: /Adicionar/ })
    .click();
  await page.getByRole("link", { name: /Ver sacola/ }).click();
  await page.getByRole("link", { name: "Continuar" }).click();

  await expect(page.getByRole("heading", { name: "Quem vai pedir?" })).toBeVisible();
  await expect(page.getByRole("button", { name: /Receber um código/ })).toBeVisible();
  await page.getByLabel("Seu nome").fill("João");
  await page.getByLabel("Celular com DDD").fill(phone);
  await page.getByRole("button", { name: "Confirmar pelo WhatsApp" }).click();

  await expect(page.getByRole("heading", { name: "Envie a mensagem no WhatsApp" })).toBeVisible();
  const open = page.getByRole("link", { name: "Abrir o WhatsApp" });
  const href = (await open.getAttribute("href"))!;
  expect(href).toMatch(/^https:\/\/wa\.me\/551134567890\?text=/);
  const message = new URL(href).searchParams.get("text")!;
  expect(message).toMatch(/^Confirmar meu pedido no Sakura .+ · código \d{4}$/);

  // A mensagem chega ao restaurante: a tela continua sozinha.
  await customerWrites(request, phoneNumberId, phone, message);
  await expect(page.getByRole("heading", { name: "Sua sacola" })).toBeVisible({ timeout: 10_000 });
  await expect(page.getByText(/João · \(11\)/)).toBeVisible();
  await page.getByRole("radio", { name: "Pix" }).check();
  await page.getByRole("button", { name: "Enviar pedido" }).click();
  await expect(page).toHaveURL(/\/p\/[^/]+$/);

  // Aceito pela equipe: o aviso sai pelo WhatsApp, com o link do pedido.
  const board = await request.get(`${API_URL}/api/v1/delivery-orders`, { headers: auth });
  const orderId = (await board.json()).orders[0].id as string;
  const accepted = await request.post(`${API_URL}/api/v1/delivery-orders/${orderId}/accept`, {
    headers: auth,
    data: { prepMinutes: 20 },
  });
  expect(accepted.status()).toBe(204);
  await expect
    .poll(async () => (await outbox(request, phone))[0])
    .toMatch(/recebemos o seu pedido nº \d+, para retirar\. Fica pronto por volta das \d\d:\d\d/);
});

test("o dono edita a resposta automática e copia os links para divulgar", async ({ page, request, context }) => {
  const { slug, email, auth } = await restaurantWithDelivery(request);
  await connectWhatsApp(request, auth);
  await context.grantPermissions(["clipboard-read", "clipboard-write"]);

  await loginThroughForm(page, email);
  // Com o delivery ligado, o menu tem dois "Delivery" (o painel e a gestão): vai direto à gestão.
  await page.goto("/admin/delivery");
  const section = page.getByRole("region", { name: "WhatsApp do restaurante" });
  await expect(section.getByText("Conectado: (11) 3456-7890")).toBeVisible();

  const text = section.getByLabel("Texto da resposta");
  await expect(text).toHaveValue(/^Oi! Este é o cardápio do Sakura/);
  await text.fill("Peça por aqui:\n\nQualquer dúvida, chama.");
  await section.getByRole("button", { name: "Salvar a resposta" }).click();
  await expect(section.getByText("Resposta salva.")).toBeVisible();
  await page.reload();
  await expect(section.getByLabel("Texto da resposta")).toHaveValue("Peça por aqui:\n\nQualquer dúvida, chama.");

  // Volta ao padrão.
  await section.getByRole("button", { name: "Voltar ao texto padrão" }).click();
  await section.getByRole("button", { name: "Salvar a resposta" }).click();
  await expect(section.getByLabel("Texto da resposta")).toHaveValue(/^Oi! Este é o cardápio do Sakura/);

  await expect(section.getByText("https://wa.me/551134567890?text=Quero%20ver%20o%20card%C3%A1pio")).toBeVisible();
  await expect(section.getByText(new RegExp(`/d/${slug}$`))).toBeVisible();
  await section.getByRole("button", { name: /Copiar o link: Cardápio de delivery/ }).click();
  await expect(section.getByText("Link copiado.")).toBeVisible();
  expect(await page.evaluate(() => navigator.clipboard.readText())).toMatch(new RegExp(`/d/${slug}$`));
});
