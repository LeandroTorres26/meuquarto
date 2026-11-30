import "server-only";
import { cache } from "react";
import { apiUrl } from "@/lib/api";
import { listingApiQuery, type ListingState, type PublicListing } from "@/lib/category-listing";
import type { Category, PublicProfileData } from "@/lib/profile-view";

export type ProfileResult =
  { kind: "ok"; profile: PublicProfileData } | { kind: "not-found" } | { kind: "unavailable" };

// Origem pública para URLs absolutas de metadados (Open Graph); não é segredo.
export const siteUrl = () => process.env.SITE_URL?.trim() || "https://meuquarto.com.br";

function isProfile(value: unknown): value is PublicProfileData {
  const v = value as Partial<PublicProfileData> | null;
  return (
    !!v &&
    typeof v.slug === "string" &&
    typeof v.displayName === "string" &&
    Array.isArray(v.now) &&
    Array.isArray(v.favorites) &&
    Array.isArray(v.categories)
  );
}

/** Anônimo: nenhum cookie é reenviado. Um pedido por requisição (cache do React). */
export const getPublicProfile = cache(async (slug: string): Promise<ProfileResult> => {
  try {
    const res = await fetch(`${apiUrl()}/api/public/profiles/${encodeURIComponent(slug)}`, {
      headers: { accept: "application/json" },
      cache: "no-store",
      redirect: "manual",
      signal: AbortSignal.timeout(5000),
    });
    if (res.status === 404) return { kind: "not-found" };
    if (!res.ok) return { kind: "unavailable" };
    const body: unknown = await res.json();
    return isProfile(body)
      ? {
          kind: "ok",
          profile: { ...body, platforms: Array.isArray(body.platforms) ? body.platforms : [] },
        }
      : { kind: "unavailable" };
  } catch {
    return { kind: "unavailable" };
  }
});

export type ListingResult =
  { kind: "ok"; listing: PublicListing } | { kind: "not-found" } | { kind: "unavailable" };

function isListing(value: unknown): value is PublicListing {
  const v = value as Partial<PublicListing> | null;
  return !!v && Array.isArray(v.items) && typeof v.total === "number" && typeof v.page === "number";
}

/** A query string vem de estado validado, nunca do texto cru do pedido. */
export const getPublicListing = cache(
  async (slug: string, category: Category, state: ListingState): Promise<ListingResult> => {
    try {
      const res = await fetch(
        `${apiUrl()}/api/public/profiles/${encodeURIComponent(slug)}/collection?${listingApiQuery(category, state)}`,
        {
          headers: {
            accept: "application/json",
          },
          cache: "no-store",
          redirect: "manual",
          signal: AbortSignal.timeout(5000),
        },
      );
      if (res.status === 404) return { kind: "not-found" };
      if (!res.ok) return { kind: "unavailable" };
      const body: unknown = await res.json();
      return isListing(body) ? { kind: "ok", listing: body } : { kind: "unavailable" };
    } catch {
      return { kind: "unavailable" };
    }
  },
);
