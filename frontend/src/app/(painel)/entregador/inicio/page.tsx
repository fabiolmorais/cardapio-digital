import type { Metadata } from "next";
import { CourierHome } from "@/features/courier/courier-home";
import { messages } from "@/messages/pt-BR";

export const metadata: Metadata = {
  title: `${messages.courier.title} · ${messages.app.name}`,
};

export default function CourierHomePage() {
  return <CourierHome />;
}
