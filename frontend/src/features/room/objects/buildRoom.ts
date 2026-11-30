import type { Category } from "../../../lib/profile-view";
import { Decor } from "./Decor";
import { Poster } from "./Poster";
import { RecordPlayer } from "./RecordPlayer";
import type { RoomItem, RoomObject } from "./RoomObject";
import { Shelf } from "./Shelf";
import { Tv } from "./Tv";

export type RoomSection = { category: Category; items: readonly RoomItem[] };

function itemsOf(sections: readonly RoomSection[], ...categories: Category[]): RoomItem[] {
  return categories.flatMap((category) =>
    sections.filter((s) => s.category === category).flatMap((s) => s.items),
  );
}

/** Destaques por categoria viram os objetos do quarto, na ordem de desenho. Todo objeto existe mesmo sem itens,
para o quarto ter a mesma forma em todo perfil. */
export function buildRoom(sections: readonly RoomSection[]): RoomObject[] {
  return [
    Decor.room(),
    Poster.wall(itemsOf(sections, "MOVIE", "SERIES")),
    Poster.mural(itemsOf(sections, "ANIME")),
    Shelf.of(itemsOf(sections, "BOOK", "MANGA")),
    RecordPlayer.of(itemsOf(sections, "MUSIC")),
    Tv.of(itemsOf(sections, "GAME")),
  ];
}
