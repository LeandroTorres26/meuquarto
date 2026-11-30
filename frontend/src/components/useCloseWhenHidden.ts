"use client";

import { useLayoutEffect, type RefObject } from "react";

/**
 * Fecha o <dialog> modal quando a página sai: o Next guarda as páginas visitadas escondidas (Activity)
 * e um diálogo aberto deixaria a próxima página inerte e sem rolagem.
 */
export function useCloseWhenHidden(dialog: RefObject<HTMLDialogElement | null>) {
  useLayoutEffect(() => {
    const element = dialog.current;
    return () => {
      if (element?.open) element.close();
    };
  }, [dialog]);
}
