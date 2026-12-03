import type { Metadata } from "next";
import { DeliverySettingsEditor } from "@/features/delivery/delivery-settings-editor";
import { messages } from "@/messages/pt-BR";

export const metadata: Metadata = {
  title: `${messages.deliverySettings.title} · ${messages.app.name}`,
};

export default function DeliverySettingsPage() {
  return <DeliverySettingsEditor />;
}
