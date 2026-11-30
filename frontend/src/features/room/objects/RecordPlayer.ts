import type { Box, Point3 } from "../box";
import { PALETTE } from "../palette";
import { RoomObject, type RoomItem, type RoomView, type SceneActions } from "./RoomObject";

const CRATE = [
  [76, 140],
  [70, 152],
  [62, 164],
] as const;
const LIFT = 14;

const SPEAKER = [
  "radial-gradient(circle at 50% 28%,hsl(240 7% 86%) 0 8px,hsl(235 21% 21%) 8px 12px,transparent 12px)",
  "radial-gradient(circle at 50% 66%,hsl(240 7% 86%) 0 11px,hsl(235 21% 21%) 11px 15px,transparent 15px)",
  PALETTE.speaker,
].join(",");

/** Subclasse de RoomObject: vitrola com caixa de discos. Sobrescreve onSelect para erguer a capa da frente. */
export class RecordPlayer extends RoomObject {
  private constructor(items: readonly RoomItem[]) {
    super("vitrola", "Vitrola", "Vitrola e discos", "Música", items);
  }

  static of(items: readonly RoomItem[]): RecordPlayer {
    return new RecordPlayer(items);
  }

  override onSelect(actions: SceneActions): void {
    super.onSelect(actions);
    actions.reveal(this.id);
  }

  override boxes(view: RoomView): Box[] {
    const lifted = view.revealed === this.id;
    const boxes: Box[] = [
      this.solid(-198, -110, 74, 80, -62, 92, "hsl(34 61% 77%)"),
      ...[
        [-196, -58],
        [-116, -58],
        [-196, 86],
        [-116, 86],
      ].map(([x, z]) => this.solid(x, x + 4, 0, 74, z, z + 4, PALETTE.dark)),
      this.solid(-182, -124, 80, 92, -44, 20, PALETTE.woodDark),
      this.solid(-174, -132, 92, 94, -36, 6, PALETTE.vinyl, {
        only: ["top"],
        flat: true,
        textures: {
          top: {
            background:
              "radial-gradient(circle,var(--brand) 0 14%,hsl(240 13% 5%) 15% 18%,transparent 18%),repeating-radial-gradient(circle,hsl(240 9% 10%) 0 2px,hsl(240 13% 5%) 2px 4px)",
            borderRadius: "50%",
          },
        },
      }),
      this.solid(-130, -127, 94, 98, -30, 4, PALETTE.grey),
      this.solid(-190, -150, 80, 84, 40, 84, PALETTE.vinyl, {
        textures: { top: this.cover(this.items[0]) },
      }),
      this.solid(-194, -160, 0, 112, -112, -82, PALETTE.speaker, {
        textures: { right: { background: SPEAKER } },
      }),
      this.solid(-194, -160, 0, 112, 104, 134, PALETTE.speaker, {
        textures: { right: { background: SPEAKER } },
      }),
      this.solid(-150, -80, 0, 34, 132, 182, PALETTE.wood),
    ];
    const inCrate = Math.min(CRATE.length, Math.max(0, this.items.length - 1));
    CRATE.slice(0, inCrate).forEach(([top, z], slot) => {
      const album = this.items[slot + 1];
      const lift = lifted && slot === inCrate - 1 ? LIFT : 0;
      boxes.push(
        this.solid(-146, -84, 20 + lift, top + lift, z, z + 3, PALETTE.cream, {
          only: ["front", "top"],
          textures: { front: this.cover(album) },
        }),
      );
    });
    return boxes;
  }

  override anchor(): Point3 {
    return { x: -150, y: 128, z: 0 };
  }
}
