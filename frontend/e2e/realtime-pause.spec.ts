import { expect, test, type APIRequestContext, type Page } from "@playwright/test";
import { API_URL, apiLogin, createAccount, loginThroughForm } from "./support/account";

test.describe.configure({ timeout: 60_000 });

/** Um restaurante com a mesa 04, com a presença pela rede local. */
async function restaurant(request: APIRequestContext) {
  const { email } = await createAccount(request);
  const headers = { Authorization: `Bearer ${await apiLogin(request, email)}` };
  const post = async (path: string, data: object) =>
    (await request.post(`${API_URL}${path}`, { headers, data })).json();
  await request.put(`${API_URL}/api/v1/presence-rule`, { headers, data: { networks: ["127.0.0.1", "::1"] } });
  const sector = await post("/api/v1/sectors", { name: "Salão principal" });
  const table = await post("/api/v1/tables", { label: "04", sectorId: sector.id });
  return { qr: table.publicToken as string, email };
}

/** Esconde ou mostra a página, como trocar de app ou apagar a tela. */
async function setVisibility(page: Page, state: "hidden" | "visible") {
  await page.evaluate((value) => {
    Object.defineProperty(document, "visibilityState", { value, configurable: true });
    document.dispatchEvent(new Event("visibilitychange"));
  }, state);
}

test("a mesa escondida por 2 min solta o tempo real e conecta de novo ao voltar", async ({ page, request }) => {
  const { qr } = await restaurant(request);
  // Guarda cada canal aberto, para ver quando ele fecha.
  await page.addInitScript(() => {
    const Native = window.EventSource;
    const opened: EventSource[] = [];
    (window as unknown as { channels: EventSource[] }).channels = opened;
    window.EventSource = class extends Native {
      constructor(url: string | URL, init?: EventSourceInit) {
        super(url, init);
        opened.push(this);
      }
    } as typeof EventSource;
  });
  await page.clock.install();
  await page.goto(`/m/${qr}`);
  await expect(page.getByText("No salão")).toBeVisible();

  const openChannels = () =>
    page.evaluate(
      () =>
        (window as unknown as { channels: EventSource[] }).channels.filter(
          (source) => source.readyState !== EventSource.CLOSED,
        ).length,
    );
  await expect.poll(openChannels).toBe(1);

  // Escondida por menos de 2 min, continua ligada.
  await setVisibility(page, "hidden");
  await page.clock.fastForward("01:30");
  expect(await openChannels()).toBe(1);

  await page.clock.fastForward("00:40");
  await expect.poll(openChannels).toBe(0);

  await setVisibility(page, "visible");
  await expect.poll(openChannels).toBe(1);
});

test("o painel no celular escondido por 2 min solta o tempo real e conecta de novo ao voltar", async ({
  page,
  request,
}) => {
  const { email } = await restaurant(request);
  const isEvents = (url: string) => new URL(url).pathname === "/api/v1/events";
  // O painel abre o tempo real logo depois do login: a espera começa antes.
  const connected = page.waitForRequest((r) => isEvents(r.url()));
  await page.clock.install();
  await loginThroughForm(page, email);
  await connected;

  await setVisibility(page, "hidden");
  const dropped = page.waitForEvent("requestfailed", (r) => isEvents(r.url()));
  await page.clock.fastForward("02:10");
  await dropped;

  const reconnected = page.waitForRequest((r) => isEvents(r.url()));
  await setVisibility(page, "visible");
  await reconnected;
});

test("o painel no computador segue ligado em segundo plano (alerta sonoro e impressão)", async ({
  browser,
  request,
}) => {
  const { email } = await restaurant(request);
  const context = await browser.newContext({
    hasTouch: false,
    isMobile: false,
    viewport: { width: 1280, height: 800 },
  });
  const page = await context.newPage();
  try {
    const isEvents = (url: string) => new URL(url).pathname === "/api/v1/events";
    const connected = page.waitForRequest((r) => isEvents(r.url()));
    await page.clock.install();
    await loginThroughForm(page, email);
    await connected;

    let dropped = false;
    page.on("requestfailed", (r) => {
      if (isEvents(r.url())) dropped = true;
    });
    await setVisibility(page, "hidden");
    await page.clock.fastForward("30:00");
    // Tempo de verdade para uma queda (se houvesse) chegar ao teste.
    await page.waitForTimeout(500);
    expect(dropped).toBe(false);
  } finally {
    await context.close();
  }
});
