import { expect, test } from "@playwright/test";
import { createAccount, loginThroughForm, openMenu } from "./support/account";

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
  await page.getByRole("button", { name: "Salvar" }).click();
  await expect(page.getByRole("alert").filter({ hasText: "endereço de retirada" })).toBeVisible();

  await page.getByLabel("Endereço de retirada").fill("Rua das Flores, 120 · Centro");
  await page.getByRole("checkbox", { name: "Dinheiro" }).uncheck();
  await page.getByRole("switch", { name: /Pagar na retirada só quem já pediu/ }).check();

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

  await page.getByRole("button", { name: "Salvar" }).click();
  await expect(page.getByRole("status")).toHaveText("Delivery salvo.");

  // Recarregada, a tela mostra o que ficou salvo.
  await page.reload();
  await expect(page.getByRole("switch", { name: /Delivery ligado/ })).toBeChecked();
  await expect(page.getByLabel("Endereço de retirada")).toHaveValue("Rua das Flores, 120 · Centro");
  await expect(page.getByRole("checkbox", { name: "Dinheiro" })).not.toBeChecked();
  await expect(page.getByRole("checkbox", { name: "Pix do restaurante" })).toBeChecked();
  await expect(page.getByRole("switch", { name: /Pagar na retirada só quem já pediu/ })).toBeChecked();
  await expect(hours.getByLabel("Fecha").first()).toHaveValue("00:30");
  await expect(hours.getByLabel("Abre").nth(1)).toHaveValue("11:30");

  // Tirar um horário.
  await hours.getByRole("button", { name: "Tirar o horário de Domingo, das 11:30" }).click();
  await page.getByRole("button", { name: "Salvar" }).click();
  await expect(page.getByRole("status")).toHaveText("Delivery salvo.");
  await expect(hours.getByLabel("Dia")).toHaveCount(1);
});
