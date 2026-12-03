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

/** "Quem vai pedir?": o nome, o celular e o WhatsApp (ou o código). Confirmado, volta para a sacola. */
export default function StorefrontPhonePage({ params }: PageProps<"/d/[slug]/entrar">) {
  return (
    <Suspense fallback={<p className="p-6 text-muted-foreground">{t.loading}</p>}>
      <Phone params={params} />
    </Suspense>
  );
}

async function Phone({ params }: Pick<PageProps<"/d/[slug]/entrar">, "params">) {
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
      <PhoneStep slug={slug} next={`/d/${slug}/sacola`} whatsapp={store.whatsapp} />
    </StorefrontShell>
  );
}
