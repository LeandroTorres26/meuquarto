"use client";

import dynamic from "next/dynamic";
import type { ComponentProps } from "react";

// Carregado só nesta página (chunk próprio) e só no navegador: mede a janela,
// então o servidor manda um placeholder.
const RoomScene = dynamic(() => import("./RoomScene"), {
  ssr: false,
  loading: () => (
    <div className="page room" aria-busy="true">
      <p className="t-sm" role="status" style={{ padding: "var(--l4)" }}>
        Carregando o quarto…
      </p>
    </div>
  ),
});

export function RoomLoader(props: ComponentProps<typeof RoomScene>) {
  return <RoomScene {...props} />;
}
