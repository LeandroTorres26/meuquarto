import { byline, CATEGORY_META, type Category } from "./profile-view";

export const CATEGORIES: Category[] = [
  "MOVIE",
  "SERIES",
  "ANIME",
  "MANGA",
  "BOOK",
  "GAME",
  "MUSIC",
];

export type Tab = "FAVORITES" | Category;

export const TABS: Tab[] = ["FAVORITES", ...CATEGORIES];

export const FAVORITES_LABEL = "Favoritos de tudo";

export function tabParam(tab: Tab): string {
  return tab === "FAVORITES" ? "favoritos" : CATEGORY_META[tab].route;
}

export function tabFromParam(value: string | string[] | undefined | null): Tab {
  const raw = Array.isArray(value) ? value[0] : value;
  if (raw === "favoritos") return "FAVORITES";
  return CATEGORIES.find((c) => CATEGORY_META[c].route === raw) ?? "MOVIE";
}

export const tabLabel = (tab: Tab): string =>
  tab === "FAVORITES" ? FAVORITES_LABEL : CATEGORY_META[tab].heading;

export const listCategory = (tab: Tab): Category | null => (tab === "FAVORITES" ? null : tab);

export type Media = {
  provider: string;
  externalId: string;
  title: string;
  artist: string | null;
  year: number | null;
  imageUrl: string | null;
};

export type CollectionItem = {
  id: number;
  category: Category;
  media: Media;
  note: string | null;
  hidden: boolean;
  sources: string[];
  removable: boolean;
  addedAt: string;
  lastActivityAt: string;
};

export type CollectionPage = { items: CollectionItem[]; page: number; size: number; total: number };

export type Highlight = { id: number; collectionItemId: number; position: number; media: Media };
export type HighlightList = { category: Category | null; items: Highlight[] };
export type HighlightOverview = { limit: number; lists: HighlightList[] };

export type CatalogResult = {
  category: Category;
  provider: string;
  externalId: string;
  title: string;
  artist: string | null;
  year: number | null;
  imageUrl: string | null;
};
export type CatalogSearch = { available: boolean; results: CatalogResult[] };

export type SortKey = "recentes" | "titulo" | "ano";

export const SORT_OPTIONS: { key: SortKey; label: string }[] = [
  { key: "recentes", label: "Recentes" },
  { key: "titulo", label: "Título" },
  { key: "ano", label: "Ano" },
];

export const sortParam = (key: SortKey): "recent" | "title" | "year" =>
  key === "titulo" ? "title" : key === "ano" ? "year" : "recent";

export const PAGE_SIZE = 24;

export function collectionQuery(input: {
  category: Category;
  sort: SortKey;
  page: number;
  includeHidden: boolean;
}): string {
  const params = new URLSearchParams({
    category: input.category,
    sort: sortParam(input.sort),
    page: String(input.page),
    size: String(PAGE_SIZE),
    includeHidden: String(input.includeHidden),
  });
  return `/api/collection?${params.toString()}`;
}

const PROVIDER_NAMES: Record<string, string> = {
  LETTERBOXD: "Letterboxd",
  ANILIST: "AniList",
  MYANIMELIST: "MyAnimeList",
  LASTFM: "Last.fm",
  GOODREADS: "Goodreads",
};

export function sourceLabels(sources: string[]): string[] {
  const synced = sources
    .filter((s) => s !== "MANUAL")
    .map((s) => PROVIDER_NAMES[s] ?? s.charAt(0) + s.slice(1).toLowerCase());
  return synced.length > 0 ? synced : ["Manual"];
}

/** Item que também veio de sync só pode ser ocultado, nunca removido (FR-09). */
export const isSynced = (item: Pick<CollectionItem, "removable">): boolean => !item.removable;

export const hasMore = (loaded: number, total: number): boolean => loaded < total;

const normalize = (text: string): string => text.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase();

export function filterByTitle<T extends { media: Pick<Media, "title"> }>(
  items: T[],
  query: string,
): T[] {
  const needle = normalize(query.trim());
  if (!needle) return items;
  return items.filter((item) => normalize(item.media.title).includes(needle));
}

export const NOTE_MAX = 140;

const codePoints = (text: string): number => Array.from(text).length;

export const noteLength = (raw: string): number => codePoints(raw.trim());

const CONTROL = /[\u0000-\u001f\u007f-\u009f]/;

export type NoteCheck = { ok: true; value: string } | { ok: false; message: string };

/** Espelha a regra do backend (Note.clean): aparada, até 140 caracteres, sem caracteres de controle. */
export function checkNote(raw: string): NoteCheck {
  const value = raw.trim();
  if (codePoints(value) > NOTE_MAX) {
    return { ok: false, message: `A nota pode ter no máximo ${NOTE_MAX} caracteres.` };
  }
  if (CONTROL.test(value)) {
    return {
      ok: false,
      message: "A nota não pode ter quebras de linha nem caracteres de controle.",
    };
  }
  return { ok: true, value };
}

export const noteChanged = (raw: string, stored: string | null): boolean =>
  raw.trim() !== (stored ?? "");

export const isFull = (count: number, limit: number): boolean => count >= limit;

export const counterLabel = (count: number, limit: number): string => `${count}/${limit}`;

export const meterLabel = (count: number, limit: number): string => `${count} de ${limit}`;

export function listOf(overview: HighlightOverview, category: Category | null): HighlightList {
  return overview.lists.find((l) => l.category === category) ?? { category, items: [] };
}

export function moveTo(ids: number[], from: number, to: number): number[] {
  if (from === to || from < 0 || to < 0 || from >= ids.length || to >= ids.length) return ids;
  const next = [...ids];
  const [moved] = next.splice(from, 1);
  next.splice(to, 0, moved);
  return next;
}

export function moveId(ids: number[], id: number, direction: -1 | 1): number[] {
  const from = ids.indexOf(id);
  return moveTo(ids, from, from + direction);
}

/** Depois de mover por botão, o botão pressionado pode ficar desabilitado: o oposto recebe o foco. */
export function focusDirectionAfterMove(
  newIndex: number,
  length: number,
  direction: -1 | 1,
): -1 | 1 {
  const atEnd = direction === -1 ? newIndex === 0 : newIndex === length - 1;
  return atEnd ? (direction === -1 ? 1 : -1) : direction;
}

export function applyOrder<T extends { id: number }>(items: T[], order: number[]): T[] {
  const rank = new Map(order.map((id, index) => [id, index]));
  return [...items].sort(
    (a, b) => (rank.get(a.id) ?? order.length) - (rank.get(b.id) ?? order.length),
  );
}

export const SEARCH_MIN_CHARS = 2;
export const SEARCH_DEBOUNCE_MS = 350;

export function searchTerm(raw: string): string | null {
  const term = raw.trim();
  return Array.from(term).length >= SEARCH_MIN_CHARS ? term : null;
}

export const catalogSearchPath = (category: Category, term: string): string =>
  `/api/catalog/search?${new URLSearchParams({ category, q: term }).toString()}`;

export const workKey = (category: Category, provider: string, externalId: string): string =>
  `${category}:${provider}:${externalId}`;

export function resultCaption(
  category: Category,
  year: number | null,
  artist: string | null = null,
): string {
  const sticker = CATEGORY_META[category].sticker;
  const by = byline(artist, year);
  if (!by) return sticker;
  return `${sticker} de ${by}`;
}

export function unavailableMessage(category: Category): string {
  switch (category) {
    case "MOVIE":
    case "SERIES":
      return "A busca de filmes e séries ainda não está disponível.";
    default:
      return `A busca de ${CATEGORY_META[category].heading.toLowerCase()} ainda não está disponível.`;
  }
}

export function debounce<A extends unknown[]>(fn: (...args: A) => void, wait: number) {
  let timer: ReturnType<typeof setTimeout> | undefined;
  const run = (...args: A) => {
    clearTimeout(timer);
    timer = setTimeout(() => {
      timer = undefined;
      fn(...args);
    }, wait);
  };
  run.cancel = () => {
    clearTimeout(timer);
    timer = undefined;
  };
  return run;
}

const MESSAGES: Record<string, string> = {
  ITEM_NOT_FOUND: "Essa obra não está mais na sua coleção. Atualizamos a lista.",
  CANNOT_REMOVE_SYNCED:
    "Essa obra veio de uma conta vinculada e voltaria na próxima sincronização. Oculte em vez de remover.",
  CATALOG_UNAVAILABLE: "O catálogo dessa categoria não está disponível agora. Tente mais tarde.",
  ADULT_NOT_ALLOWED: "Obras para maiores de idade ainda não podem ser adicionadas.",
  NOTE_TOO_LONG: `A nota pode ter no máximo ${NOTE_MAX} caracteres.`,
  NOTE_INVALID: "A nota não pode ter quebras de linha nem caracteres de controle.",
  HIGHLIGHT_LIMIT_REACHED: "Os destaques dessa lista estão cheios. Remova um para destacar outro.",
  ALREADY_HIGHLIGHTED: "Essa obra já está nos destaques.",
  ITEM_HIDDEN: "Obras ocultas não podem ser destacadas. Mostre a obra primeiro.",
  CATEGORY_MISMATCH: "Essa obra é de outra categoria e não cabe nessa lista.",
  INVALID_ORDER: "A ordem mudou em outro lugar. Atualizamos a lista; tente de novo.",
  HIGHLIGHT_NOT_FOUND: "Esse destaque não existe mais. Atualizamos a lista.",
  NOT_IN_COLLECTION: "Essa obra não está na sua coleção. Atualizamos a lista.",
};

export const NETWORK_ERROR =
  "Não foi possível falar com o servidor. Confira sua conexão e tente de novo.";
const GENERIC = "Algo deu errado do nosso lado. Tente de novo em instantes.";

export function collectionMessage(
  code: string | undefined,
  status?: number,
  retryAfterSeconds?: number,
): string {
  if (code && MESSAGES[code]) return MESSAGES[code];
  if (status === 429 || code === "TOO_MANY_REQUESTS") {
    const minutes = retryAfterSeconds ? Math.ceil(retryAfterSeconds / 60) : 0;
    return minutes > 1
      ? `Muitas tentativas seguidas. Espere ${minutes} minutos e tente de novo.`
      : "Muitas tentativas seguidas. Espere um minuto e tente de novo.";
  }
  if (status === 401) return "Sua sessão expirou. Entre de novo.";
  return GENERIC;
}

/** Depois desses erros as listas na tela podem estar velhas, então a tela recarrega. */
export function needsRefresh(code: string | undefined): boolean {
  return (
    code === "HIGHLIGHT_LIMIT_REACHED" ||
    code === "INVALID_ORDER" ||
    code === "HIGHLIGHT_NOT_FOUND" ||
    code === "ALREADY_HIGHLIGHTED" ||
    code === "ITEM_NOT_FOUND" ||
    code === "NOT_IN_COLLECTION" ||
    code === "ITEM_HIDDEN"
  );
}

export function withList(overview: HighlightOverview, list: HighlightList): HighlightOverview {
  const exists = overview.lists.some((l) => l.category === list.category);
  return {
    ...overview,
    lists: exists
      ? overview.lists.map((l) => (l.category === list.category ? list : l))
      : [...overview.lists, list],
  };
}

export function withOrder(
  overview: HighlightOverview,
  category: Category | null,
  ids: number[],
): HighlightOverview {
  const list = listOf(overview, category);
  return withList(overview, { ...list, items: applyOrder(list.items, ids) });
}
