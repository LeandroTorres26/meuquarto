import { messageFor, networkError } from "./auth-errors";

export type AccountField = "current" | "next" | "confirm" | "form";

export type AccountError = { field: AccountField; message: string };

const WRONG_PASSWORD = "A senha não confere. Confira e tente de novo.";

/** WRONG_PASSWORD vai sob a senha confirmada, as regras de senha sob a nova; o resto é mensagem do form. */
export function accountMessageFor(
  code: string | undefined,
  status?: number,
  retryAfterSeconds?: number,
): AccountError {
  if (code === "WRONG_PASSWORD") return { field: "current", message: WRONG_PASSWORD };
  const mapped = messageFor(code, status, retryAfterSeconds);
  return { field: mapped.field === "password" ? "next" : "form", message: mapped.message };
}

export function confirmationError(newPassword: string, confirmation: string): string | null {
  return newPassword === confirmation ? null : "As senhas não são iguais.";
}

export function accountNetworkError(): AccountError {
  return { field: "form", message: networkError().message };
}
