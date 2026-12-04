import { expect, test } from "@playwright/test";
import { API_URL, loginThroughForm } from "./support/account";
import { kitchenFinishes, placeDeliveryOrder, restaurantWithDelivery, turnOnDelivery } from "./support/delivery";

test.describe.configure({ timeout: 120_000 });

/**
 * A viagem do entregador (RF47, D3.2; desenho "Painel · Montar a viagem do entregador"): a equipe marca
 * os pedidos prontos, escolhe quem leva e a ordem das paradas, e todos saem juntos para a coluna "Na rua".
 * A entrega da última parada termina a viagem.
 */
test("a equipe monta a viagem, o entregador sai com todos e a viagem termina na última parada", async ({
  page,
  request,
}) => {
  const { slug, email, auth, products } = await restaurantWithDelivery(request);
  await turnOnDelivery(request, auth);
  for (const name of ["Diego", "Carlos"]) {
    const added = await request.post(`${API_URL}/api/v1/team-members`, {
      headers: auth,
      data: { name, role: "COURIER", pin: "471203" },
    });
    expect(added.status()).toBe(201);
  }
  const tokens: Record<string, string> = {};
  for (const name of ["Ana", "Bruno", "Carla"]) {
    tokens[name] = await placeDeliveryOrder(slug, products.Guioza, name, 2);
  }
  const board = await request.get(`${API_URL}/api/v1/delivery-orders`, { headers: auth });
  for (const order of (await board.json()).orders as { id: string }[]) {
    const accepted = await request.post(`${API_URL}/api/v1/delivery-orders/${order.id}/accept`, {
      headers: auth,
      data: { prepMinutes: 20 },
    });
    expect(accepted.status()).toBe(204);
  }
  await kitchenFinishes(request, auth);

  await loginThroughForm(page, email);
  await page.goto("/painel/delivery");
  const ready = page.getByRole("region", { name: "Prontos" });
  await expect(ready.getByRole("article")).toHaveCount(3);
  await expect(ready.getByRole("button", { name: "Marque os pedidos da viagem" })).toBeDisabled();

  // Marca a Ana e o Bruno; a Carla fica para depois.
  await ready.getByRole("checkbox", { name: /de Ana, na viagem/ }).click();
  await ready.getByRole("checkbox", { name: /de Bruno, na viagem/ }).click();
  await ready.getByRole("button", { name: "Montar viagem com 2 pedidos" }).click();

  const dialog = page.getByRole("dialog");
  await expect(dialog.getByRole("heading", { name: "Viagem com 2 entregas" })).toBeVisible();
  // Os dois no restaurante; vem escolhido o primeiro pelo nome.
  await expect(dialog.getByRole("radio", { name: /Carlos/ })).toBeChecked();
  await dialog.getByRole("radio", { name: /Diego/ }).check();
  // A ordem começa na da marcação; o Bruno passa para a primeira parada.
  const stops = dialog.getByRole("listitem");
  await expect(stops.nth(0)).toContainText("Ana");
  await dialog.getByRole("button", { name: "Subir Bruno" }).click();
  await expect(stops.nth(0)).toContainText("Bruno");
  await expect(stops.nth(1)).toContainText("Ana");
  await expect(dialog).toContainText("Os clientes recebem pelo WhatsApp o aviso de saída, com o link do pedido.");
  await dialog.getByRole("button", { name: "Sair para entrega" }).click();
  await expect(dialog).toHaveCount(0);

  // Os dois saem juntos, na viagem do Diego; a Carla continua pronta.
  const trip = page
    .getByRole("region", { name: "Na rua" })
    .getByRole("article", { name: "Viagem do Diego, 2 entregas" });
  await expect(trip).toContainText(/saiu às \d\d:\d\d · 0 de 2 entregues/);
  await expect(trip.getByRole("listitem").nth(0)).toContainText("1. nº");
  await expect(trip.getByRole("listitem").nth(0)).toContainText("Bruno");
  await expect(trip.getByRole("listitem").nth(1)).toContainText("Ana");
  // O que cobrar na porta: o pagamento na entrega (não "na retirada") e o total com a taxa.
  await expect(trip.getByRole("listitem").nth(0)).toContainText("Pix na entrega");
  await expect(ready.getByRole("article")).toHaveCount(1);
  await expect(ready.getByRole("article", { name: /entrega, Carla/ })).toBeVisible();

  const brunoPage = await page.context().newPage();
  await brunoPage.goto(`/p/${tokens.Bruno}`);
  await expect(brunoPage.getByRole("status")).toContainText("Saiu para entrega");

  // O Bruno recebe: a parada fica com a hora, e a viagem continua.
  await trip.getByRole("button", { name: /Entregue e recebido: pedido nº \d+, de Bruno/ }).click();
  await expect(trip).toContainText("1 de 2 entregues");
  await expect(trip.getByRole("listitem").nth(0)).toContainText(/entregue \d\d:\d\d/);

  // Na rua, o Diego não pode levar a Carla; o Carlos pode.
  await ready.getByRole("checkbox", { name: /de Carla, na viagem/ }).click();
  await ready.getByRole("button", { name: "Montar viagem com 1 pedido" }).click();
  await expect(dialog.getByRole("radio", { name: /Diego/ })).toBeDisabled();
  await expect(dialog).toContainText(/Na rua · saiu às \d\d:\d\d/);
  await dialog.getByRole("button", { name: "Voltar" }).click();
  await expect(dialog).toHaveCount(0);

  // A Ana recebe: a última parada termina a viagem.
  await trip.getByRole("button", { name: /Entregue e recebido: pedido nº \d+, de Ana/ }).click();
  await expect(trip).toHaveCount(0);
  await brunoPage.reload();
  await expect(brunoPage.getByText("Pedido entregue. Bom apetite!")).toBeVisible();
});
