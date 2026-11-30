import "server-only";
import { cookies } from "next/headers";
import { apiUrl } from "@/lib/api";
import type { LinkedAccount, ProviderAvailability } from "@/lib/linked-accounts";

export const fetchLinkedAccounts = (): Promise<LinkedAccount[] | null> =>
  getOwnerJson<LinkedAccount[]>("/api/linked-accounts");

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
