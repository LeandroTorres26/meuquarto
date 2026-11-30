"use client";

import { useEffect } from "react";
import { getOwnProfile } from "@/lib/api-client";
import { applyTheme, setThemeSynced, themeSynced } from "@/lib/theme";

/** Faz o tema do site seguir o salvo no perfil (login em outro navegador). Uma vez por carga basta. */
export function ThemeSync() {
  useEffect(() => {
    if (themeSynced()) return;
    setThemeSynced(true);
    getOwnProfile()
      .then((profile) => applyTheme(profile.theme))
      .catch(() => setThemeSynced(false));
  }, []);
  return null;
}
