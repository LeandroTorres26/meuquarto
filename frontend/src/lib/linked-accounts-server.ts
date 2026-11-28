import "server-only";
import { cookies } from "next/headers";
import { apiUrl } from "@/lib/api";
import type { LinkedAccount, ProviderAvailability } from "@/lib/linked-accounts";

/**
 * Server components: the signed-in owner's linked accounts (GET /api/linked-accounts), with the
 * session cookie forwarded. Null when the API
 * cannot answer, so the page can say so instead of showing an empty list that looks like "nothing linked".
 */
export const fetchLinkedAccounts = (): Promise<LinkedAccount[] | null> =>
  getOwnerJson<LinkedAccount[]>("/api/linked-accounts");

/**
 * Which syncing platforms can be linked now (a platform whose key is not configured is not). Null when the
 * API cannot answer: the screen then falls back to its own list instead of hiding every form.
 */
export const fetchProviderAvailability = (): Promise<ProviderAvailability[] | null> =>
  getOwnerJson<ProviderAvailability[]>("/api/linked-accounts/providers");

async function getOwnerJson<T>(path: string): Promise<T | null> {
  const cookie = (await cookies()).toString();
  try {
    const res = await fetch(`${apiUrl()}${path}`, {
      headers: {
        cookie,
        accept: "application/json",
      },
      cache: "no-store",
      redirect: "manual",
      signal: AbortSignal.timeout(5000),
    });
    if (!res.ok) return null;
    return (await res.json()) as T;
  } catch {
    return null;
  }
}
