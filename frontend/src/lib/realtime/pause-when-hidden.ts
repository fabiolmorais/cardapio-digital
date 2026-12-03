/** O celular do cliente e o da equipe: o aviso com o app fechado é o push, e não o tempo real. */
export const PHONE_PAUSE_AFTER_MS = 2 * 60_000;
/**
 * O computador e a TV: o painel toca o alerta e a estação imprime com a aba atrás de outras
 * janelas, então seguem ligados em segundo plano. Só a aba esquecida (de um dia para o outro) pausa.
 */
export const DESKTOP_PAUSE_AFTER_MS = 12 * 60 * 60_000;

/** Celular ou tablet: a tela de toque é o ponteiro principal. */
export function isTouchDevice(): boolean {
  return typeof window !== "undefined" && window.matchMedia?.("(pointer: coarse)").matches === true;
}

/**
 * Pausa o tempo real de uma tela escondida há mais de `afterMs` (aba em segundo plano, app
 * minimizado, tela apagada) e retoma quando ela volta. Uma conexão aberta mantém o servidor e o
 * banco acordados (o staging nunca dormia por causa de uma aba esquecida), e no celular gasta
 * bateria à toa. Ao retomar, a conexão nova manda o "ready", e as listas buscam tudo de novo.
 *
 * Devolve a função que desliga a vigia.
 */
export function pauseWhenHidden(afterMs: number, onPause: () => void, onResume: () => void): () => void {
  let timer: number | undefined;
  let paused = false;

  function onVisibilityChange() {
    if (document.visibilityState === "hidden") {
      window.clearTimeout(timer);
      timer = window.setTimeout(() => {
        paused = true;
        onPause();
      }, afterMs);
      return;
    }
    window.clearTimeout(timer);
    if (paused) {
      paused = false;
      onResume();
    }
  }

  document.addEventListener("visibilitychange", onVisibilityChange);
  // A aba aberta já em segundo plano não dispara o evento: a contagem começa agora.
  if (document.visibilityState === "hidden") onVisibilityChange();
  return () => {
    window.clearTimeout(timer);
    document.removeEventListener("visibilitychange", onVisibilityChange);
  };
}
