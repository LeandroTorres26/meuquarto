"use client";

import { LogOut } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { logOut } from "@/lib/api-client";
import { forgetTheme } from "@/lib/theme";

/** POST com CSRF, depois volta ao login e faz refresh para não guardar página logada. */
export function LogoutButton() {
  const router = useRouter();
  const [sending, setSending] = useState(false);
  const [failed, setFailed] = useState(false);

  async function onClick() {
    setSending(true);
    setFailed(false);
    try {
      await logOut();
      forgetTheme();
      router.replace("/entrar");
      router.refresh();
    } catch {
      setFailed(true);
      setSending(false);
    }
  }

  return (
    <div className="stack">
      <button
        type="button"
        className="mq-btn mq-btn--secondary"
        onClick={onClick}
        disabled={sending}
      >
        <LogOut className="icon" aria-hidden="true" />
        Sair
      </button>
      <p className="t-sm" role="status">
        {failed ? "Não foi possível sair agora. Tente de novo." : ""}
      </p>
    </div>
  );
}
