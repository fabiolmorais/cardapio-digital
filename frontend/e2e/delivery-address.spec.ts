import { expect, test } from "@playwright/test";
import { API_URL, loginThroughForm } from "./support/account";
import { lastCode, restaurantWithDelivery } from "./support/delivery";

test.describe.configure({ timeout: 90_000 });

/**
 * A entrega (D2.1) com o simulador local do mapa: todo CEP existe numa "Rua de Teste", o endereço cai
 * perto da Praça da Sé e a rota é a linha reta vezes 1,3.
 */
const SE = { latitude: -23.5505, longitude: -46.6333 };

test("o dono liga a entrega, marca o ponto de saída e as faixas", async ({ page, request }) => {
  const { email, auth } = await restaurantWithDelivery(request);
  await loginThroughForm(page, email);
  await page.goto("/admin/delivery");

  const section = page.getByRole("region", { name: "Entrega" });
  await expect(section.getByText("Nenhum ponto marcado ainda.")).toBeVisible();
  await section.getByRole("switch", { name: /Entregar com motoboy/ }).check();

  // O endereço de retirada já vem no campo: o mapa abre no ponto achado.
  await expect(section.getByLabel("Endereço do restaurante")).toHaveValue("Rua das Flores, 120");
  await section.getByRole("button", { name: "Achar no mapa" }).click();
  await expect(section.getByRole("group", { name: "Mapa do ponto de saída do motoboy" })).toBeVisible();
  await expect(section.getByText(/Ponto marcado/)).toBeVisible();

  await section.getByRole("button", { name: "Adicionar faixa" }).click();
  await section.getByLabel("Até (km)").fill("2");
  await section.getByLabel("Taxa (R$)").fill("5,00");
  await section.getByRole("button", { name: "Adicionar faixa" }).click();
  await section.getByLabel("Até (km)").nth(1).fill("6,5");
  await section.getByLabel("Taxa (R$)").nth(1).fill("9");
  // O pedido mínimo e as formas de pagamento na entrega (D2.2): sem o cartão com o motoboy.
  await section.getByLabel("Pedido mínimo para entrega (R$)").fill("30");
  await section.getByRole("checkbox", { name: "Cartão na maquininha" }).uncheck();
  await section.getByRole("button", { name: "Salvar a entrega" }).click();
  await expect(section.getByText("Entrega salva.")).toBeVisible();

  const area = await (await request.get(`${API_URL}/api/v1/delivery-settings/area`, { headers: auth })).json();
  expect(area.delivers).toBe(true);
  expect(area.origin.latitude).toBeCloseTo(SE.latitude, 1);
  expect(area.bands).toEqual([
    { upToMeters: 2000, feeCents: 500 },
    { upToMeters: 6500, feeCents: 900 },
  ]);
  expect(area.minimumOrderCents).toBe(3000);
  expect(area.payOnDelivery).toEqual(["PIX", "CASH"]);

  await page.reload();
  await expect(section.getByLabel("Até (km)").nth(1)).toHaveValue("6,5");
  await expect(section.getByLabel("Taxa (R$)").first()).toHaveValue("5,00");
  await expect(section.getByLabel("Pedido mínimo para entrega (R$)")).toHaveValue("30,00");
  await expect(section.getByRole("checkbox", { name: "Cartão na maquininha" })).not.toBeChecked();
});

test("o cliente salva o endereço com o pino e vê a taxa", async ({ page, request }) => {
  const { slug, auth } = await restaurantWithDelivery(request);
  const saved = await request.put(`${API_URL}/api/v1/delivery-settings/area`, {
    headers: auth,
    data: {
      delivers: true,
      origin: SE,
      bands: [{ upToMeters: 10000, feeCents: 700 }],
      minimumOrderCents: 0,
      payOnDelivery: ["PIX"],
    },
  });
  expect(saved.status()).toBe(200);
  const phone = `119${String(Math.floor(Math.random() * 1e8)).padStart(8, "0")}`;

  await page.goto(`/d/${slug}/endereco`);
  await expect(page.getByRole("heading", { name: "Onde entregar?" })).toBeVisible();
  await page.getByRole("link", { name: "Confirmar o celular" }).click();
  await page.getByLabel("Seu nome").fill("João");
  await page.getByLabel("Celular com DDD").fill(phone);
  await page.getByRole("button", { name: "Receber o código" }).click();
  await expect(page.getByRole("heading", { name: "Digite o código" })).toBeVisible();
  await page.getByLabel("Código").fill(await lastCode(request, phone));
  await page.getByRole("button", { name: "Confirmar" }).click();

  // Volta para o endereço, já identificado.
  await expect(page.getByRole("heading", { name: "Onde entregar?" })).toBeVisible();
  await expect(page.getByText("Nenhum endereço salvo ainda.")).toBeVisible();
  await page.getByRole("button", { name: "Novo endereço" }).click();

  await page.getByLabel("CEP").fill("01310100");
  await expect(page.getByLabel("CEP")).toHaveValue("01310-100");
  await expect(page.getByLabel("Rua")).toHaveValue("Rua de Teste 100");
  await expect(page.getByLabel("Cidade")).toHaveValue("São Paulo");
  await page.getByLabel("Número").fill("1000");
  await page.getByLabel("Complemento (opcional)").fill("apto 31");
  await page.getByRole("button", { name: "Ver no mapa" }).click();

  await expect(page.getByRole("heading", { name: "Confirme o local da entrega" })).toBeVisible();
  await expect(page.getByRole("group", { name: "Mapa do local da entrega" })).toBeVisible();
  await page.getByRole("button", { name: "Confirmar o local" }).click();

  await expect(page.getByRole("heading", { name: "Onde entregar?" })).toBeVisible();
  const card = page.getByRole("listitem").filter({ hasText: "Rua de Teste 100, 1000, apto 31" });
  await expect(card.getByText(/^Entrega R\$\s7,00 · [\d,]+ (km|m)$/)).toBeVisible();

  // Removido, sai da lista.
  await card.getByRole("button", { name: /Remover o endereço/ }).click();
  await expect(page.getByText("Endereço removido.")).toBeVisible();
  await expect(page.getByText("Nenhum endereço salvo ainda.")).toBeVisible();
});

test("o CEP que não existe deixa preencher à mão", async ({ page, request }) => {
  const { slug } = await restaurantWithDelivery(request);
  const phone = `119${String(Math.floor(Math.random() * 1e8)).padStart(8, "0")}`;
  await page.goto(`/d/${slug}/entrar?depois=endereco`);
  await page.getByLabel("Seu nome").fill("Ana");
  await page.getByLabel("Celular com DDD").fill(phone);
  await page.getByRole("button", { name: "Receber o código" }).click();
  await expect(page.getByRole("heading", { name: "Digite o código" })).toBeVisible();
  await page.getByLabel("Código").fill(await lastCode(request, phone));
  await page.getByRole("button", { name: "Confirmar" }).click();

  // O restaurante não entrega ainda: o aviso aparece, mas o endereço pode ser salvo.
  await expect(page.getByText("Este restaurante não está entregando agora: só retirada.")).toBeVisible();
  await page.getByRole("button", { name: "Novo endereço" }).click();
  await page.getByLabel("CEP").fill("99999-000");
  await expect(page.getByRole("alert").filter({ hasText: "Não encontramos esse CEP" })).toBeVisible();
  await expect(page.getByLabel("Rua")).toHaveValue("");
});
