import "server-only";
import { cookies } from "next/headers";
import { cache } from "react";
import { apiUrl } from "@/lib/api";
import { fetchSession, type Session } from "@/lib/session-core";

/** Server components: the current user, from the incoming request cookies. Dynamic (reads cookies). */
export async function getSession(): Promise<Session | null> {
  const cookie = (await cookies()).toString();
  return fetchSession(apiUrl(), cookie || null);
}

/**
 * One session lookup per request, shared by every session-aware slot of a page (top bar, footer,
 * hero...). Only call it inside a Suspense boundary: it reads cookies, so it is the dynamic hole.
 */
export const currentSession = cache(getSession);
