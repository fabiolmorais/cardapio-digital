import { expect, test, type Locator } from "@playwright/test";

/** A linha de um recurso no cartão do plano, marcada como incluída ou não. */
function feature(plan: Locator, label: string, included: boolean) {
  return plan.locator(`li[data-included="${included}"]`).filter({ hasText: label });
}

/**
 * O título está na tela, pela posição real. O toBeInViewport usa o IntersectionObserver, que no
 * Pixel 7 emulado com a janela de computador (1280 px) erra a posição nas páginas longas.
 */
async function expectOnScreen(heading: Locator) {
  await expect
    .poll(() =>
      heading.evaluate((el) => {
        const { top, bottom } = el.getBoundingClientRect();
        return top >= 0 && bottom <= window.innerHeight;
      }),
    )
    .toBe(true);
}

test("a página inicial apresenta o OhChefe e mostra os planos vindos da API", async ({ page }) => {
  await page.goto("/");

  await expect(page).toHaveTitle(/OhChefe/);
  await expect(page.getByRole("heading", { level: 1 })).toContainText("Ô, chefe!");

  // Todos os cartões listam todos os recursos: o que o plano tem e o que fica para os de cima.
  const essential = page.getByTestId("plan-essential");
  await expect(essential).toContainText("Essencial");
  await expect(essential).toContainText("R$ 119,90");
  await expect(essential).toContainText("Até 20 mesas");
  await expect(feature(essential, "Pedido pelo celular", true)).toBeVisible();
  await expect(feature(essential, "Comandas no balcão", true)).toBeVisible();
  await expect(feature(essential, "Vídeos nos pratos", true)).toBeVisible();
  await expect(feature(essential, "Filas de cozinha e bar", true)).toBeVisible();
  await expect(feature(essential, "Perfis e permissões", true)).toBeVisible();
  await expect(feature(essential, "Relatórios básicos", false)).toContainText("Não incluído");
  await expect(feature(essential, "Relatórios completos", false)).toBeVisible();
  await expect(feature(essential, "Várias unidades", false)).toBeVisible();

  const pro = page.getByTestId("plan-pro");
  await expect(pro).toContainText("R$ 149,90");
  await expect(pro).toContainText("Até 50 mesas");
  await expect(pro).toContainText("Teste grátis");
  await expect(feature(pro, "Relatórios básicos", true)).toBeVisible();
  await expect(feature(pro, "Relatórios completos", false)).toBeVisible();
  await expect(feature(pro, "Exportação de relatórios", false)).toBeVisible();

  const business = page.getByTestId("plan-business");
  await expect(feature(business, "Relatórios completos", true)).toBeVisible();
  await expect(feature(business, "Exportação de relatórios", true)).toBeVisible();
  await expect(feature(business, "Várias unidades", false)).toBeVisible();
  const enterprise = page.getByTestId("plan-enterprise");
  await expect(enterprise).toContainText("Sob consulta");
  await expect(enterprise.locator('li[data-included="false"]')).toHaveCount(0);

  // No anual, o preço é o do ano, com o equivalente por mês.
  await page.getByRole("button", { name: /Anual/ }).click();
  await expect(essential).toContainText("R$ 1.199,00/ano");
  await expect(essential).toContainText("Equivale a R$ 99,92 por mês");
});

test("a página inicial leva ao teste grátis e ao login", async ({ page }) => {
  await page.goto("/");
  await page.getByRole("banner").getByRole("link", { name: "Entrar" }).click();
  await expect(page).toHaveURL(/\/entrar$/);

  await page.goto("/");
  await page.getByRole("link", { name: "Testar grátis por 14 dias" }).first().click();
  await expect(page).toHaveURL(/\/cadastro$/);
});

test("as perguntas frequentes abrem e fecham", async ({ page }) => {
  await page.goto("/");
  const faq = page.getByRole("region", { name: "Ficou alguma dúvida?" });
  const answer = faq.getByText("A trava de presença confere");
  await expect(answer).toBeHidden();
  await faq.getByText("E se alguém tirar foto do QR Code e chamar de casa?").click();
  await expect(answer).toBeVisible();
});

test("a aba do navegador mostra o ícone do OhChefe", async ({ request }) => {
  const icon = await request.get("/favicon.ico");
  expect(icon.ok()).toBe(true);
  expect((await request.get("/apple-icon.png")).ok()).toBe(true);
});

test("depois de usar os links das seções, voltar do cadastro mostra a página inicial", async ({ page }) => {
  // No computador, onde os links das seções aparecem no topo.
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.goto("/");
  await page.getByRole("navigation", { name: "Seções" }).getByRole("link", { name: "Perguntas" }).click();
  await expect(page).toHaveURL(/#perguntas$/);
  await expectOnScreen(page.getByRole("heading", { name: "Ficou alguma dúvida?" }));
  // Um segundo link de seção, já com uma âncora no endereço, troca a âncora (sem acumular).
  await page.getByRole("navigation", { name: "Seções" }).getByRole("link", { name: "Planos" }).click();
  await expect(page).toHaveURL(/\/#planos$/);
  await expectOnScreen(page.getByRole("heading", { name: "Comece grátis. Escolha depois." }));
  await page.getByRole("navigation", { name: "Seções" }).getByRole("link", { name: "Perguntas" }).click();
  await expect(page).toHaveURL(/\/#perguntas$/);
  await page.getByRole("banner").getByRole("link", { name: "Testar grátis" }).click();
  await expect(page).toHaveURL(/\/cadastro$/);

  await page.goBack();
  await expect(page).toHaveURL(/\/#perguntas$/);
  await expect(page.getByRole("heading", { level: 1 })).toContainText("Ô, chefe!");
});

test("o logo leva à página inicial, da própria página e das telas de acesso", async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.goto("/#perguntas");
  // Com a página já carregada (o React no comando): é aí que o roteador do Next decide o clique.
  await page.waitForFunction(() =>
    Object.keys(document.querySelector("header a")!).some((k) => k.startsWith("__react")),
  );
  // Aberta já numa âncora: o link de outra seção troca a âncora, sem acumular (/#perguntas#planos).
  await page.getByRole("navigation", { name: "Seções" }).getByRole("link", { name: "Planos" }).click();
  await expect(page).toHaveURL(/\/#planos$/);
  await expectOnScreen(page.getByRole("heading", { name: "Comece grátis. Escolha depois." }));
  // E o logo volta ao topo, com o endereço limpo.
  await page.getByRole("banner").getByRole("link", { name: "OhChefe, início" }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect.poll(() => page.evaluate(() => window.scrollY)).toBe(0);

  for (const path of ["/cadastro", "/entrar", "/esqueci-a-senha"]) {
    await page.goto(path);
    await page.getByRole("link", { name: "OhChefe, início" }).click();
    await expect(page).toHaveURL(/\/$/);
    await expect(page.getByRole("heading", { level: 1 })).toContainText("Ô, chefe!");
  }
});
