"use client";

import Link from "next/link";
import { useCart } from "@/features/table/cart";
import { formatCents } from "@/lib/format";
import { deliveryPage } from "@/messages/delivery.pt-BR";
import { bagKey } from "./storefront-api";

const t = deliveryPage.bagBar;

/** "Ver sacola · 3 itens · R$ 161,70": aparece embaixo do cardápio quando a sacola tem algo. */
export function BagBar({ slug }: { slug: string }) {
  const { count, totalCents } = useCart(bagKey(slug));
  if (count === 0) return null;
  return (
    <Link
      href={`/d/${slug}/sacola`}
      className="mx-auto flex h-15 w-full max-w-md items-center gap-3 rounded-[18px] bg-(--brand) pr-4 pl-2.5 font-semibold text-white shadow-[0_14px_30px_rgba(0,0,0,.4)] focus-visible:ring-3 focus-visible:ring-(--brand-text) focus-visible:ring-offset-2 focus-visible:ring-offset-(--mesa-bg) focus-visible:outline-none"
    >
      <span className="flex size-10 shrink-0 items-center justify-center rounded-xl bg-black/20 font-bold">
        <span className="sr-only">{t.items(count)}</span>
        <span aria-hidden>{count}</span>
      </span>
      <span className="flex-1">{t.see}</span>
      <span className="text-lg">{formatCents(totalCents)}</span>
    </Link>
  );
}
