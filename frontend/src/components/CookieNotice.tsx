"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import {
  acknowledgeCookieNotice,
  browserStorage,
  shouldShowCookieNotice,
} from "@/lib/cookie-notice";

/** Escondido até o navegador ser consultado: servidor e 1ª renderização iguais, sem flash. */
export function CookieNotice({ returnFocusTo }: { returnFocusTo: string }) {
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    // A decisão depende de estado só do navegador: só pode ser tomada após a hidratação.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setVisible(shouldShowCookieNotice(browserStorage(), window.location.search));
  }, []);

  if (!visible) return null;

  function dismiss() {
    acknowledgeCookieNotice(browserStorage());
    setVisible(false);
    // O botão vai sumir: devolve o foco ao topo em vez de perdê-lo.
    document.getElementById(returnFocusTo)?.focus();
  }

  return (
    <div className="cookie region" role="region" aria-label="Aviso de cookies">
      <p className="t-sm" style={{ color: "var(--ink)" }}>
        Usamos só os cookies necessários para manter você conectado.{" "}
        <Link href="/privacidade" prefetch={false}>
          Saiba mais
        </Link>
      </p>
      <button
        type="button"
        className="mq-btn mq-btn--secondary mq-btn--sm self-start"
        onClick={dismiss}
      >
        Entendi
      </button>
    </div>
  );
}
