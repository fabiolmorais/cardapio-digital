import { expect, test } from "@playwright/test";
import { lastCode, restaurantWithDelivery } from "./support/delivery";

test.describe.configure({ timeout: 90_000 });

test("o cliente pede pelo link, confirma o celular pelo código e acompanha o pedido", async ({ page, request }) => {
  const { slug } = await restaurantWithDelivery(request);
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
