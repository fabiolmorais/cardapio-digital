import { devices, expect, test, type APIRequestContext, type Browser, type Page } from "@playwright/test";
import { addTeamMember, API_URL, linkDeviceByCode, loginThroughForm } from "./support/account";
import { kitchenFinishes, placeDeliveryOrder, restaurantWithDelivery, turnOnDelivery } from "./support/delivery";

test.describe.configure({ timeout: 120_000 });

const APP_URL = "http://localhost:3000";
const PIN = "471203";

/** Pedidos de entrega de clientes novos, aceitos e prontos; devolve o id de cada um pelo nome. */
async function readyOrders(
  request: APIRequestContext,
  slug: string,
  auth: Record<string, string>,
  guioza: string,
  names: string[],
) {
  const tokens: Record<string, string> = {};
  for (const name of names) tokens[name] = await placeDeliveryOrder(slug, guioza, name, 2);
  const board = await request.get(`${API_URL}/api/v1/delivery-orders`, { headers: auth });
  const ids: Record<string, string> = {};
  for (const order of (await board.json()).orders as { id: string; customerName: string }[]) {
    ids[order.customerName] = order.id;
    const accepted = await request.post(`${API_URL}/api/v1/delivery-orders/${order.id}/accept`, {
      headers: auth,
      data: { prepMinutes: 20 },
    });
    expect(accepted.status()).toBe(204);
  }
  await kitchenFinishes(request, auth);
  return { ids, tokens };
}

/** O celular do entregador: vinculado pelo dono como Entregador e com o PIN dele. */
async function courierPhone(browser: Browser, request: APIRequestContext, auth: Record<string, string>) {
  const context = await browser.newContext({ ...devices["Pixel 7"], locale: "pt-BR" });
  const phone = await context.newPage();
  await phone.goto(`${APP_URL}/entregador`);
  await expect(phone.getByTestId("pairing-code")).toBeVisible();
  const code = await phone.getByTestId("pairing-code").getAttribute("data-code");
  await linkDeviceByCode(request, auth.Authorization.replace("Bearer ", ""), code!, "Celular do Diego", "COURIER");
  await phone.getByRole("button", { name: /^Entrar em / }).click({ timeout: 10_000 });
  await phone.getByRole("button", { name: "Diego Lima, Entregador" }).click();
  for (const digit of PIN) await phone.getByRole("button", { name: digit, exact: true }).click();
  await expect(phone).toHaveURL(/\/entregador\/inicio$/);
  return phone;
}

async function deliver(phone: Page, name: string) {
  await phone.getByRole("button", { name: `Entregue a ${name}` }).click();
  const dialog = phone.getByRole("dialog");
  await expect(dialog.getByRole("heading", { name: `Entregou a ${name}?` })).toBeVisible();
  await expect(dialog).toContainText("não dá para desfazer");
  await dialog.getByRole("button", { name: "Sim, entreguei" }).click();
  await expect(dialog).toHaveCount(0);
}

/**
 * O app do entregador (RF47, D3.3; desenho "Entregador · Viagem em andamento"): a equipe monta a viagem
 * no painel, o entregador vê as paradas no celular, na ordem, e marca cada entrega.
 */
test("o entregador segue a viagem no celular e marca cada entrega", async ({ browser, request }) => {
  const { slug, auth, products } = await restaurantWithDelivery(request);
  await turnOnDelivery(request, auth);
  const diego = await addTeamMember(request, auth.Authorization.replace("Bearer ", ""), "Diego Lima", "COURIER", PIN);
  const { ids, tokens } = await readyOrders(request, slug, auth, products.Guioza, ["Ana", "Bruno"]);
  const phone = await courierPhone(browser, request, auth);
  await expect(phone.getByText("Nenhuma entrega com você agora")).toBeVisible();

  // A equipe monta no painel: o Bruno primeiro, depois a Ana.
  const trip = await request.post(`${API_URL}/api/v1/delivery-trips`, {
    headers: auth,
    data: { courierId: diego, stops: [ids.Bruno, ids.Ana] },
  });
  expect(trip.status()).toBe(201);
  await phone.reload();

  await expect(phone.getByRole("heading", { name: "Viagem · 0 de 2 entregues" })).toBeVisible();
  await expect(phone.getByText(/Saiu às \d\d:\d\d · siga a ordem abaixo/)).toBeVisible();
  const first = phone.getByRole("article", { name: "1ª entrega, Bruno" });
  await expect(first).toContainText("Avenida Paulista, 1000 - Bela Vista, São Paulo/SP");
  await expect(first).toContainText("Referência: Portão azul");
  await expect(first).toContainText(/Receber no Pix\s*R\$\s56,80/);
  await expect(first.getByRole("link", { name: "Abrir no mapa" })).toHaveAttribute(
    "href",
    /^https:\/\/www\.google\.com\/maps\/search\/\?api=1&query=-23\./,
  );
  await expect(first.getByRole("link", { name: "Ligar" })).toHaveAttribute("href", /^tel:\+55119\d{8}$/);
  await expect(phone.getByRole("article", { name: "2ª entrega, Ana" })).toBeVisible();

  await deliver(phone, "Bruno");
  await expect(phone.getByRole("heading", { name: "Viagem · 1 de 2 entregues" })).toBeVisible();
  await expect(first).toContainText(/Entregue às \d\d:\d\d/);
  await expect(first.getByRole("button", { name: "Entregue a Bruno" })).toHaveCount(0);
  const brunoPage = await phone.context().newPage();
  await brunoPage.goto(`${APP_URL}/p/${tokens.Bruno}`);
  await expect(brunoPage.getByText("Pedido entregue. Bom apetite!")).toBeVisible();

  // A última entrega termina a viagem.
  await deliver(phone, "Ana");
  await expect(phone.getByText("Nenhuma entrega com você agora")).toBeVisible();
});

/**
 * "Entregador · Pedidos prontos": com a opção ligada em Gestão › Delivery, o entregador escolhe os
 * prontos e sai com eles; a equipe vê a viagem dele no painel.
 */
test("com a opção do restaurante, o entregador monta a própria viagem", async ({ browser, page, request }) => {
  const { slug, email, auth, products } = await restaurantWithDelivery(request);
  await turnOnDelivery(request, auth);
  await addTeamMember(request, auth.Authorization.replace("Bearer ", ""), "Diego Lima", "COURIER", PIN);
  await readyOrders(request, slug, auth, products.Guioza, ["Ana", "Bruno"]);

  // O dono liga a opção (vem desligada).
  await loginThroughForm(page, email);
  await page.goto("/admin/delivery");
  const option = page.getByRole("switch", { name: /O entregador monta a viagem pelo celular/ });
  await expect(option).not.toBeChecked();
  await option.check();
  await page.getByRole("button", { name: "Salvar", exact: true }).click();
  await expect(page.getByText("Delivery salvo.")).toBeVisible();

  const phone = await courierPhone(browser, request, auth);
  await expect(phone.getByRole("heading", { name: "Prontos para levar" })).toBeVisible();
  await expect(phone.getByRole("listitem")).toHaveCount(2);
  await expect(phone.getByRole("button", { name: "Escolha os pedidos" })).toBeDisabled();
  await phone.getByRole("checkbox", { name: /de Ana$/ }).click();
  await phone.getByRole("button", { name: "Sair com 1 pedido" }).click();

  await expect(phone.getByRole("heading", { name: "Viagem · 0 de 1 entregue" })).toBeVisible();
  await expect(phone.getByRole("article", { name: "1ª entrega, Ana" })).toBeVisible();

  await page.goto("/painel/delivery");
  const out = page.getByRole("region", { name: "Na rua" });
  await expect(out.getByRole("article", { name: "Viagem do Diego Lima, 1 entrega" })).toBeVisible();
  await expect(
    page.getByRole("region", { name: "Prontos" }).getByRole("article", { name: /entrega, Bruno/ }),
  ).toBeVisible();
});
