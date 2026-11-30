import Link from "next/link";
import type { ReactNode } from "react";
import { Logo } from "@/components/Logo";

type Props = {
  action: { href: string; label: string };
  note: string;
  art: ReactNode;
  children: ReactNode;
};

export function AuthLayout({ action, note, art, children }: Props) {
  return (
    <div className="page">
      <header className="topbar">
        <div className="wrap topbar__in" style={{ maxWidth: "none" }}>
          <Logo href="/" />
          <Link href={action.href} className="mq-btn mq-btn--ghost mq-btn--sm">
            {action.label}
          </Link>
        </div>
      </header>

      <div className="auth">
        <aside className="auth__art" aria-hidden="true">
          <p className="t-hand">{note}</p>
          <ul
            className="shelf"
            style={{ gridTemplateColumns: "repeat(3, minmax(0, 1fr))", maxWidth: 520 }}
          >
            {art}
          </ul>
        </aside>

        <main className="auth__form wrap wrap--form">
          <div className="groups">{children}</div>
        </main>
      </div>
    </div>
  );
}
