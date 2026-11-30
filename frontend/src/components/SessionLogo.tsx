import { Suspense } from "react";
import { Logo } from "@/components/Logo";
import { currentSession } from "@/lib/session";
import { PANEL_HREF, profileHref } from "@/lib/viewer-state";

// Quem está logado vai do logo para o próprio perfil (ou o painel, sem endereço). A sessão é um
// buraco dinâmico: o HTML em cache guarda o logo apontando para "/".

async function HomeLogo({ id }: { id?: string }) {
  const session = await currentSession();
  const href = session ? (session.slug ? profileHref(session.slug) : PANEL_HREF) : "/";
  return <Logo href={href} id={id} />;
}

export function SessionLogo({ id }: { id?: string }) {
  return (
    <Suspense fallback={<Logo href="/" id={id} />}>
      <HomeLogo id={id} />
    </Suspense>
  );
}
