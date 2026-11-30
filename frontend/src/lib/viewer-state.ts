import type { Session } from "@/lib/session-core";

/** visitor: sem sessão; other: logado fora do próprio perfil; own: no próprio perfil. */
export type ViewerState = "visitor" | "other" | "own";

export function viewerState(
  pageSlug: string | null | undefined,
  session: Pick<Session, "slug"> | null,
): ViewerState {
  if (!session) return "visitor";
  if (pageSlug && session.slug && pageSlug.toLowerCase() === session.slug.toLowerCase()) {
    return "own";
  }
  return "other";
}

export const PANEL_HREF = "/painel";
export const HIGHLIGHTS_HREF = "/painel/destaques";
export const ACCOUNTS_HREF = "/painel/contas";

export function profileHref(slug: string): string {
  return `/${encodeURIComponent(slug)}`;
}
