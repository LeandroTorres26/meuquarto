import type { CSSProperties } from "react";
import type { PublicPlatformLink } from "@/lib/platforms";

export type Category = "MOVIE" | "SERIES" | "ANIME" | "MANGA" | "BOOK" | "GAME" | "MUSIC";

export type PublicItem = {
  ref: number;
  category: Category;
  title: string;
  artist: string | null;
  year: number | null;
  imageUrl: string | null;
  note: string | null;
};
export type PublicSection = {
  category: Category;
  total: number;
  mostRecent: boolean;
  items: PublicItem[];
};
export type PublicNowItem = {
  ref: number;
  category: Category;
  title: string;
  artist: string | null;
  year: number | null;
  imageUrl: string | null;
  source: string;
  at: string | null;
  inProgress: boolean;
};
export type PublicProfileData = {
  slug: string;
  displayName: string;
  bio: string | null;
  theme: string;
  now: PublicNowItem[];
  favorites: PublicItem[];
  categories: PublicSection[];
  platforms: PublicPlatformLink[];
};

export type ItemOrigin = { source: string; firstSeenAt: string };
export type ItemLink = { provider: string; url: string };
export type PublicItemDetail = { item: PublicItem; origin: ItemOrigin[]; links: ItemLink[] };

export type Shape = "poster" | "book" | "manga" | "vinyl" | "game";

type CategoryMeta = {
  heading: string;
  sticker: string;
  unit: readonly [string, string];
  noun: string;
  tag: string;
  shape: Shape;
  // o CSS mantém a proporção do meio; estes tamanhos evitam salto de layout
  width: number;
  height: number;
  route: string;
};

export const CATEGORY_META: Record<Category, CategoryMeta> = {
  MOVIE: {
    heading: "Filmes",
    sticker: "Filme",
    unit: ["filme", "filmes"],
    noun: "filme",
    tag: "movie",
    shape: "poster",
    width: 200,
    height: 300,
    route: "filmes",
  },
  SERIES: {
    heading: "Séries",
    sticker: "Série",
    unit: ["série", "séries"],
    noun: "série",
    tag: "series",
    shape: "poster",
    width: 200,
    height: 300,
    route: "series",
  },
  ANIME: {
    heading: "Animes",
    sticker: "Anime",
    unit: ["anime", "animes"],
    noun: "anime",
    tag: "anime",
    shape: "poster",
    width: 200,
    height: 300,
    route: "animes",
  },
  MANGA: {
    heading: "Mangás",
    sticker: "Mangá",
    unit: ["mangá", "mangás"],
    noun: "mangá",
    tag: "manga",
    shape: "manga",
    width: 200,
    height: 296,
    route: "mangas",
  },
  BOOK: {
    heading: "Livros",
    sticker: "Livro",
    unit: ["livro", "livros"],
    noun: "livro",
    tag: "book",
    shape: "book",
    width: 200,
    height: 300,
    route: "livros",
  },
  GAME: {
    heading: "Games",
    sticker: "Game",
    unit: ["game", "games"],
    noun: "game",
    tag: "game",
    shape: "game",
    width: 200,
    height: 280,
    route: "games",
  },
  MUSIC: {
    heading: "Música",
    sticker: "Música",
    unit: ["álbum", "álbuns"],
    noun: "álbum",
    tag: "music",
    shape: "vinyl",
    width: 300,
    height: 300,
    route: "musica",
  },
};

/** Só livros são "volumes" (mangás são planos). */
export function shapeClasses(shape: Shape): string {
  const base = `mq-item--${shape}`;
  return shape === "book" ? `${base} mq-item--volume` : base;
}

/** murmur3 fmix32: espalha cada bit de entrada pela palavra toda. */
function mix32(value: number): number {
  let x = value;
  x ^= x >>> 16;
  x = Math.imul(x, 0x85ebca6b);
  x ^= x >>> 13;
  x = Math.imul(x, 0xc2b2ae35);
  x ^= x >>> 16;
  return x >>> 0;
}

function fnv1a(id: string): number {
  let hash = 2166136261;
  for (let i = 0; i < id.length; i++) {
    hash ^= id.charCodeAt(i);
    hash = Math.imul(hash, 16777619) >>> 0;
  }
  return hash >>> 0;
}

/** Rotação fixa de uma obra: FNV-1a do id, para ela pender igual em todo lugar. */
export function tiltFactor(id: string | number): number {
  const hash = fnv1a(String(id));
  const unit = (hash % 1000) / 999;
  const magnitude = 0.9 / 2.5 + (1 - 0.9 / 2.5) * unit;
  return Math.round(((hash >>> 10) & 1 ? 1 : -1) * magnitude * 1000) / 1000;
}

export type Finish =
  | { kind: "peel"; corner: "br" | "bl" | "tr"; size: number }
  | { kind: "worn" | "ribbon" | "gloss" };

const VARIANT_BY_SHAPE = { poster: "peel", vinyl: "worn", book: "ribbon", manga: "gloss" } as const;
const PEEL_CORNERS = ["br", "bl", "tr"] as const;

/** Acabamento fixo: cerca de 1 em 3 obras ganha a variante do meio (jogos nunca).
Mistura o FNV-1a com fmix32, que deixa iguais os bits altos de ids vizinhos. */
export function finish(id: string | number, category: Category): Finish | null {
  const shape = CATEGORY_META[category].shape;
  if (shape === "game") return null;
  const mixed = mix32(fnv1a(String(id)));
  if ((mixed & 4095) % 3 !== 0) return null;
  const kind = VARIANT_BY_SHAPE[shape];
  if (kind !== "peel") return { kind };
  return {
    kind,
    corner: PEEL_CORNERS[((mixed >>> 12) & 15) % 3],
    size: Math.round((14 + (6 * ((mixed >>> 16) & 15)) / 15) * 10) / 10,
  };
}

export function itemClasses(item: Pick<PublicItem, "ref" | "category">): string {
  const base = `mq-item ${shapeClasses(CATEGORY_META[item.category].shape)}`;
  const fin = finish(item.ref, item.category);
  if (!fin) return base;
  return fin.kind === "peel"
    ? `${base} mq-item--peel mq-item--peel-${fin.corner}`
    : `${base} mq-item--${fin.kind}`;
}

export function itemStyle(item: Pick<PublicItem, "ref" | "category">): CSSProperties {
  const fin = finish(item.ref, item.category);
  const style: Record<string, string | number> = { "--tilt-f": tiltFactor(item.ref) };
  if (fin?.kind === "peel") style["--peel-size"] = `${fin.size}%`;
  return style as CSSProperties;
}

export function countLabel(category: Category, total: number): string {
  const [one, many] = CATEGORY_META[category].unit;
  return `${total} ${total === 1 ? one : many}`;
}

export function byline(
  artist: string | null | undefined,
  year: number | null | undefined,
): string | null {
  const parts = [artist, year].filter((part) => part !== null && part !== undefined && part !== "");
  return parts.length ? parts.join(", ") : null;
}

export function itemLabel(
  item: Pick<PublicItem, "title" | "category" | "year"> & { artist?: string | null },
): string {
  const noun = CATEGORY_META[item.category].noun;
  if (item.artist) return `${item.title}, ${noun} de ${byline(item.artist, item.year)}`;
  return item.year ? `${item.title}, ${noun} de ${item.year}` : `${item.title}, ${noun}`;
}

// só capas https (a CSP não permite outra coisa)
export function safeImageUrl(url: string | null | undefined): string | null {
  if (!url) return null;
  try {
    return new URL(url).protocol === "https:" ? url : null;
  } catch {
    return null;
  }
}

// mesma regra para links externos: só https absoluto vira <a href>
export const safeLinkUrl = safeImageUrl;

// "Ver todos" só aparece quando a coleção tem mais itens que a seção mostra.
export const CATEGORY_PAGE_READY = true;

export function showSeeAll(
  section: Pick<PublicSection, "total" | "items">,
  pageReady: boolean = CATEGORY_PAGE_READY,
): boolean {
  return pageReady && section.total > section.items.length;
}

export function seeAllHref(slug: string, category: Category): string {
  return `/${encodeURIComponent(slug)}/${CATEGORY_META[category].route}`;
}

export function visibleSections(sections: PublicSection[]): PublicSection[] {
  return sections.filter((section) => section.items.length > 0);
}

export function isProfileEmpty(profile: Pick<PublicProfileData, "favorites" | "categories">) {
  return profile.favorites.length === 0 && visibleSections(profile.categories).length === 0;
}

/** As primeiras obras na ordem em que o perfil mostra: favoritos, depois cada categoria (sem repetir). */
export function previewItems(
  profile: Pick<PublicProfileData, "favorites" | "categories">,
  count: number,
): PublicItem[] {
  const ordered = [
    ...profile.favorites,
    ...visibleSections(profile.categories).flatMap((s) => s.items),
  ];
  const seen = new Set<number>();
  return ordered.filter((item) => !seen.has(item.ref) && seen.add(item.ref)).slice(0, count);
}

/** Id do item como a API quer: só dígitos, no máximo 18. */
export function parseItemRef(raw: string | null | undefined): string | null {
  return raw && /^\d{1,18}$/.test(raw) ? raw : null;
}

const SOURCE_NAMES: Record<string, string> = {
  LETTERBOXD: "Letterboxd",
  ANILIST: "AniList",
  MYANIMELIST: "MyAnimeList",
  LASTFM: "Last.fm",
  GOODREADS: "Goodreads",
  TMDB: "TMDB",
  OPENLIBRARY: "Open Library",
  IGDB: "IGDB",
  DEEZER: "Deezer",
};

export function sourceName(source: string): string {
  return SOURCE_NAMES[source] ?? source.charAt(0) + source.slice(1).toLowerCase();
}

const FEMININE_LINK_PLATFORMS = new Set(["OPENLIBRARY", "DEEZER"]);

export function linkLabel(provider: string): string {
  const preposition = FEMININE_LINK_PLATFORMS.has(provider) ? "na" : "no";
  return `Ver ${preposition} ${sourceName(provider)}`;
}

const MONTHS = [
  "jan.",
  "fev.",
  "mar.",
  "abr.",
  "maio",
  "jun.",
  "jul.",
  "ago.",
  "set.",
  "out.",
  "nov.",
  "dez.",
];

// em UTC para servidor e navegador concordarem
export function formatDate(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "";
  return `${date.getUTCDate()} ${MONTHS[date.getUTCMonth()]} ${date.getUTCFullYear()}`;
}

/** Origem do item: "Adicionado à mão" ou "Do Letterboxd, desde 11 out. 2026" (quando a primeira plataforma viu). */
export function originCaption(origin: ItemOrigin[]): string {
  const platforms = origin.filter((o) => o.source !== "MANUAL");
  if (platforms.length === 0) return "Adicionado à mão";
  const names = platforms.map((o) => sourceName(o.source));
  const from =
    names.length === 1
      ? `Do ${names[0]}`
      : `De ${names.slice(0, -1).join(", ")} e ${names[names.length - 1]}`;
  const earliest = platforms
    .map((o) => o.firstSeenAt)
    .filter((iso) => formatDate(iso) !== "")
    .sort()[0];
  return earliest ? `${from}, desde ${formatDate(earliest)}` : from;
}
