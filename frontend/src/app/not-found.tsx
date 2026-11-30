import type { Metadata } from "next";
import { NotFoundScreen } from "@/components/NotFoundScreen";

export const metadata: Metadata = { title: "Página não encontrada · meuquarto" };

export default function NotFound() {
  return <NotFoundScreen kind="route" />;
}
