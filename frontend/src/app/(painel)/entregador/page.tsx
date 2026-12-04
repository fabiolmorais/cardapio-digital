import type { Metadata } from "next";
import { CourierEntry } from "@/features/courier/courier-entry";
import { messages } from "@/messages/pt-BR";

export const metadata: Metadata = {
  title: `${messages.courier.title} · ${messages.app.name}`,
};

export default function CourierPage() {
  return <CourierEntry />;
}
