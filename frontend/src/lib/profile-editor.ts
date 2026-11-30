import { collectionMessage } from "./collection";
import { slugReasonMessage } from "./auth-errors";

export type OwnProfile = {
  slug: string;
  displayName: string;
  bio: string;
  theme: string;
  themes: string[];
};

export type ProfileChange = { displayName: string; bio: string; slug: string; theme: string };

// Mesmos limites do backend (DisplayName, Bio); quem aplica é o servidor.
export const NAME_MAX = 40;
export const BIO_MAX = 160;

export const THEME_LABELS: Record<string, string> = {
  noite: "Noite",
  dia: "Dia",
  locadora: "Locadora",
  estufa: "Estufa",
};

/** Conta como o servidor: por code points, então um emoji vale um. */
export const charCount = (text: string): number => Array.from(text).length;

export type EditorField = "name" | "bio" | "slug" | "theme" | "form";
/** `retry` é true quando repetir o pedido pode funcionar (servidor reiniciando, conexão caiu). */
export type EditorError = { field: EditorField; message: string; retry?: boolean };

export const SERVER_DOWN: EditorError = {
  field: "form",
  message: "O servidor não respondeu agora. Pode ser só um reinício rápido: tente de novo.",
  retry: true,
};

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

export function profileMessage(
  code: string | undefined,
  status?: number,
  retryAfterSeconds?: number,
): EditorError {
  if (code && BY_CODE[code]) return BY_CODE[code];
  if (status !== undefined && status >= 500) return SERVER_DOWN;
  return { field: "form", message: collectionMessage(code, status, retryAfterSeconds) };
}

export const slugProblem = (reason: string | null | undefined): string => slugReasonMessage(reason);
