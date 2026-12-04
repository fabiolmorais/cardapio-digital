import { devices, expect, test, type Page } from "@playwright/test";
import { addTeamMember, API_URL, apiLogin, createAccount, linkDeviceByCode, loginThroughForm } from "./support/account";

const APP_URL = "http://localhost:3000";
const PIN = "471203";

async function typePin(phone: Page, pin: string) {
  for (const digit of pin) {
    await phone.getByRole("button", { name: digit, exact: true }).click();
  }
}

/** O celular mostra o código; o dono do restaurante vincula como entregador. */
async function linkAsCourier(phone: Page, request: Parameters<typeof apiLogin>[0], token: string) {
  await expect(phone.getByTestId("pairing-code")).toBeVisible();
  const code = await phone.getByTestId("pairing-code").getAttribute("data-code");
  return linkDeviceByCode(request, token, code!, "Celular do Jonas", "COURIER");
}

test("o entregador vincula o celular a dois restaurantes e entra com o PIN de cada um", async ({
  browser,
  request,
}) => {
  const sakura = await createAccount(request);
  const sakuraToken = await apiLogin(request, sakura.email);
  await addTeamMember(request, sakuraToken, "Jonas Pereira", "COURIER", PIN);
  await addTeamMember(request, sakuraToken, "Carlos Souza", "STAFF", "258014");
  const bistro = await createAccount(request);
  const bistroToken = await apiLogin(request, bistro.email);
  await addTeamMember(request, bistroToken, "Jonas Pereira", "COURIER", PIN);

  const context = await browser.newContext({ ...devices["Pixel 7"], locale: "pt-BR" });
  const phone = await context.newPage();
  await phone.goto(`${APP_URL}/entregador`);
  await expect(
    phone.getByText("Peça ao gerente para vincular este celular como Entregador.", { exact: false }),
  ).toBeVisible();
  const sakuraDevice = await linkAsCourier(phone, request, sakuraToken);

  // Vinculado: a lista de restaurantes, com o primeiro.
  await expect(phone.getByRole("heading", { name: "Seus restaurantes" })).toBeVisible({ timeout: 10_000 });
  await expect(phone.getByRole("button", { name: `Entrar em ${sakura.establishmentName}` })).toBeVisible();

  // Mais um restaurante no mesmo celular.
  await phone.getByRole("button", { name: "Vincular outro restaurante" }).click();
  await linkAsCourier(phone, request, bistroToken);
  await expect(phone.getByRole("button", { name: `Entrar em ${bistro.establishmentName}` })).toBeVisible({
    timeout: 10_000,
  });
  await expect(phone.getByRole("button", { name: `Entrar em ${sakura.establishmentName}` })).toBeVisible();

  // O PIN do Sakura mostra só os entregadores dele (o garçom não entra por aqui).
  await phone.getByRole("button", { name: `Entrar em ${sakura.establishmentName}` }).click();
  await expect(phone.getByRole("heading", { name: "Quem está entrando?" })).toBeVisible();
  const team = phone.getByRole("group", { name: "Equipe" });
  await expect(team.getByRole("button")).toHaveCount(1);
  await team.getByRole("button", { name: "Jonas Pereira, Entregador" }).click();
  await typePin(phone, PIN);

  await expect(phone).toHaveURL(/\/entregador\/inicio$/);
  await expect(phone.getByText("Nenhuma entrega com você agora")).toBeVisible();
  await expect(phone.getByRole("main").getByText(sakura.establishmentName)).toBeVisible();

  // O painel da equipe não é dele: volta para o app do entregador.
  await phone.goto(`${APP_URL}/painel`);
  await expect(phone).toHaveURL(/\/entregador\/inicio$/);

  // Trocar de restaurante: sai e volta para a lista; o Bistrô entra com o PIN de lá.
  await phone.getByRole("button", { name: "Trocar de restaurante" }).click();
  await expect(phone).toHaveURL(/\/entregador$/);
  await phone.getByRole("button", { name: `Entrar em ${bistro.establishmentName}` }).click();
  await phone.getByRole("button", { name: "Jonas Pereira, Entregador" }).click();
  await typePin(phone, PIN);
  await expect(phone).toHaveURL(/\/entregador\/inicio$/);
  await expect(phone.getByText("Nenhuma entrega com você agora")).toBeVisible();
  await expect(phone.getByRole("main").getByText(bistro.establishmentName)).toBeVisible();
  await phone.getByRole("button", { name: "Trocar de restaurante" }).click();
  await expect(phone).toHaveURL(/\/entregador$/);

  // O Sakura desvincula o celular: o restaurante some da lista.
  const unlink = await request.delete(`${API_URL}/api/v1/devices/${sakuraDevice}`, {
    headers: { Authorization: `Bearer ${sakuraToken}` },
  });
  expect(unlink.status()).toBe(204);
  await phone.reload();
  await expect(phone.getByRole("button", { name: `Entrar em ${bistro.establishmentName}` })).toBeVisible();
  await expect(phone.getByRole("button", { name: `Entrar em ${sakura.establishmentName}` })).toHaveCount(0);
  await context.close();
});

test("o QR Code de entregador abre o app do entregador já vinculado", async ({ browser, request }) => {
  const { email, establishmentName } = await createAccount(request);
  const token = await apiLogin(request, email);
  const invite = await request.post(`${API_URL}/api/v1/devices/invites`, {
    headers: { Authorization: `Bearer ${token}` },
    data: { name: "Celular do Jonas", type: "COURIER" },
  });
  expect(invite.status()).toBe(201);
  const { url } = await invite.json();
  expect(url).toContain("/entregador#convite=");

  const context = await browser.newContext({ ...devices["Pixel 7"], locale: "pt-BR" });
  const phone = await context.newPage();
  await phone.goto(url);
  await expect(phone.getByRole("button", { name: `Entrar em ${establishmentName}` })).toBeVisible({
    timeout: 10_000,
  });
  await expect(phone).toHaveURL(/\/entregador$/); // o segredo sai do endereço
  await context.close();
});

test("o dono cadastra entregador na equipe e vincula o celular como Entregador", async ({ page, request }) => {
  const { email } = await createAccount(request);
  await loginThroughForm(page, email);
  await page.goto("/admin/equipe");
  await page.getByRole("button", { name: "Adicionar pessoa" }).click();
  const add = page.getByRole("dialog");
  await add.getByLabel("Nome").fill("Jonas Pereira");
  await add.getByRole("radio", { name: /Entregador/ }).check();
  await add.getByLabel("PIN").fill(PIN);
  await add.getByRole("button", { name: "Adicionar" }).click();
  await expect(add).toBeHidden();
  await expect(page.getByRole("row").filter({ hasText: "Jonas Pereira" })).toContainText("Entregador");
  await expect(page.getByRole("radio", { name: /Celular do entregador/ })).toBeVisible();
});
