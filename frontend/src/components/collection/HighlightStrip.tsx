"use client";

import { ChevronLeft, ChevronRight, Plus, X } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { HighlightCard } from "@/components/profile/HighlightCard";
import {
  focusDirectionAfterMove,
  isFull,
  meterLabel,
  moveId,
  moveTo,
  type Highlight,
} from "@/lib/collection";
import type { Category } from "@/lib/profile-view";

type Props = {
  title: string;
  fullTitle: string;
  items: Highlight[];
  limit: number;
  categoryOf: (item: Highlight) => Category;
  showTags: boolean;
  busy: boolean;
  onReorder: (ids: number[], announcement: string) => void;
  onRemove: (item: Highlight) => void;
  announcement: string;
};

function Meter({ count, limit }: { count: number; limit: number }) {
  return (
    <p className="mq-slots">
      <span className="mq-slots__bar" aria-hidden="true">
        {Array.from({ length: limit }, (_, i) => (
          <span key={i} className={i < count ? undefined : "is-free"} />
        ))}
      </span>
      {meterLabel(count, limit)}
    </p>
  );
}

/** Reordena por arrastar (mouse) ou pelos botões Mover para antes / depois (teclado, toque, leitor de tela). */
export function HighlightStrip({
  title,
  fullTitle,
  items,
  limit,
  categoryOf,
  showTags,
  busy,
  onReorder,
  onRemove,
  announcement,
}: Props) {
  const count = items.length;
  const full = isFull(count, limit);
  const ids = items.map((h) => h.id);
  const list = useRef<HTMLOListElement>(null);
  /** Botão que recebe o foco após mover: a lista re-renderiza, mas o usuário não pode perder o lugar. */
  const refocus = useRef<{ id: number; direction: -1 | 1 } | null>(null);
  const [dragId, setDragId] = useState<number | null>(null);
  const [overId, setOverId] = useState<number | null>(null);

  useEffect(() => {
    const target = refocus.current;
    if (!target || busy) return;
    refocus.current = null;
    const button = list.current?.querySelector<HTMLButtonElement>(
      `[data-move="${target.id}"][data-dir="${target.direction}"]`,
    );
    button?.focus();
  }, [items, busy]);

  function move(item: Highlight, direction: -1 | 1) {
    const next = moveId(ids, item.id, direction);
    if (next === ids) return;
    const index = next.indexOf(item.id);
    refocus.current = { id: item.id, direction: focusDirectionAfterMove(index, count, direction) };
    onReorder(next, `${item.media.title}: posição ${index + 1} de ${count}.`);
  }

  function drop(target: Highlight) {
    const from = ids.indexOf(dragId ?? -1);
    const to = ids.indexOf(target.id);
    setDragId(null);
    setOverId(null);
    const next = moveTo(ids, from, to);
    if (next === ids) return;
    const moved = items[from];
    onReorder(next, `${moved.media.title}: posição ${to + 1} de ${count}.`);
  }

  return (
    <>
      <div className="hl-head">
        <div className="pair-2">
          <h2 id="hl-h" className="t-h2" tabIndex={-1}>
            {title}
          </h2>
          <p className="help">
            Na ordem da parede. Arraste ou use as setas dos botões para mudar a ordem.
          </p>
        </div>
        <Meter count={count} limit={limit} />
      </div>

      {full && (
        <p className="help" id="hl-full">
          <strong>{fullTitle}.</strong> Cabem {limit} destaques; remova um para liberar uma vaga. A
          coleção continua sem limite.
        </p>
      )}

      {count > 0 ? (
        <ol ref={list} className="hl-strip" aria-label="Destaques, na ordem da parede">
          {items.map((item, index) => {
            const name = item.media.title;
            return (
              <li
                key={item.id}
                className={`hl-slot hl-slot--drag${dragId === item.id ? " is-dragging" : ""}${
                  overId === item.id && dragId !== item.id ? " is-over" : ""
                }`}
                draggable={!busy}
                onDragStart={(event) => {
                  event.dataTransfer.effectAllowed = "move";
                  event.dataTransfer.setData("text/plain", String(item.id));
                  setDragId(item.id);
                }}
                onDragOver={(event) => {
                  if (dragId === null) return;
                  event.preventDefault();
                  event.dataTransfer.dropEffect = "move";
                  setOverId(item.id);
                }}
                onDragLeave={() => setOverId((current) => (current === item.id ? null : current))}
                onDrop={(event) => {
                  event.preventDefault();
                  drop(item);
                }}
                onDragEnd={() => {
                  setDragId(null);
                  setOverId(null);
                }}
              >
                <HighlightCard
                  interactive={false}
                  showTag={showTags}
                  item={{
                    ref: item.collectionItemId,
                    category: categoryOf(item),
                    title: name,
                    artist: item.media.artist,
                    year: item.media.year,
                    imageUrl: item.media.imageUrl,
                    note: null,
                  }}
                />
                <div className="hl-ctrl">
                  <button
                    type="button"
                    className="ib"
                    data-move={item.id}
                    data-dir="-1"
                    aria-label={`Mover ${name} para antes`}
                    disabled={busy || index === 0}
                    onClick={() => move(item, -1)}
                  >
                    <ChevronLeft className="icon" aria-hidden="true" />
                  </button>
                  <button
                    type="button"
                    className="ib"
                    data-move={item.id}
                    data-dir="1"
                    aria-label={`Mover ${name} para depois`}
                    disabled={busy || index === count - 1}
                    onClick={() => move(item, 1)}
                  >
                    <ChevronRight className="icon" aria-hidden="true" />
                  </button>
                  <button
                    type="button"
                    className="ib ib--danger"
                    aria-label={`Remover ${name} dos destaques`}
                    disabled={busy}
                    onClick={() => onRemove(item)}
                  >
                    <X className="icon" aria-hidden="true" />
                  </button>
                </div>
              </li>
            );
          })}
          {!full && (
            <li className="hl-slot">
              <a className="mq-slot hl-empty" href="#coll-h">
                <Plus className="icon" aria-hidden="true" />
                <span>Destaque um item da coleção</span>
              </a>
            </li>
          )}
        </ol>
      ) : (
        <div className="cat-empty">
          <p className="t-sm">
            Nenhum destaque ainda. O perfil mostra os destaques; escolha na coleção abaixo.
          </p>
        </div>
      )}
      <p className="sr" role="status" aria-live="polite">
        {announcement}
      </p>
    </>
  );
}
