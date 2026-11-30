import Link from "next/link";
import { Suspense } from "react";
import { currentSession } from "@/lib/session";
import { HIGHLIGHTS_HREF, PANEL_HREF, profileHref, viewerState } from "@/lib/viewer-state";

// Chamadas para ação que dependem da sessão. As páginas são pré-renderizadas: cada uma fica em
// <Suspense> e o HTML em cache só guarda o placeholder, nunca um botão que depende de quem olha.

export type OwnerSlug = string | Promise<string> | undefined;

/** Fallback do Suspense: botão invisível e inerte do mesmo tamanho, para o layout não mexer. */
export function ActionsPlaceholder({ size = "sm" }: { size?: "sm" | "md" }) {
  return (
    <span
      className={size === "sm" ? "mq-btn mq-btn--ghost mq-btn--sm" : "mq-btn mq-btn--ghost"}
      aria-hidden="true"
      style={{ visibility: "hidden", minWidth: "8ch" }}
    >
      &nbsp;
    </span>
  );
}

async function TopBarButtons({ ownerSlug }: { ownerSlug: OwnerSlug }) {
  const [session, slug] = await Promise.all([currentSession(), ownerSlug]);
  const state = viewerState(slug, session);
  if (state === "visitor") {
    return (
      <>
        <Link href="/entrar" prefetch={false} className="mq-btn mq-btn--ghost mq-btn--sm">
          Entrar
        </Link>
        <Link href="/cadastro" prefetch={false} className="mq-btn mq-btn--primary mq-btn--sm">
          Crie o seu
        </Link>
      </>
    );
  }
  if (state === "own") {
    return (
      <>
        <Link href={HIGHLIGHTS_HREF} prefetch={false} className="mq-btn mq-btn--ghost mq-btn--sm">
          Destaques
        </Link>
        <Link href={PANEL_HREF} prefetch={false} className="mq-btn mq-btn--primary mq-btn--sm">
          Editar perfil
        </Link>
      </>
    );
  }
  return (
    <>
      {session?.slug ? (
        <Link
          href={profileHref(session.slug)}
          prefetch={false}
          className="mq-btn mq-btn--ghost mq-btn--sm"
        >
          Meu perfil
        </Link>
      ) : null}
      <Link href={PANEL_HREF} prefetch={false} className="mq-btn mq-btn--primary mq-btn--sm">
        Painel
      </Link>
    </>
  );
}

export function SessionActions({ ownerSlug }: { ownerSlug?: OwnerSlug }) {
  return (
    <nav className="actions" aria-label="Conta">
      <Suspense fallback={<ActionsPlaceholder />}>
        <TopBarButtons ownerSlug={ownerSlug} />
      </Suspense>
    </nav>
  );
}

async function HeroButtons() {
  const session = await currentSession();
  if (!session) {
    return (
      <Link href="/cadastro" prefetch={false} className="mq-btn mq-btn--primary">
        Crie o seu
      </Link>
    );
  }
  return (
    <>
      <Link href={PANEL_HREF} prefetch={false} className="mq-btn mq-btn--primary">
        Ir para o painel
      </Link>
      {session.slug ? (
        <Link
          href={profileHref(session.slug)}
          prefetch={false}
          className="mq-btn mq-btn--secondary"
        >
          Meu perfil
        </Link>
      ) : null}
    </>
  );
}

export function HeroSessionActions() {
  return (
    <div className="actions">
      <Suspense fallback={<ActionsPlaceholder size="md" />}>
        <HeroButtons />
      </Suspense>
    </div>
  );
}

async function NotFoundButtons({ primary }: { primary: "claim" | "home" }) {
  const session = await currentSession();
  if (session) {
    return (
      <Link href={PANEL_HREF} prefetch={false} className="mq-btn mq-btn--secondary">
        Ir para o painel
      </Link>
    );
  }
  return (
    <Link
      href="/cadastro"
      prefetch={false}
      className={`mq-btn ${primary === "claim" ? "mq-btn--primary" : "mq-btn--secondary"}`}
    >
      {primary === "claim" ? "Usar esse endereço" : "Crie o seu"}
    </Link>
  );
}

export function NotFoundSessionAction({ primary }: { primary: "claim" | "home" }) {
  return (
    <Suspense fallback={<ActionsPlaceholder size="md" />}>
      <NotFoundButtons primary={primary} />
    </Suspense>
  );
}
