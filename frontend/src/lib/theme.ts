// Cookie simples (não é segredo) lido por um script no <head>, para definir data-theme
// antes da primeira pintura sem tornar as páginas dinâmicas.

export const THEME_IDS = ["noite", "dia", "locadora", "estufa"] as const;
export type ThemeId = (typeof THEME_IDS)[number];
export const DEFAULT_THEME: ThemeId = "noite";
export const THEME_COOKIE = "mq_theme";

const ONE_YEAR_SECONDS = 365 * 24 * 60 * 60;

export const isThemeId = (value: unknown): value is ThemeId =>
  typeof value === "string" && (THEME_IDS as readonly string[]).includes(value);

export function themeFromCookies(cookies: string | null | undefined): ThemeId {
  for (const part of (cookies ?? "").split(";")) {
    const [name, value] = part.trim().split("=");
    if (name === THEME_COOKIE) return isThemeId(value) ? value : DEFAULT_THEME;
  }
  return DEFAULT_THEME;
}

export function themeCookie(theme: ThemeId | null, secure: boolean): string {
  const value = theme ?? "";
  const maxAge = theme ? ONE_YEAR_SECONDS : 0;
  return `${THEME_COOKIE}=${value}; Path=/; Max-Age=${maxAge}; SameSite=Lax${secure ? "; Secure" : ""}`;
}

/** Roda no <head> antes da primeira pintura. O padrão só aceita um id conhecido inteiro,
então cookie adulterado não põe nada no atributo. */
export const THEME_BOOT_SCRIPT = `(function(){try{var m=document.cookie.match(/(?:^|; )${THEME_COOKIE}=(${THEME_IDS.join("|")})(?:;|$)/);if(m)document.documentElement.setAttribute("data-theme",m[1])}catch(e){}})()`;

export function showTheme(theme: string) {
  document.documentElement.setAttribute("data-theme", isThemeId(theme) ? theme : DEFAULT_THEME);
}

export function applyTheme(theme: string) {
  const id = isThemeId(theme) ? theme : DEFAULT_THEME;
  showTheme(id);
  document.cookie = themeCookie(id, window.location.protocol === "https:");
}

// limpo no logout, para a próxima conta sem recarregar pegar o próprio tema
let synced = false;
export const themeSynced = () => synced;
export const setThemeSynced = (value: boolean) => {
  synced = value;
};

export function forgetTheme() {
  synced = false;
  showTheme(DEFAULT_THEME);
  document.cookie = themeCookie(null, window.location.protocol === "https:");
}
