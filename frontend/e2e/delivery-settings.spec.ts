import { expect, test } from "@playwright/test";
import { API_URL, apiLogin, createAccount, loginThroughForm, openMenu } from "./support/account";

test.describe.configure({ timeout: 60_000 });

test("o dono liga o delivery com a retirada, os horários e as formas de pagamento", async ({ page, request }) => {
  const { email } = await createAccount(request);
  await loginThroughForm(page, email);

  await openMenu(page);
  await page.getByRole("navigation").getByRole("link", { name: "Delivery", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Delivery", level: 1 })).toBeVisible();
  await expect(page.getByText("Nenhum horário ainda. Sem horário, o delivery não abre.")).toBeVisible();

  // Ligar sem o endereço: o back explica o que falta.
  await page.getByRole("switch", { name: /Delivery ligado/ }).check();
  await page.getByRole("button", { name: "Salvar", exact: true }).click();
  await expect(page.getByRole("alert").filter({ hasText: "endereço de retirada" })).toBeVisible();

  await page.getByLabel("Endereço de retirada").fill("Rua das Flores, 120 · Centro");
  await page.getByRole("region", { name: "Retirada" }).getByRole("checkbox", { name: "Dinheiro" }).uncheck();
  await page.getByRole("switch", { name: /Pagar na entrega ou na retirada só quem já pediu/ }).check();

  // Dois horários: sexta passando da meia-noite e o almoço de domingo.
  await page.getByRole("button", { name: "Adicionar horário" }).click();
  await page.getByRole("button", { name: "Adicionar horário" }).click();
  const hours = page.getByRole("region", { name: "Horários do delivery" });
  await hours.getByLabel("Dia").first().click();
  await page.getByRole("option", { name: "Sexta" }).click();
  await hours.getByLabel("Fecha").first().fill("00:30");
  await expect(hours.getByText("passa da meia-noite")).toBeVisible();
  await hours.getByLabel("Dia").nth(1).click();
  await page.getByRole("option", { name: "Domingo" }).click();
  await hours.getByLabel("Abre").nth(1).fill("11:30");
  await hours.getByLabel("Fecha").nth(1).fill("15:00");

  await page.getByRole("button", { name: "Salvar", exact: true }).click();
  await expect(page.getByRole("status")).toHaveText("Delivery salvo.");

  // Recarregada, a tela mostra o que ficou salvo.
  await page.reload();
  await expect(page.getByRole("switch", { name: /Delivery ligado/ })).toBeChecked();
  await expect(page.getByLabel("Endereço de retirada")).toHaveValue("Rua das Flores, 120 · Centro");
  await expect(
    page.getByRole("region", { name: "Retirada" }).getByRole("checkbox", { name: "Dinheiro" }),
  ).not.toBeChecked();
  await expect(
    page.getByRole("region", { name: "Retirada" }).getByRole("checkbox", { name: "Pix do restaurante" }),
  ).toBeChecked();
  await expect(page.getByRole("switch", { name: /Pagar na entrega ou na retirada só quem já pediu/ })).toBeChecked();
  await expect(hours.getByLabel("Fecha").first()).toHaveValue("00:30");
  await expect(hours.getByLabel("Abre").nth(1)).toHaveValue("11:30");

  // Tirar um horário.
  await hours.getByRole("button", { name: "Tirar o horário de Domingo, das 11:30" }).click();
  await page.getByRole("button", { name: "Salvar", exact: true }).click();
  await expect(page.getByRole("status")).toHaveText("Delivery salvo.");
  await expect(hours.getByLabel("Dia")).toHaveCount(1);
});

test("o gerente tira do delivery um produto que não viaja bem", async ({ page, request }) => {
  const { email } = await createAccount(request);
  const token = await apiLogin(request, email);
  const auth = { Authorization: `Bearer ${token}` };
  const category = await request.post(`${API_URL}/api/v1/menu-categories`, {
    headers: auth,
    data: { name: "Bebidas" },
  });
  const categoryId = (await category.json()).id as string;
  const created = await request.post(`${API_URL}/api/v1/products`, {
    headers: auth,
    data: { categoryId, name: "Chope", priceCents: 1200, featured: false, available: true },
  });
  const productId = (await created.json()).id as string;
  await loginThroughForm(page, email);

  // Com o delivery desligado, a chave nem aparece.
  await page.goto(`/admin/cardapio/produtos/${productId}`);
  await expect(page.getByRole("switch", { name: /Disponível hoje/ })).toBeVisible();
  await expect(page.getByRole("switch", { name: /Disponível no delivery/ })).toHaveCount(0);

  const settings = await request.put(`${API_URL}/api/v1/delivery-settings`, {
    headers: auth,
    data: {
      enabled: true,
      pickupAddress: "Rua das Flores, 120",
      prepMinutes: 30,
      payOnPickup: ["PIX"],
      autoAccept: false,
      payOnPickupKnownOnly: false,
      hours: [],
    },
  });
  expect(settings.status()).toBe(200);

  await page.reload();
  const forDelivery = page.getByRole("switch", { name: /Disponível no delivery/ });
  await expect(forDelivery).toBeChecked();
  await forDelivery.uncheck();
  await page.getByRole("button", { name: "Salvar", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Cardápio", level: 1 })).toBeVisible();

  const saved = await request.get(`${API_URL}/api/v1/products/${productId}`, { headers: auth });
  expect((await saved.json()).availableForDelivery).toBe(false);
  await page.goto(`/admin/cardapio/produtos/${productId}`);
  await expect(page.getByRole("switch", { name: /Disponível no delivery/ })).not.toBeChecked();
});
