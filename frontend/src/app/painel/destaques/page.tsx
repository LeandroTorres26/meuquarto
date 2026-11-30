import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { Suspense, type ReactNode } from "react";
import { DestaquesScreen } from "@/components/collection/DestaquesScreen";
import { PanelNav } from "@/components/PanelNav";
import { tabFromParam } from "@/lib/collection";
import {
  fetchCollectionPage,
  fetchFavoriteCategories,
  fetchHighlights,
} from "@/lib/collection-server";
import { getSession } from "@/lib/session";
import { LoadingState } from "@/components/LoadingState";
import { PanelBackLink } from "@/components/PanelBackLink";
import { SessionLogo } from "@/components/SessionLogo";

export const metadata: Metadata = { title: "Destaques e coleção, painel do meuquarto" };

async function Destaques({ params }: { params: Promise<{ aba?: string | string[] }> }) {
  const session = await getSession();
  if (!session) redirect("/entrar");
  const tab = tabFromParam((await params).aba);
  const listCategory = tab === "FAVORITES" ? "MOVIE" : tab;

  const [overview, page, favoriteCategories] = await Promise.all([
    fetchHighlights(),
    fetchCollectionPage(listCategory),
    session.slug ? fetchFavoriteCategories(session.slug) : Promise.resolve({}),
  ]);

  return (
    <>
      <div className="page-head">
        <h1 className="t-h1">Destaques</h1>
        <p className="t-body muted measure">
          Sua coleção guarda tudo, sem limite. Os destaques são o que você escolhe dela para a
          parede do perfil.
        </p>
      </div>
      <DestaquesScreen
        initialTab={tab}
        initialOverview={overview}
        initialPage={page}
        initialListCategory={listCategory}
        favoriteCategories={favoriteCategories}
      />
    </>
  );
}

export default function DestaquesPage({
  searchParams,
}: {
  searchParams: Promise<{ aba?: string | string[] }>;
}) {
  return (
    <DestaquesShell>
      <Suspense fallback={<LoadingState />}>
        <Destaques params={searchParams} />
      </Suspense>
    </DestaquesShell>
  );
}

// A casca é estática; "Ver meu perfil" precisa do slug, então é uma pequena ilha dinâmica.
function DestaquesShell({ children }: { children: ReactNode }) {
  return (
    <div className="page">
      <header className="topbar">
        <div className="wrap topbar__in">
          <SessionLogo />
        </div>
      </header>
      <div className="wrap pshell">
        <PanelNav current="Destaques" />
        <main className="pmain">
          <PanelBackLink />
          {children}
        </main>
      </div>
    </div>
  );
}
