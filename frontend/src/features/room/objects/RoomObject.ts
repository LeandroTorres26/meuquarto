import { boundsOf, type Bounds3, type Box, type Face, type FaceTexture, type Point3 } from "../box";
import { safeImageUrl, type Category } from "../../../lib/profile-view";

export type RoomItem = {
  ref: number;
  category: Category;
  title: string;
  artist: string | null;
  year: number | null;
  imageUrl: string | null;
};

export type SceneActions = {
  select(id: string): void;
  reveal(id: string): void;
};

export type RoomView = {
  lamp: boolean;
  revealed: string | null;
};
export const DEFAULT_VIEW: RoomView = { lamp: true, revealed: null };

type SolidOptions = {
  only?: readonly Face[];
  flat?: boolean;
  textures?: Partial<Record<Face, FaceTexture>>;
};

/** Base abstrata de tudo no quarto: a cena só fala com este tipo (boxes, anchor, onSelect), sem perguntar a subclasse. */
export abstract class RoomObject {
  protected constructor(
    readonly id: string,
    readonly label: string,
    readonly title: string,
    readonly subtitle: string,
    readonly items: readonly RoomItem[],
  ) {}

  /** Cada subclasse monta suas caixas. */
  abstract boxes(view: RoomView): Box[];

  /** Padrão: o meio do topo do objeto. */
  anchor(): Point3 {
    const b = this.bounds();
    return { x: (b.x0 + b.x1) / 2, y: b.y1, z: (b.z0 + b.z1) / 2 };
  }

  /** Decoração responde false e não ganha rótulo. */
  isSelectable(): boolean {
    return true;
  }

  /** Padrão só seleciona; subclasses podem acrescentar. */
  onSelect(actions: SceneActions): void {
    actions.select(this.id);
  }

  bounds(): Bounds3 {
    return boundsOf(this.boxes(DEFAULT_VIEW));
  }

  has(ref: number): boolean {
    return this.items.some((item) => item.ref === ref);
  }

  protected solid(
    x0: number,
    x1: number,
    y0: number,
    y1: number,
    z0: number,
    z1: number,
    color: string,
    options: SolidOptions = {},
  ): Box {
    return {
      x0,
      x1,
      y0,
      y1,
      z0,
      z1,
      color,
      group: this.isSelectable() ? this.id : "",
      ...options,
    };
  }

  protected cover(item: RoomItem | undefined, frame?: string): FaceTexture {
    const image = item ? safeImageUrl(item.imageUrl) : null;
    const border = frame;
    return image ? { image, border } : { background: PAPER, border };
  }
}

export const PAPER = "hsl(40 59% 86%)";

export function pickBy<T>(ref: number, options: readonly T[]): T {
  const mixed = Math.imul(ref | 0, 2654435761) >>> 0;
  return options[mixed % options.length];
}
