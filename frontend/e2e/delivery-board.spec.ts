import { expect, test, type APIRequestContext } from "@playwright/test";
import { API_URL, loginThroughForm, openMenu } from "./support/account";
import { placePickupOrder, restaurantWithDelivery } from "./support/delivery";

test.describe.configure({ timeout: 120_000 });

/** A cozinha faz tudo o que está na fila (pela API, como a tela da cozinha faria). */
async function kitchenFinishes(request: APIRequestContext, auth: Record<string, string>) {
  const queue = await request.get(`${API_URL}/api/v1/order-items`, { headers: auth, params: { page: 0, size: 100 } });
  expect(queue.status()).toBe(200);
  for (const item of (await queue.json()).content as { id: string }[]) {
    for (const step of ["start", "ready"]) {
      expect((await request.post(`${API_URL}/api/v1/order-items/${item.id}/${step}`, { headers: auth })).status()).toBe(
        204,
      );
    }
  }
}

test("a equipe aceita, recusa e entrega os pedidos de retirada no painel Delivery", async ({ page, request }) => {
  const { slug, email, auth, products } = await restaurantWithDelivery(request);
  const joao = await placePickupOrder(slug, products.Guioza, "João", 2);

  await loginThroughForm(page, email);
  // O item do menu só aparece com o delivery ligado, com os pedidos esperando o aceite.
  await openMenu(page);
  const nav = page.getByRole("navigation", { name: "Navegação" });
  await expect(nav.getByLabel("1 pedido para aceitar")).toBeVisible();
  await nav
    .getByRole("link", { name: /Delivery/ })
    .first()
    .click();
  await expect(page).toHaveURL(/\/painel\/delivery$/);
  await expect(page.getByRole("heading", { name: "Delivery", level: 1 })).toBeVisible();
  await expect(page.getByText(/Aberto · retirada pronta em 25 min · 1 pedido hoje/)).toBeVisible();
  await expect(page.getByText("Aceitando pedidos")).toBeVisible();

  const received = page.getByRole("region", { name: "Novos" });
  const joaoCard = received.getByRole("article", { name: /retira, João/ });
  await expect(joaoCard).toContainText("2× Guioza");
  await expect(joaoCard).toContainText("Dinheiro na retirada, troco para R$ 100,00");
  await expect(joaoCard).toContainText(/R\$\s49,80/);
  // O padrão do restaurante (25 min) vem marcado, junto dos tempos de sempre.
  await expect(joaoCard.getByRole("button", { name: "25 min" })).toHaveAttribute("aria-pressed", "true");

  // Chega outro pedido com a tela aberta: aparece sozinho, pelo tempo real.
  const paulaToken = await placePickupOrder(slug, products.Guioza, "Paula");
  const paulaCard = received.getByRole("article", { name: /retira, Paula/ });
  await expect(paulaCard).toBeVisible();

  // Aceita o do João com 20 min: vai para a cozinha.
  await joaoCard.getByRole("button", { name: "20 min" }).click();
  await joaoCard.getByRole("button", { name: /Aceitar · pronto às \d\d:\d\d/ }).click();
  const accepted = page.getByRole("region", { name: "Em preparo" }).getByRole("article", { name: /João/ });
  await expect(accepted).toContainText("na fila");
  await expect(accepted).toContainText("Na fila");

  // Na tela da cozinha, a ficha diz "Retirada" (não "Balcão") e o nome de quem busca.
  const kitchen = await page.context().newPage();
  await kitchen.goto("/painel/cozinha");
  const ticket = kitchen.getByRole("region", { name: "Na fila" }).getByRole("article", { name: /Retirada · João/ });
  await expect(ticket).toContainText("Retirada");
  await expect(ticket).not.toContainText("Balcão");
  await kitchen.close();

  // Recusa o da Paula: o motivo vira a mensagem, que a equipe ajusta.
  await paulaCard.getByRole("button", { name: "Recusar" }).click();
  const refuse = page.getByRole("dialog", { name: /Recusar o pedido nº \d+\?/ });
  await refuse.getByRole("button", { name: "Acabou um ingrediente" }).click();
  await expect(refuse.getByLabel("Mensagem para o cliente")).toHaveValue("Acabou um ingrediente");
  await refuse.getByLabel("Mensagem para o cliente").fill("Acabou a massa da guioza.");
  await refuse.getByRole("button", { name: "Recusar pedido" }).click();
  await expect(refuse).toBeHidden();
  await expect(paulaCard).toHaveCount(0);

  // A Paula lê o motivo na página do pedido.
  const paulaPage = await page.context().newPage();
  await paulaPage.goto(`/p/${paulaToken}`);
  await expect(paulaPage.getByText("O restaurante não aceitou o pedido")).toBeVisible();
  await expect(paulaPage.getByText("Motivo: Acabou a massa da guioza.")).toBeVisible();

  // A cozinha termina: o pedido passa sozinho para "Prontos".
  await kitchenFinishes(request, auth);
  const ready = page.getByRole("region", { name: "Prontos" }).getByRole("article", { name: /João/ });
  await expect(ready).toContainText("Receber: Dinheiro na retirada, troco para R$ 100,00");
  await ready.getByRole("button", { name: "Recebi e entreguei ao cliente" }).click();
  await expect(ready).toHaveCount(0);

  const joaoPage = await page.context().newPage();
  await joaoPage.goto(`/p/${joao}`);
  await expect(joaoPage.getByText("Pedido retirado. Bom apetite!")).toBeVisible();

  // Pausa os pedidos novos e volta a aceitar.
  await page.getByRole("button", { name: "Pausar novos pedidos" }).click();
  await expect(page.getByText("Pedidos pausados")).toBeVisible();
  await expect(page.getByText(/Pausado · retirada pronta em 25 min · 2 pedidos hoje/)).toBeVisible();
  await page.getByRole("button", { name: "Voltar a aceitar pedidos" }).click();
  await expect(page.getByText("Aceitando pedidos")).toBeVisible();
});
