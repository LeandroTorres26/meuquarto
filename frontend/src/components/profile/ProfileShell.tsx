import type { ReactNode } from "react";
import type { OwnerSlug } from "@/components/SessionActions";
import { ProfileFooter } from "./ProfileFooter";
import { ProfileTopBar } from "./ProfileTopBar";

/** Barra, conteúdo e rodapé dentro do tema do dono (`data-theme`); sem perfil (não achado, API fora) vale o tema padrão. */
export function ProfileShell({
  theme,
  ownerSlug,
  children,
}: {
  theme?: string;
  ownerSlug?: OwnerSlug;
  children: ReactNode;
}) {
  return (
    <div className="page" data-theme={theme}>
      <ProfileTopBar ownerSlug={ownerSlug} />
      {children}
      <ProfileFooter ownerSlug={ownerSlug} />
    </div>
  );
}
