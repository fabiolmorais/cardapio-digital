import type { Metadata } from "next";
import { connection } from "next/server";
import { Suspense } from "react";
import { BagView } from "@/features/storefront/bag-view";
import { getStorefront } from "@/features/storefront/storefront-data";
import { StorefrontShell } from "@/features/storefront/storefront-shell";
import { messages } from "@/messages/pt-BR";

const t = messages.deliveryPage;

export const metadata: Metadata = {
  title: `${t.bag.title} · ${messages.app.name}`,
  robots: { index: false, follow: false },
};

/** "Sua sacola": os itens, a retirada, o pagamento e o envio. */
export default function StorefrontBagPage({ params }: PageProps<"/d/[slug]/sacola">) {
  return (
    <Suspense fallback={<p className="p-6 text-muted-foreground">{t.loading}</p>}>
      <Bag params={params} />
    </Suspense>
  );
}

async function Bag({ params }: Pick<PageProps<"/d/[slug]/sacola">, "params">) {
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
  return (
    <StorefrontShell theme={store.brand.theme} primary={store.brand.primary} accent={store.brand.accent}>
      <BagView slug={slug} storefront={store} />
    </StorefrontShell>
  );
}
