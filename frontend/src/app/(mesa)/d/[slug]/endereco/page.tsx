import type { Metadata } from "next";
import { connection } from "next/server";
import { Suspense } from "react";
import { AddressView } from "@/features/storefront/address-view";
import { getStorefront } from "@/features/storefront/storefront-data";
import { StorefrontShell } from "@/features/storefront/storefront-shell";
import { messages } from "@/messages/pt-BR";

const t = messages.deliveryPage;

export const metadata: Metadata = {
  title: `${t.address.pageTitle} · ${messages.app.name}`,
  robots: { index: false, follow: false },
};

/** "Onde entregar?": os endereços salvos, com a taxa, e o novo endereço com o pino no mapa. */
export default function StorefrontAddressPage({ params, searchParams }: PageProps<"/d/[slug]/endereco">) {
  return (
    <Suspense fallback={<p className="p-6 text-muted-foreground">{t.loading}</p>}>
      <Address params={params} searchParams={searchParams} />
    </Suspense>
  );
}

async function Address({ params, searchParams }: PageProps<"/d/[slug]/endereco">) {
  await connection();
  const { slug } = await params;
  // Vindo da sacola (?depois=sacola), o endereço confirmado volta para ela já escolhido.
  const backToBag = (await searchParams).depois === "sacola";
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
      <AddressView slug={slug} storefront={store} backToBag={backToBag} />
    </StorefrontShell>
  );
}
