import { Receipt } from "lucide-react";
import { messages } from "@/messages/pt-BR";

const t = messages.deliveryPage.order;

/** Token errado ou inventado: o pedido não existe (sem dizer mais nada). */
export default function DeliveryOrderNotFound() {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-md flex-col justify-center gap-4 px-6 py-10">
      <Receipt aria-hidden className="size-12 text-muted-foreground" />
      <h1 className="text-2xl font-bold tracking-tight">{t.notFoundTitle}</h1>
      <p className="text-muted-foreground">{t.notFoundText}</p>
    </main>
  );
}
