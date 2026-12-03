import { Store } from "lucide-react";
import { messages } from "@/messages/pt-BR";

const t = messages.deliveryPage;

/** Link errado, restaurante inexistente ou sem o delivery ligado: a mesma mensagem. */
export default function StorefrontNotFound() {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-md flex-col justify-center gap-4 px-6 py-10">
      <Store aria-hidden className="size-12 text-muted-foreground" />
      <h1 className="text-2xl font-bold tracking-tight">{t.notFoundTitle}</h1>
      <p className="text-muted-foreground">{t.notFoundText}</p>
    </main>
  );
}
