import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { Suspense, type ReactNode } from "react";
import { LoadingState } from "@/components/LoadingState";
import { PanelBackLink } from "@/components/PanelBackLink";
import { SessionLogo } from "@/components/SessionLogo";
import { AgoraScreen } from "@/components/now/AgoraScreen";
import { PanelNav } from "@/components/PanelNav";
import { fetchNow } from "@/lib/collection-server";
import { getSession } from "@/lib/session";

export const metadata: Metadata = { title: "Agora, painel do meuquarto" };

async function Agora() {
  const session = await getSession();
  if (!session) redirect("/entrar");
  const entries = await fetchNow();

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Agora</h1>
        <p className="t-body muted measure">
          Um item por categoria no topo do seu perfil. Deixe no automático, escolha você mesmo ou
          esconda.
        </p>
      </div>
      <AgoraScreen initial={entries} />
    </>
  );
}

export default function AgoraPage() {
  return (
    <AgoraShell>
      <Suspense fallback={<LoadingState />}>
        <Agora />
      </Suspense>
    </AgoraShell>
  );
}

// A casca é estática; "Ver meu perfil" precisa do slug, então é uma pequena ilha dinâmica.
function AgoraShell({ children }: { children: ReactNode }) {
  return (
    <div className="page">
      <header className="topbar">
        <div className="wrap topbar__in">
          <SessionLogo />
        </div>
      </header>
      <div className="wrap pshell">
        <PanelNav current="Agora" />
        <main className="pmain">
          <PanelBackLink />
          {children}
        </main>
      </div>
    </div>
  );
}
