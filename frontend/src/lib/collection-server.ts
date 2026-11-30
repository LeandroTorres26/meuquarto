import "server-only";
import { cookies } from "next/headers";
import { apiUrl } from "@/lib/api";
import { collectionQuery, type CollectionPage, type HighlightOverview } from "@/lib/collection";
import type { NowEntry } from "@/lib/now";
import type { OwnProfile } from "@/lib/profile-editor";
import type { Category, PublicProfileData } from "@/lib/profile-view";

/** GET como dono logado: reenvia o cookie de sessão. Null se falhar. */
async function getAsOwner<T>(path: string): Promise<T | null> {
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

export const fetchHighlights = () => getAsOwner<HighlightOverview>("/api/highlights");

export const fetchNow = () => getAsOwner<NowEntry[]>("/api/now");

export const fetchOwnProfile = () => getAsOwner<OwnProfile>("/api/profile");

export const fetchCollectionPage = (category: Category) =>
  getAsOwner<CollectionPage>(
    collectionQuery({ category, sort: "recentes", page: 0, includeHidden: false }),
  );

/** A lista de favoritos não traz a categoria; o perfil público traz, e `ref` é o id do item. */
export async function fetchFavoriteCategories(slug: string): Promise<Record<number, Category>> {
  try {
    const res = await fetch(`${apiUrl()}/api/public/profiles/${encodeURIComponent(slug)}`, {
      headers: { accept: "application/json" },
      cache: "no-store",
      redirect: "manual",
      signal: AbortSignal.timeout(5000),
    });
    if (!res.ok) return {};
    const profile = (await res.json()) as Partial<PublicProfileData>;
    const map: Record<number, Category> = {};
    for (const item of profile.favorites ?? []) map[item.ref] = item.category;
    return map;
  } catch {
    return {};
  }
}
