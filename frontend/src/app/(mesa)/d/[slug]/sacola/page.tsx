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

/** "Sua sacola": os itens, entrega ou retirada, o pagamento e o envio. */
export default function StorefrontBagPage({ params, searchParams }: PageProps<"/d/[slug]/sacola">) {
  return (
    <Suspense fallback={<p className="p-6 text-muted-foreground">{t.loading}</p>}>
      <Bag params={params} searchParams={searchParams} />
    </Suspense>
  );
}

/** O endereço que a tela de endereços acabou de salvar (?endereco=), só se tiver a cara de um id. */
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

async function Bag({ params, searchParams }: PageProps<"/d/[slug]/sacola">) {
  await connection();
  const { slug } = await params;
  const { endereco } = await searchParams;
  const addressId = typeof endereco === "string" && UUID.test(endereco) ? endereco : null;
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
      <BagView slug={slug} storefront={store} addressId={addressId} />
    </StorefrontShell>
  );
}
