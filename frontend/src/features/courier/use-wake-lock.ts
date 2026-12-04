"use client";

import { useEffect } from "react";

/**
 * Mantém a tela acesa enquanto {@code active} (a viagem do entregador). O navegador solta a trava quando
 * a página some (outra aba, tela bloqueada); ao voltar, ela é pedida de novo. Sem suporte, não faz nada.
 */
export function useWakeLock(active: boolean) {
  useEffect(() => {
    if (!active || typeof navigator === "undefined" || !("wakeLock" in navigator)) return;
    let lock: WakeLockSentinel | null = null;
    let stopped = false;
    const acquire = async () => {
      try {
        const next = await navigator.wakeLock.request("screen");
        if (stopped) void next.release();
        else lock = next;
      } catch {
        // Sem permissão ou com a bateria fraca: a viagem segue sem a trava.
      }
    };
    const onVisible = () => {
      if (document.visibilityState === "visible") void acquire();
    };
    void acquire();
    document.addEventListener("visibilitychange", onVisible);
    return () => {
      stopped = true;
      document.removeEventListener("visibilitychange", onVisible);
      void lock?.release();
    };
  }, [active]);
}
