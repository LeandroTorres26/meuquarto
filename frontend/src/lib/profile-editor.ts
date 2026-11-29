// Profile editor (S6): types, limits and messages. Pure; unit tested.

import { collectionMessage } from "./collection";
import { slugReasonMessage } from "./auth-errors";

/** GET /api/profile. `themes` are the picker ids in display order. */
export type OwnProfile = {
  slug: string;
  displayName: string;
  bio: string;
  theme: string;
  themes: string[];
};

export type ProfileChange = { displayName: string; bio: string; slug: string; theme: string };

// Same limits as the backend (DisplayName, Bio); the server is the one that enforces them.
export const NAME_MAX = 40;
export const BIO_MAX = 160;

/** Names of the themes in the picker (the API sends ids only). */
export const THEME_LABELS: Record<string, string> = {
  noite: "Noite",
  dia: "Dia",
  locadora: "Locadora",
  estufa: "Estufa",
};

/** Characters of a text as the server counts them (code points, so an emoji is one). */
export const charCount = (text: string): number => Array.from(text).length;

export type EditorField = "name" | "bio" | "slug" | "theme" | "form";
/** `retry` is true when the same request may well work in a moment (server restarting, connection lost). */
export type EditorError = { field: EditorField; message: string; retry?: boolean };

/** Shown for a 5xx without one of our error codes, typically the API restarting behind the proxy. */
export const SERVER_DOWN: EditorError = {
  field: "form",
  message: "O servidor não respondeu agora. Pode ser só um reinício rápido: tente de novo.",
  retry: true,
};

/** The browser could not reach the server at all. */
export const NETWORK_DOWN: EditorError = {
  field: "form",
  message: "Não foi possível falar com o servidor. Confira sua conexão e tente de novo.",
  retry: true,
};

const BY_CODE: Record<string, EditorError> = {
  DISPLAY_NAME_REQUIRED: { field: "name", message: "Escreva um nome." },
  DISPLAY_NAME_TOO_LONG: {
    field: "name",
    message: `O nome pode ter no máximo ${NAME_MAX} caracteres.`,
  },
  DISPLAY_NAME_INVALID: {
    field: "name",
    message: "O nome não pode ter quebra de linha nem caracteres de controle.",
  },
  BIO_TOO_LONG: { field: "bio", message: `A bio pode ter no máximo ${BIO_MAX} caracteres.` },
  BIO_INVALID: { field: "bio", message: "A bio tem caracteres que não podemos guardar." },
  THEME_UNKNOWN: { field: "theme", message: "Esse tema não existe." },
  SLUG_TOO_SHORT: { field: "slug", message: "O endereço precisa ter pelo menos 3 caracteres." },
  SLUG_TOO_LONG: { field: "slug", message: "O endereço pode ter no máximo 30 caracteres." },
  SLUG_INVALID_CHARACTERS: { field: "slug", message: "Use só letras minúsculas, números e hífen." },
  SLUG_INVALID_HYPHEN: {
    field: "slug",
    message: "O hífen não pode ficar no começo, no fim nem aparecer duas vezes seguidas.",
  },
  SLUG_RESERVED: { field: "slug", message: "Esse endereço é reservado. Escolha outro." },
  SLUG_TAKEN: { field: "slug", message: "Esse endereço já está em uso." },
};

/** Maps an API error code (plus status and Retry-After) to the field and the pt-BR text. */
export function profileMessage(
  code: string | undefined,
  status?: number,
  retryAfterSeconds?: number,
): EditorError {
  if (code && BY_CODE[code]) return BY_CODE[code];
  if (status !== undefined && status >= 500) return SERVER_DOWN;
  return { field: "form", message: collectionMessage(code, status, retryAfterSeconds) };
}

/** Why a slug state coming from the availability check should be shown as an error, in pt-BR. */
export const slugProblem = (reason: string | null | undefined): string => slugReasonMessage(reason);
