import Link from "next/link";
import { Fragment } from "react";
import { ThemeSync } from "@/components/ThemeSync";

type Item = { label: string; href: string };

const GROUPS: Item[][] = [
  [
    { label: "Perfil", href: "/painel" },
    { label: "Destaques", href: "/painel/destaques" },
    { label: "Agora", href: "/painel/agora" },
    { label: "Contas vinculadas", href: "/painel/contas" },
  ],
  [{ label: "Conta", href: "/painel/conta" }],
];

/** Toda tela do painel usa esta navegação, então ela também alinha o tema do site ao salvo (ThemeSync). */
export function PanelNav({ current }: { current: string }) {
  return (
    <nav className="pnav" aria-label="Painel">
      <ThemeSync />
      {GROUPS.map((group, i) => (
        <div className="pnav__group" key={i}>
          {group.map((item) => (
            <Fragment key={item.label}>
              <Link
                className="tab"
                href={item.href}
                aria-current={item.label === current ? "page" : undefined}
              >
                {item.label}
              </Link>
            </Fragment>
          ))}
        </div>
      ))}
    </nav>
  );
}
