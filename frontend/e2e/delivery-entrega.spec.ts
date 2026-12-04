import { expect, test } from "@playwright/test";
import { loginThroughForm } from "./support/account";
import {
  kitchenFinishes,
  lastCode,
  placeDeliveryOrder,
  restaurantWithDelivery,
  turnOnDelivery,
} from "./support/delivery";

test.describe.configure({ timeout: 120_000 });

/**
 * O pedido de entrega (D2.2) com o simulador local do mapa: todo CEP existe numa "Rua de Teste", o
 * endereço cai perto da Praça da Sé e a rota é a linha reta vezes 1,3 (dentro da faixa de 10 km).
 */
test("o cliente escolhe a entrega, salva o endereço pela sacola e paga com a taxa", async ({ page, request }) => {
  const { slug, auth } = await restaurantWithDelivery(request);
  await turnOnDelivery(request, auth);
  const phone = `119${String(Math.floor(Math.random() * 1e8)).padStart(8, "0")}`;

  await page.goto(`/d/${slug}`);
  await page.getByRole("button", { name: /Adicionar Guioza/ }).click();
  await page
    .getByRole("dialog")
    .getByRole("button", { name: /Adicionar/ })
    .click();
  await page.getByRole("link", { name: /Ver sacola/ }).click();

  // A entrega vem escolhida; para o endereço, primeiro o celular.
  await expect(page.getByRole("heading", { name: "Sua sacola" })).toBeVisible();
  await expect(page.getByRole("radio", { name: "Entrega" })).toBeChecked();
  await expect(page.getByText("Confirme o seu celular para escolher o endereço.")).toBeVisible();
  await page.getByRole("link", { name: "Continuar" }).click();
  await page.getByLabel("Seu nome").fill("João");
  await page.getByLabel("Celular com DDD").fill(phone);
  await page.getByRole("button", { name: "Receber o código" }).click();
  await expect(page.getByRole("heading", { name: "Digite o código" })).toBeVisible();
  await page.getByLabel("Código").fill(await lastCode(request, phone));
  await page.getByRole("button", { name: "Confirmar" }).click();

  // De volta à sacola: sem endereço, e abaixo do pedido mínimo (R$ 24,90 de R$ 30,00).
  await expect(page.getByRole("heading", { name: "Sua sacola" })).toBeVisible();
  await expect(page.getByText("Nenhum endereço salvo ainda.")).toBeVisible();
  await expect(page.getByText(/Faltam R\$\s5,10 para o pedido mínimo de entrega/)).toBeVisible();
  await expect(page.getByRole("button", { name: "Enviar pedido" })).toBeDisabled();

  // O endereço novo, com o pino, volta para a sacola já escolhido.
  await page.getByRole("link", { name: "Adicionar endereço" }).click();
  await expect(page.getByRole("heading", { name: "Onde entregar?" })).toBeVisible();
  await page.getByRole("button", { name: "Novo endereço" }).click();
  await page.getByLabel("CEP").fill("01310100");
  await expect(page.getByLabel("Rua")).toHaveValue("Rua de Teste 100");
  await page.getByLabel("Número").fill("1000");
  await page.getByLabel("Complemento (opcional)").fill("apto 31");
  await page.getByRole("button", { name: "Ver no mapa" }).click();
  await page.getByRole("button", { name: "Confirmar o local" }).click();

  await expect(page).toHaveURL(/\/sacola\?endereco=/);
  const address = page.getByRole("radio", { name: /Rua de Teste 100, 1000, apto 31/ });
  await expect(address).toBeChecked();
  await expect(page.getByText(/^Entrega R\$\s7,00 · /)).toBeVisible();

  // Mais um guioza passa do mínimo: R$ 49,80 + R$ 7,00 de taxa.
  await page.getByRole("button", { name: "Aumentar Guioza" }).click();
  await expect(page.getByText(/Faltam/)).toHaveCount(0);
  await expect(page.getByText(/R\$\s56,80/)).toBeVisible();
  // Na entrega, só Pix e dinheiro; o troco é sobre o total com a taxa.
  await expect(page.getByRole("radio", { name: "Cartão" })).toHaveCount(0);
  await page.getByRole("radio", { name: "Dinheiro" }).check();
  await page.getByLabel("Troco para quanto?").fill("50");
  await expect(page.getByText("O troco precisa ser maior que o total.")).toBeVisible();
  await page.getByLabel("Troco para quanto?").fill("100");
  await page.getByRole("button", { name: "Enviar pedido" }).click();

  await expect(page).toHaveURL(/\/p\/[^/]+$/);
  await expect(page.getByText("Esperando o restaurante aceitar")).toBeVisible();
  await expect(page.getByRole("heading", { name: "Onde entregar" })).toBeVisible();
  await expect(page.getByText("Rua de Teste 100, 1000, apto 31 - Centro, São Paulo/SP")).toBeVisible();
  await expect(page.getByText("Pronto, esperando o motoboy")).toBeVisible();
  await expect(page.getByText("Pagamento na entrega: Dinheiro · Troco para R$ 100,00")).toBeVisible();
  await expect(page.getByText(/R\$\s56,80/)).toBeVisible();
});

test("a equipe aceita a entrega, marca a saída e a chegada, e o cliente acompanha", async ({ page, request }) => {
  const { slug, email, auth, products } = await restaurantWithDelivery(request);
  await turnOnDelivery(request, auth);
  const ana = await placeDeliveryOrder(slug, products.Guioza, "Ana", 2);

  await loginThroughForm(page, email);
  await page.goto("/painel/delivery");
  const card = page.getByRole("region", { name: "Novos" }).getByRole("article", { name: /entrega, Ana/ });
  await expect(card).toContainText("Avenida Paulista, 1000 - Bela Vista, São Paulo/SP");
  await expect(card).toContainText("Referência: Portão azul");
  await expect(card).toContainText(/Entregar em \([\d,]+ km pela rota\)/);
  await expect(card).toContainText(/Taxa de entrega\s*R\$\s7,00/);
  await expect(card).toContainText(/R\$\s56,80/);

  await card.getByRole("button", { name: /Aceitar · pronto às \d\d:\d\d/ }).click();
  const cooking = page.getByRole("region", { name: "Em preparo" }).getByRole("article", { name: /entrega, Ana/ });
  await expect(cooking).toContainText("Avenida Paulista, 1000");

  // A cozinha termina; a equipe entrega ao motoboy e, na volta, marca a entrega (D2.3).
  await kitchenFinishes(request, auth);
  const ready = page.getByRole("region", { name: "Prontos" }).getByRole("article", { name: /entrega, Ana/ });
  await ready.getByRole("button", { name: "Saiu para entrega" }).click();
  // Saiu sozinho (sem viagem): vai para a coluna "Na rua" (D3.2).
  await expect(ready).toHaveCount(0);
  const out = page.getByRole("region", { name: "Na rua" }).getByRole("article", { name: /entrega, Ana/ });
  await expect(out).toContainText(/saiu às \d\d:\d\d/);

  const anaPage = await page.context().newPage();
  await anaPage.goto(`/p/${ana}`);
  await expect(anaPage.getByRole("status")).toContainText("Saiu para entrega");
  await expect(anaPage.getByText(/Saiu às \d\d:\d\d\. O entregador está a caminho\./)).toBeVisible();

  await out.getByRole("button", { name: "Entregue e recebido" }).click();
  await expect(out).toHaveCount(0);
  await anaPage.reload();
  await expect(anaPage.getByText("Pedido entregue. Bom apetite!")).toBeVisible();
  await expect(anaPage.getByText(/R\$\s56,80/)).toBeVisible();
});
