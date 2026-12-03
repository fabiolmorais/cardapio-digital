import type { Metadata } from "next";
import { connection } from "next/server";
import { Suspense } from "react";
import { OrderTracker } from "@/features/storefront/order-tracker";
import { getDeliveryOrder } from "@/features/storefront/storefront-data";
import { StorefrontShell } from "@/features/storefront/storefront-shell";
import { messages } from "@/messages/pt-BR";

const t = messages.deliveryPage;

export const metadata: Metadata = {
  title: `${t.order.pageTitle} · ${messages.app.name}`,
  robots: { index: false, follow: false },
};

/** A página pública do pedido (ADR 0016, /p/{token}): quem tem o link acompanha o pedido. */
export default function DeliveryOrderPage({ params }: PageProps<"/p/[token]">) {
  return (
    <Suspense fallback={<p className="p-6 text-muted-foreground">{t.loading}</p>}>
      <Order params={params} />
    </Suspense>
  );
}

async function Order({ params }: Pick<PageProps<"/p/[token]">, "params">) {
  await connection();
  const { token } = await params;
  const order = await getDeliveryOrder(token);
  if (!order) {
    return (
      <p role="alert" className="p-6 text-muted-foreground">
        {t.error}
      </p>
    );
  }
  return (
    <StorefrontShell theme={order.theme} primary={order.primary} accent={order.accent}>
      <OrderTracker token={token} initial={order} />
    </StorefrontShell>
  );
}
