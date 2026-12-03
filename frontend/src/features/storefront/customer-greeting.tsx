"use client";

import { useEffect, useState } from "react";
import { deliveryPage } from "@/messages/delivery.pt-BR";
import { currentCustomer, forgetCustomer, type DeliveryCustomer } from "./storefront-api";

const t = deliveryPage;

/**
 * "Olá, João · Não é você?": quem está identificado neste celular. Tocar em "Não é você?" esquece o
 * celular (o próximo pedido pede o código de novo). Sem ninguém identificado, não mostra nada.
 */
export function CustomerGreeting({ slug }: { slug: string }) {
  const [customer, setCustomer] = useState<DeliveryCustomer | null>(null);
  const [leaving, setLeaving] = useState(false);

  useEffect(() => {
    let cancelled = false;
    currentCustomer(slug).then((c) => {
      if (!cancelled) setCustomer(c);
    });
    return () => {
      cancelled = true;
    };
  }, [slug]);

  if (!customer?.identified || !customer.name) return null;

  async function forget() {
    setLeaving(true);
    await forgetCustomer(slug);
    setCustomer(null);
    setLeaving(false);
  }

  return (
    <p className="flex flex-wrap items-baseline gap-x-2 text-sm text-(--mesa-muted)">
      <span className="font-semibold text-(--mesa-fg)">{t.greeting(customer.name)}</span>
      <button
        type="button"
        onClick={forget}
        disabled={leaving}
        className="rounded font-semibold text-(--brand-text) underline-offset-2 hover:underline focus-visible:ring-3 focus-visible:ring-(--brand) focus-visible:outline-none"
      >
        {leaving ? t.forgetting : t.notYou}
      </button>
    </p>
  );
}
