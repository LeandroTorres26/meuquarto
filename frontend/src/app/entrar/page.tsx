import type { Metadata } from "next";
import { SignInArt } from "@/components/AuthArt";
import { AuthLayout } from "@/components/AuthLayout";
import { LoginForm } from "@/components/LoginForm";

export const metadata: Metadata = { title: "Entrar no meuquarto" };

// O proxy.ts redireciona para /painel quem já está logado.
export default function SignInPage() {
  return (
    <AuthLayout
      action={{ href: "/cadastro", label: "Crie o seu" }}
      note="a parede te esperando"
      art={<SignInArt />}
    >
      <LoginForm />
    </AuthLayout>
  );
}
