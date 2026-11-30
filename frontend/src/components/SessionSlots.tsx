import { Link2 } from "lucide-react";
import Link from "next/link";
import { Suspense, type ReactNode } from "react";
import { ActionsPlaceholder, type OwnerSlug } from "@/components/SessionActions";
import { currentSession } from "@/lib/session";
import { ACCOUNTS_HREF, HIGHLIGHTS_HREF, viewerState, type ViewerState } from "@/lib/viewer-state";

// Peças pequenas que dependem da sessão, cada uma um buraco dinâmico dentro de <Suspense>.

async function WhenViewer({
  ownerSlug,
  states,
  children,
}: {
  ownerSlug: OwnerSlug;
  states: readonly ViewerState[];
  children: ReactNode;
}) {
  const [session, slug] = await Promise.all([currentSession(), ownerSlug]);
  return states.includes(viewerState(slug, session)) ? <>{children}</> : null;
}

export function ForVisitors({
  ownerSlug,
  fallback,
  children,
}: {
  ownerSlug?: OwnerSlug;
  fallback: ReactNode;
  children: ReactNode;
}) {
  return (
    <Suspense fallback={fallback}>
      <WhenViewer ownerSlug={ownerSlug} states={["visitor"]}>
        {children}
      </WhenViewer>
    </Suspense>
  );
}

export function ForOwner({ ownerSlug, children }: { ownerSlug: OwnerSlug; children: ReactNode }) {
  return (
    <Suspense fallback={null}>
      <WhenViewer ownerSlug={ownerSlug} states={["own"]}>
        {children}
      </WhenViewer>
    </Suspense>
  );
}

export function FooterInvite({ ownerSlug }: { ownerSlug?: OwnerSlug }) {
  return (
    <ForVisitors
      ownerSlug={ownerSlug}
      fallback={
        <span aria-hidden="true" style={{ display: "inline-block", minWidth: "7ch" }}>
          &nbsp;
        </span>
      }
    >
      <Link href="/cadastro" prefetch={false}>
        Crie o seu
      </Link>
    </ForVisitors>
  );
}

/** Sem botão para o dono: a sala já tem o próprio compartilhar. Elemento de servidor passado à cena do cliente. */
export function RoomInvite({ ownerSlug }: { ownerSlug: OwnerSlug }) {
  return (
    <ForVisitors ownerSlug={ownerSlug} fallback={<ActionsPlaceholder size="md" />}>
      <Link
        href="/cadastro"
        prefetch={false}
        className="mq-btn mq-btn--primary self-start room-cta"
      >
        Crie o seu quarto
      </Link>
    </ForVisitors>
  );
}

export function OwnerHighlightsLink({ ownerSlug }: { ownerSlug: OwnerSlug }) {
  return (
    <ForOwner ownerSlug={ownerSlug}>
      <p className="t-sm">
        <Link href={HIGHLIGHTS_HREF}>Escolher destaques no painel</Link>
      </p>
    </ForOwner>
  );
}

export function OwnerPlatformsInvite({ ownerSlug }: { ownerSlug: OwnerSlug }) {
  return (
    <ForOwner ownerSlug={ownerSlug}>
      <ul className="mq-profile__links">
        <li>
          <Link href={ACCOUNTS_HREF} prefetch={false} className="mq-link">
            <Link2 className="mq-icon" aria-hidden="true" />
            Vincule seus perfis
          </Link>
        </li>
      </ul>
    </ForOwner>
  );
}
