import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { Suspense } from "react";
import { LoadingState } from "@/components/LoadingState";
import { PanelBackLink } from "@/components/PanelBackLink";
import { SessionLogo } from "@/components/SessionLogo";
import { PanelNav } from "@/components/PanelNav";
import { ProfileEditorScreen } from "@/components/profile/ProfileEditorScreen";
import { fetchOwnProfile } from "@/lib/collection-server";
import { previewItems } from "@/lib/profile-view";
import { getPublicProfile } from "@/lib/public-profile";
import { getSession } from "@/lib/session";

export const metadata: Metadata = { title: "Seu perfil, painel do meuquarto" };

async function Perfil() {
  const session = await getSession();
  if (!session) redirect("/entrar");
  const [profile, publicProfile] = await Promise.all([
    fetchOwnProfile(),
    session.slug ? getPublicProfile(session.slug) : null,
  ]);
  // A prévia do tema usa as obras que o perfil público mostra; sem elas, os exemplos.
  const preview = publicProfile?.kind === "ok" ? previewItems(publicProfile.profile, 3) : [];

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Seu perfil</h1>
        <p className="t-body muted">
          O que aparece no topo de meuquarto.com.br/{profile?.slug ?? session.slug}.
        </p>
      </div>
      {profile ? (
        <ProfileEditorScreen initial={profile} previewItems={preview} />
      ) : (
        <p className="t-sm" role="alert">
          Não foi possível carregar seu perfil agora (o servidor pode estar reiniciando).{" "}
          <Link href="/painel">Tentar de novo</Link>
        </p>
      )}
    </>
  );
}

export default function PerfilPage() {
  return (
    <div className="page">
      <header className="topbar">
        <div className="wrap topbar__in">
          <SessionLogo />
        </div>
      </header>
      <div className="wrap pshell">
        <PanelNav current="Perfil" />
        <main className="pmain">
          <PanelBackLink />
          <Suspense fallback={<LoadingState />}>
            <Perfil />
          </Suspense>
        </main>
      </div>
    </div>
  );
}
