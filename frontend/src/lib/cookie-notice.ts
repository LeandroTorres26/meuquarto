// localStorage pode faltar ou lançar erro (janela privada), então o aviso apenas volta a aparecer.

export const COOKIE_NOTICE_KEY = "mq-cookies";
const ACKNOWLEDGED = "ok";

type ReadableStorage = Pick<Storage, "getItem">;
type WritableStorage = Pick<Storage, "setItem">;

export function forcesCookieNotice(search: string): boolean {
  return new URLSearchParams(search).get("cookies") === "1";
}

export function shouldShowCookieNotice(storage: ReadableStorage | null, search = ""): boolean {
  if (forcesCookieNotice(search)) return true;
  try {
    return storage?.getItem(COOKIE_NOTICE_KEY) !== ACKNOWLEDGED;
  } catch {
    return true;
  }
}

export function acknowledgeCookieNotice(storage: WritableStorage | null): void {
  try {
    storage?.setItem(COOKIE_NOTICE_KEY, ACKNOWLEDGED);
  } catch {
    // sem storage o aviso volta na próxima visita
  }
}

export function browserStorage(): Storage | null {
  try {
    return window.localStorage;
  } catch {
    return null;
  }
}
