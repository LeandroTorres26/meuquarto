import type { Metadata } from "next";
import { NotFoundScreen } from "@/components/NotFoundScreen";

export const metadata: Metadata = { title: "Perfil não encontrado · meuquarto" };

// Slug desconhecido, reservado ou malformado: a API responde o mesmo 404 para todos.
export default function ProfileNotFound() {
  return <NotFoundScreen kind="profile" />;
}
