import { Check, Minus } from "lucide-react";
import type { Schemas } from "@/lib/api/client";
import { messages } from "@/messages/pt-BR";
import { cn } from "cn";

const t = messages.plans;

type Plan = Schemas["Plan"];
type Feature = Plan["features"][number];

/** Todos os recursos que dependem do plano, na ordem da comparação. */
const GATED_FEATURES = Object.keys(t.features) as Feature[];

export type PlanFeatureRow = { label: string; included: boolean };

/**
 * A lista completa de um plano, igual para todos os planos (mesma ordem, mesmas linhas): os
 * limites, o que todos têm, os recursos que mudam de um plano para outro (com os que faltam
 * marcados) e o histórico e o suporte. Assim, lado a lado, fica claro o que cada um tem a mais.
 */
export function planFeatureRows(plan: Plan): PlanFeatureRow[] {
  return [
    { label: t.tables(plan.maxTables), included: true },
    { label: t.users(plan.maxUsers), included: true },
    { label: t.sectors(plan.maxSectors), included: true },
    ...t.common.map((label) => ({ label, included: true })),
    ...GATED_FEATURES.map((feature) => ({ label: t.features[feature], included: plan.features.includes(feature) })),
    { label: t.history(plan.historyDays), included: true },
    { label: t.support[plan.support], included: true },
  ];
}

/** Os recursos do plano, com ✓ no que tem e — no que não tem (lido como "Não incluído"). */
export function PlanFeatureList({ plan, className }: { plan: Plan; className?: string }) {
  return (
    <ul className={cn("flex flex-col gap-2.5 text-sm", className)}>
      {planFeatureRows(plan).map(({ label, included }) => (
        <li key={label} data-included={included} className={cn("flex gap-2.5", !included && "text-muted-foreground")}>
          {included ? (
            <Check aria-hidden className="mt-0.5 size-4 shrink-0 text-brand-text" strokeWidth={2.6} />
          ) : (
            <Minus aria-hidden className="mt-0.5 size-4 shrink-0" strokeWidth={2.6} />
          )}
          <span>
            {!included && <span className="sr-only">{t.notIncluded} </span>}
            {label}
          </span>
        </li>
      ))}
    </ul>
  );
}
