import { expect, test } from "@playwright/test";
import { loginThroughForm, openMenu } from "./support/account";
import { restaurantWithDelivery } from "./support/delivery";

test.describe.configure({ timeout: 90_000 });

/** A cobrança do delivery por pedido aceito (ADR 0017, D2.4) na tela Assinatura. */
test("o dono vê a cobrança do delivery e escolhe o dia do fechamento", async ({ page, request }) => {
  const { email } = await restaurantWithDelivery(request);
  await loginThroughForm(page, email);

  await openMenu(page);
  await page.getByRole("link", { name: /Assinatura/ }).click();
  const delivery = page.getByRole("region", { name: "Delivery" });
  await expect(delivery).toContainText(
    "Sem % das suas vendas: R$ 0,49 por pedido aceito, de entrega ou de retirada, com mínimo de R$ 29,90",
  );
  await expect(delivery).toContainText(
    /Período de \d{2}\/\d{2}\/\d{4} a \d{2}\/\d{2}\/\d{4} · fecha em \d{2}\/\d{2}\/\d{4}/,
  );
  await expect(delivery).toContainText("Você está no teste grátis");

  // O dia novo vale a partir do próximo fechamento.
  await delivery.getByLabel("Dia do fechamento da fatura").click();
  await page.getByRole("option", { name: "Todo dia 10" }).click();
  await expect(delivery.getByRole("status")).toHaveText("A partir do próximo fechamento, a fatura fecha todo dia 10.");
  await page.reload();
  await expect(page.getByRole("region", { name: "Delivery" }).getByRole("status")).toHaveText(
    "A partir do próximo fechamento, a fatura fecha todo dia 10.",
  );
});
