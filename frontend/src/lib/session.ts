import "server-only";
import { cookies } from "next/headers";
import { cache } from "react";
import { apiUrl } from "@/lib/api";
import { fetchSession, type Session } from "@/lib/session-core";

export async function getSession(): Promise<Session | null> {
  const cookie = (await cookies()).toString();
  return fetchSession(apiUrl(), cookie || null);
}

/** Uma consulta de sessão por requisição. Chame só dentro de Suspense: lê cookies, então é dinâmica. */
export const currentSession = cache(getSession);
