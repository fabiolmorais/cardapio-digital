"use client";

import { Plus } from "lucide-react";
import { useId, useMemo, useState } from "react";
import { cn } from "cn";
import { groupsById } from "@/features/table/choices";
import { MenuItemCard } from "@/features/table/menu-item";
import { ProductSheet } from "@/features/table/product-sheet";
import type { MenuItem, PublicMenu } from "@/features/table/table-data";
import { deliveryPage } from "@/messages/delivery.pt-BR";
import { tablePage } from "@/messages/table.pt-BR";
import { bagKey } from "./storefront-api";

const chip =
  "flex h-10 shrink-0 items-center rounded-full border border-(--brand-text)/30 bg-(--brand)/15 px-4 text-sm font-semibold focus-visible:ring-3 focus-visible:ring-(--brand-text) focus-visible:outline-none";

/**
 * O cardápio do link do delivery (desenho "Delivery · Cardápio"): as categorias numa faixa, os pratos
 * com o "Adicionar" (que põe na sacola deste restaurante) e, nos que não vão no delivery, "Só no salão".
 * Fechado, o cardápio continua como vitrine: o prato abre só para ver.
 */
export function StorefrontMenu({
  slug,
  menu,
  onlyInHouse,
  open,
}: {
  slug: string;
  menu: PublicMenu;
  onlyInHouse: string[];
  open: boolean;
}) {
  const [opened, setOpened] = useState<MenuItem | null>(null);
  const headingId = useId();
  const groups = useMemo(() => groupsById(menu.optionGroups, menu.optionMedia), [menu.optionGroups, menu.optionMedia]);
  const inHouse = useMemo(() => new Set(onlyInHouse), [onlyInHouse]);
  const categories = menu.categories.filter((c) => c.products.length > 0);
  const canOrder = (item: MenuItem) => open && item.available && !inHouse.has(item.id);

  return (
    <div className="flex flex-col gap-5">
      {categories.length > 1 && (
        <nav
          aria-label={tablePage.categories}
          className="sticky top-0 z-20 -mx-5 flex gap-2 overflow-x-auto bg-(--mesa-bg)/95 px-5 py-2 backdrop-blur [scrollbar-width:none]"
        >
          {categories.map((c) => (
            <a key={c.id} href={`#categoria-${c.id}`} className={chip}>
              {c.name}
            </a>
          ))}
        </nav>
      )}
      {categories.length === 0 && <p className="text-(--mesa-muted)">{tablePage.menu.empty}</p>}
      {categories.map((c) => (
        <section
          key={c.id}
          id={`categoria-${c.id}`}
          aria-labelledby={`${headingId}-${c.id}`}
          className="flex scroll-mt-16 flex-col gap-2.5"
        >
          <h2 id={`${headingId}-${c.id}`} className="pt-1 text-xl font-bold tracking-tight">
            {c.name}
          </h2>
          {c.products.map((item) => (
            <MenuItemCard
              key={item.id}
              item={item}
              onOpen={item.available ? () => setOpened(item) : undefined}
              action={
                inHouse.has(item.id) ? (
                  <span
                    title={deliveryPage.onlyInHouseHint}
                    className="flex h-8 shrink-0 items-center rounded-full border border-(--mesa-stroke) px-3 text-xs font-semibold text-(--mesa-muted)"
                  >
                    {deliveryPage.onlyInHouse}
                  </span>
                ) : (
                  canOrder(item) && (
                    <button
                      type="button"
                      onClick={() => setOpened(item)}
                      aria-label={tablePage.menu.addNamed(item.name)}
                      className={cn(
                        "flex h-10 shrink-0 items-center gap-1 rounded-full bg-(--brand) px-3.5 text-sm font-semibold text-white",
                        "focus-visible:ring-3 focus-visible:ring-(--brand-text) focus-visible:ring-offset-2 focus-visible:ring-offset-(--mesa-bg) focus-visible:outline-none",
                      )}
                    >
                      <Plus aria-hidden className="size-4" />
                      {tablePage.menu.add}
                    </button>
                  )
                )
              }
            />
          ))}
        </section>
      ))}
      <ProductSheet
        token={bagKey(slug)}
        item={opened}
        onClose={() => setOpened(null)}
        canAdd={opened ? canOrder(opened) : false}
        groups={groups}
      />
    </div>
  );
}
