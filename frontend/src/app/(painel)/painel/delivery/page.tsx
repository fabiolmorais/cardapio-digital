import type { Metadata } from "next";
import { AdminShell } from "@/features/admin/admin-shell";
import { DeliveryBoard } from "@/features/delivery/delivery-board";
import { messages } from "@/messages/pt-BR";

export const metadata: Metadata = {
  title: `${messages.panel.delivery.title} · ${messages.app.name}`,
};

/** O painel Delivery (RF46, ADR 0016): aceitar, recusar e entregar os pedidos do link. */
export default function DeliveryBoardPage() {
  return (
    <AdminShell>
      <DeliveryBoard />
    </AdminShell>
  );
}
