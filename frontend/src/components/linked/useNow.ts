"use client";

import { useEffect, useState } from "react";

/** Começa do instante em que o servidor renderizou (`initial`), para a 1ª renderização do cliente bater com o HTML. */
export function useNow(initial: number, everyMs = 15_000): number {
  const [now, setNow] = useState(initial);
  useEffect(() => {
    const id = window.setInterval(() => setNow(Date.now()), everyMs);
    return () => window.clearInterval(id);
  }, [everyMs]);
  return now;
}
