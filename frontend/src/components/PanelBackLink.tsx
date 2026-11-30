import { ArrowLeft } from "lucide-react";
import Link from "next/link";
import { Suspense } from "react";
import { currentSession } from "@/lib/session";
import { profileHref } from "@/lib/viewer-state";

async function BackLink() {
  const session = await currentSession();
  if (!session?.slug) return null;
  return (
    <p className="panel-back">
      <Link className="mq-btn mq-btn--ghost mq-btn--sm" href={profileHref(session.slug)}>
        <ArrowLeft className="icon" aria-hidden="true" />
        Voltar ao meu perfil
      </Link>
    </p>
  );
}

/** Topo de toda tela do painel; sem endereço ainda, não há perfil para voltar. */
export function PanelBackLink() {
  return (
    <Suspense fallback={null}>
      <BackLink />
    </Suspense>
  );
}
