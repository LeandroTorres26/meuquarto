"use client";

import { useSyncExternalStore } from "react";

// O item aberto fica na URL (?item=): link compartilhado abre, Voltar e Esc fecham,
// sem buscar a página de novo.

const URL_EVENT = "mq:urlchange";

/** True quando esta página empurrou a entrada do histórico (Voltar fecha); false para link compartilhado. */
let pushed = false;

function onPop() {
  pushed = false;
}

function subscribe(onChange: () => void) {
  window.addEventListener("popstate", onPop);
  window.addEventListener("popstate", onChange);
  window.addEventListener(URL_EVENT, onChange);
  return () => {
    window.removeEventListener("popstate", onPop);
    window.removeEventListener("popstate", onChange);
    window.removeEventListener(URL_EVENT, onChange);
  };
}
export const readItemParam = (): string | null =>
  new URLSearchParams(window.location.search).get("item");

export function useItemParam(): string | null {
  return useSyncExternalStore(subscribe, readItemParam, () => null);
}

function notify() {
  window.dispatchEvent(new Event(URL_EVENT));
}

export function pushItem(ref: string) {
  const url = new URL(window.location.href);
  url.searchParams.set("item", ref);
  window.history.pushState(null, "", url.pathname + url.search);
  pushed = true;
  notify();
}

export function dropItem() {
  const url = new URL(window.location.href);
  url.searchParams.delete("item");
  window.history.replaceState(null, "", url.pathname + url.search);
  pushed = false;
  notify();
}

export function closeItem() {
  if (pushed) window.history.back();
  else dropItem();
}
