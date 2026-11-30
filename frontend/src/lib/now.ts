import { relativeTimePtBr } from "./linked-accounts";
import { collectionMessage } from "./collection";
import { CATEGORY_META, sourceName, type Category } from "./profile-view";

export type NowMode = "AUTOMATIC" | "PINNED" | "HIDDEN";

/** `source` é "MANUAL" num item fixado, senão a plataforma. */
export type NowShown = {
  collectionItemId: number;
  title: string;
  artist: string | null;
  year: number | null;
  imageUrl: string | null;
  source: string;
  at: string | null;
  inProgress: boolean;
};

export type NowEntry = {
  category: Category;
  mode: NowMode;
  automaticAvailable: boolean;
  shown: NowShown | null;
};

export const MANUAL_SOURCE = "MANUAL";

export const NOW_VERB: Record<Category, string> = {
  MOVIE: "Assistindo",
  SERIES: "Assistindo",
  ANIME: "Assistindo",
  MANGA: "Lendo",
  BOOK: "Lendo",
  GAME: "Jogando",
  MUSIC: "Ouvindo",
};

export const NOW_VERB_PAST: Record<Category, string> = {
  MOVIE: "Assistiu",
  SERIES: "Assistiu",
  ANIME: "Assistiu",
  MANGA: "Leu",
  BOOK: "Leu",
  GAME: "Jogou",
  MUSIC: "Ouviu",
};

/** Presente só para obra em andamento; o resto fica no passado (BR-06). */
export const nowVerb = (category: Category, inProgress: boolean): string =>
  inProgress ? NOW_VERB[category] : NOW_VERB_PAST[category];

export const AUTO_PLATFORM: Record<Category, string | null> = {
  MOVIE: "LETTERBOXD",
  SERIES: null,
  ANIME: "ANILIST",
  MANGA: "ANILIST",
  BOOK: "GOODREADS",
  GAME: null,
  MUSIC: "LASTFM",
};

export function nowStatus(source: string, at: string | null, now: number): string {
  if (source === MANUAL_SOURCE) return "Escolhido por você";
  const name = sourceName(source);
  const when = at ? relativeTimePtBr(at, now) : "";
  return when ? `${name}, ${when}` : name;
}

export type EntryCaption = {
  text: string;
  connect?: string;
};

export function entryCaption(entry: NowEntry): EntryCaption {
  if (entry.mode === "HIDDEN") return { text: "Escondido no perfil." };
  if (entry.mode === "PINNED") {
    const platform = AUTO_PLATFORM[entry.category];
    return platform
      ? { text: "Escolhido por você.", connect: platform }
      : { text: "Escolhido por você." };
  }
  if (!entry.automaticAvailable) {
    const { heading } = CATEGORY_META[entry.category];
    return { text: `${heading} não têm plataforma para sincronizar. Escolha à mão.` };
  }
  const platform = AUTO_PLATFORM[entry.category];
  if (entry.shown) {
    return { text: `Do ${sourceName(entry.shown.source)}, muda sozinho` };
  }
  return {
    text: "Nada sincronizado ainda.",
    ...(platform ? { connect: platform } : {}),
  };
}

export const pickerLabel = (entry: NowEntry): string =>
  entry.mode === "PINNED" ? "Trocar obra" : "Escolher obra";

const MESSAGES: Record<string, string> = {
  NOT_IN_COLLECTION: "Essa obra não está mais na sua coleção. Atualizamos a lista.",
  ITEM_HIDDEN: "Obras ocultas não podem ficar no Agora. Mostre a obra primeiro.",
  CATEGORY_MISMATCH: "Essa obra é de outra categoria.",
  ITEM_REQUIRED: "Escolha uma obra da sua coleção.",
};

export function nowMessage(
  code: string | undefined,
  status?: number,
  retryAfterSeconds?: number,
): string {
  if (code && MESSAGES[code]) return MESSAGES[code];
  return collectionMessage(code, status, retryAfterSeconds);
}

export function withEntry(entries: NowEntry[], saved: NowEntry): NowEntry[] {
  return entries.map((entry) => (entry.category === saved.category ? saved : entry));
}
