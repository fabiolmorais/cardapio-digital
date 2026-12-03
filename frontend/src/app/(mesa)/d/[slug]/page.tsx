import { Clock, MapPin } from "lucide-react";
import type { Metadata } from "next";
import { connection } from "next/server";
import { Suspense } from "react";
import { BagBar } from "@/features/storefront/bag-bar";
import { CustomerGreeting } from "@/features/storefront/customer-greeting";
import { getStorefront } from "@/features/storefront/storefront-data";
import { StorefrontMenu } from "@/features/storefront/storefront-menu";
import { StorefrontShell } from "@/features/storefront/storefront-shell";
import { MesaNotice } from "@/features/table/mesa-notice";
import { messages } from "@/messages/pt-BR";

const t = messages.deliveryPage;

export const metadata: Metadata = {
  title: `${t.menuTitle} · ${messages.app.name}`,
  robots: { index: false, follow: false },
};

/** O link do delivery do restaurante (ADR 0016): o cardápio para retirar, renderizado no servidor. */
export default function StorefrontPage({ params }: PageProps<"/d/[slug]">) {
  return (
    <Suspense fallback={<p className="p-6 text-muted-foreground">{t.loading}</p>}>
      <Storefront params={params} />
    </Suspense>
  );
}

async function Storefront({ params }: Pick<PageProps<"/d/[slug]">, "params">) {
  await connection();
  const { slug } = await params;
  const store = await getStorefront(slug);
  if (!store) {
    return (
      <p role="alert" className="p-6 text-muted-foreground">
        {t.error}
      </p>
    );
  }
  const brand = store.brand;
  return (
    <StorefrontShell
      theme={brand.theme}
      primary={brand.primary}
      accent={brand.accent}
      bottom={store.open ? <BagBar slug={slug} /> : undefined}
    >
      <header className="flex flex-col gap-2">
        <span className="text-sm text-(--mesa-muted)">
          {store.establishmentName} · {t.pickup}
        </span>
        <h1 className="text-3xl font-bold tracking-tight">{t.menuTitle}</h1>
        <CustomerGreeting slug={slug} />
      </header>
      <section className="flex flex-col gap-2 rounded-3xl border border-(--mesa-stroke) bg-(--mesa-glass) p-4.5 text-sm">
        <p className="flex items-center gap-2 font-semibold">
          <Clock aria-hidden className="size-4 text-(--brand-text)" />
          {store.open && store.closesAt ? t.openUntil(store.closesAt) : t.closed}
          {store.open && <span className="font-normal text-(--mesa-muted)">· {t.prep(store.prepMinutes)}</span>}
        </p>
        <p className="flex items-start gap-2 text-(--mesa-muted)">
          <MapPin aria-hidden className="mt-0.5 size-4 shrink-0 text-(--brand-text)" />
          {t.pickupAt(store.pickupAddress)}
        </p>
      </section>
      {!store.open && <MesaNotice tone="warning">{t.closedText}</MesaNotice>}
      <StorefrontMenu slug={slug} menu={store.menu} onlyInHouse={store.onlyInHouse} open={store.open} />
    </StorefrontShell>
  );
}
