import type { Metadata } from "next";
import { connection } from "next/server";
import { Suspense } from "react";
import { PhoneStep } from "@/features/storefront/phone-step";
import { getStorefront } from "@/features/storefront/storefront-data";
import { StorefrontShell } from "@/features/storefront/storefront-shell";
import { messages } from "@/messages/pt-BR";

const t = messages.deliveryPage;

export const metadata: Metadata = {
  title: `${t.phone.title} · ${messages.app.name}`,
  robots: { index: false, follow: false },
};

/**
 * "Quem vai pedir?": o nome, o celular e o WhatsApp (ou o código). Confirmado, volta para a sacola (ou
 * para o endereço de entrega, se veio de lá).
 */
export default function StorefrontPhonePage({ params, searchParams }: PageProps<"/d/[slug]/entrar">) {
  return (
    <Suspense fallback={<p className="p-6 text-muted-foreground">{t.loading}</p>}>
      <Phone params={params} searchParams={searchParams} />
    </Suspense>
  );
}

async function Phone({ params, searchParams }: Pick<PageProps<"/d/[slug]/entrar">, "params" | "searchParams">) {
  await connection();
  const { slug } = await params;
  // De onde veio: a sacola (o padrão) ou o endereço de entrega (?depois=endereco).
  const back = (await searchParams).depois === "endereco" ? "endereco" : "sacola";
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
      <PhoneStep slug={slug} next={`/d/${slug}/${back}`} whatsapp={store.whatsapp} />
    </StorefrontShell>
  );
}
