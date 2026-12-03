import type { ReactNode } from "react";
import { tableThemeVars } from "@/lib/table-theme";
import { cn } from "cn";

/**
 * A moldura do link do delivery e da página do pedido: as cores da marca (tema escuro ou claro), como
 * na mesa, mas sem as abas da mesa. `bottom` fica fixo embaixo (a barra da sacola).
 */
export function StorefrontShell({
  theme,
  primary,
  accent,
  bottom,
  children,
}: {
  theme: "DARK" | "LIGHT";
  primary: string;
  accent: string;
  bottom?: ReactNode;
  children: ReactNode;
}) {
  return (
    <div
      style={tableThemeVars(theme, primary, accent)}
      className="relative isolate flex min-h-dvh flex-1 flex-col overflow-x-clip bg-(--mesa-bg) text-(--mesa-fg)"
    >
      <main className={cn("mx-auto flex w-full max-w-md flex-1 flex-col gap-6 px-5 pt-6", bottom ? "pb-32" : "pb-10")}>
        {children}
      </main>
      {bottom && (
        <div className="fixed inset-x-0 bottom-0 z-10 px-4 pb-[max(env(safe-area-inset-bottom),16px)]">{bottom}</div>
      )}
    </div>
  );
}
