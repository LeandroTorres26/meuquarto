import type { Metadata } from "next";
import { NotFoundScreen } from "@/components/NotFoundScreen";

export const metadata: Metadata = { title: "Página não encontrada · meuquarto" };

// Segmento que não é uma das sete categorias.
export default function CategoryNotFound() {
  return <NotFoundScreen kind="route" />;
}
