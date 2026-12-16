import type { ReactNode } from "react";
import type { Schemas } from "@/lib/api/client";
import { messages } from "@/messages/pt-BR";
import { PlanCard } from "./plan-card";

type Plan = Schemas["Plan"];
type Shape = Pick<Plan, "maxTables" | "maxUsers" | "maxSectors" | "historyDays" | "support"> & { priced?: boolean };

/**
 * Formatos dos cartões só para a espera (não são os planos de verdade, que vêm da API): um com
 * cada combinação de linhas e de preço, para a seção já ocupar quase a altura final.
 */
const SHAPES: Shape[] = [
  { maxTables: 20, maxUsers: 5, maxSectors: 1, historyDays: 90, support: "EMAIL" },
  { maxTables: 50, maxUsers: null, maxSectors: 3, historyDays: 365, support: "WHATSAPP" },
  { maxTables: 100, maxUsers: null, maxSectors: null, historyDays: null, support: "PRIORITY_WHATSAPP" },
  { maxTables: null, maxUsers: null, maxSectors: null, historyDays: null, support: "DEDICATED_MANAGER", priced: false },
];

const PLACEHOLDERS: Plan[] = SHAPES.map(({ priced = true, ...limits }, index) => ({
  id: `espera-${index}`,
  code: `espera-${index}`,
  name: messages.home.plansLoading,
  monthlyPriceCents: priced ? 11990 : null,
  annualPriceCents: priced ? 119900 : null,
  features: [],
  ...limits,
}));

/**
 * O que aparece enquanto os planos chegam do servidor: cartões em branco com a mesma altura dos
 * de verdade. Com só uma linha de "carregando", a seção crescia mais de 1.000 px quando os planos
 * chegavam, e quem já tinha ido para "Perguntas" pelo menu ia parar no lugar errado.
 */
export function PlanListFallback({ heading }: { heading: ReactNode }) {
  return (
    <>
      <div className="mb-10">{heading}</div>
      <p role="status" className="sr-only">
        {messages.home.plansLoading}
      </p>
      <ul aria-hidden className="grid grid-cols-[repeat(auto-fit,minmax(250px,1fr))] items-stretch gap-4">
        {PLACEHOLDERS.map((plan) => (
          <li key={plan.id} className="animate-pulse rounded-3xl bg-muted">
            <div className="invisible h-full">
              <PlanCard plan={plan} annual={false} />
            </div>
          </li>
        ))}
      </ul>
    </>
  );
}
