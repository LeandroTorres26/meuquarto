// Caixa em unidades do quarto, desenhada como até cinco faces CSS. Funções puras.
// Eixos: x para a direita, y para cima, z para o espectador; 1 unidade = 1 px CSS.

export type Face = "front" | "back" | "right" | "left" | "top";

export type FaceTexture = {
  background?: string;
  /** Só capa https da API (safeImageUrl), nunca HTML cru do provedor. */
  image?: string;
  border?: string;
  borderRadius?: string;
};

export type Box = {
  x0: number;
  x1: number;
  y0: number;
  y1: number;
  z0: number;
  z1: number;
  color: string;
  group: string;
  only?: readonly Face[];
  flat?: boolean;
  textures?: Partial<Record<Face, FaceTexture>>;
};

export type Bounds3 = { x0: number; x1: number; y0: number; y1: number; z0: number; z1: number };
export type Point3 = { x: number; y: number; z: number };

export const FACE_SHADE: Record<Face, number> = {
  front: 0.06,
  back: 0.3,
  right: 0.18,
  left: 0.12,
  top: 0,
};
export const LAMP_OFF_DIM = 0.3;
const MAX_SHADE = 0.85;

/** Tamanho de autoria do mundo: o DOM é desenhado 3x maior e a câmera reduz (camera.ts),
para o navegador não ampliar o bitmap e pixelar as capas. */
export const RASTER_SCALE = 3;

export function scalePx(css: string): string {
  return css.replace(
    /(-?\d*\.?\d+)px/g,
    (_, n: string) => `${+(parseFloat(n) * RASTER_SCALE).toFixed(3)}px`,
  );
}

export const FACES: readonly Face[] = ["front", "back", "right", "left", "top"];

export type FaceGeometry = {
  face: Face;
  width: number;
  height: number;
  left: number;
  top: number;
  transform: string;
  shade: number;
};

export function boxTransform(box: Box): string {
  const cx = (box.x0 + box.x1) / 2;
  const cy = (box.y0 + box.y1) / 2;
  const cz = (box.z0 + box.z1) / 2;
  return `translate3d(${cx}px,${-cy}px,${cz}px)`;
}

export function faceGeometry(box: Box, lampOn: boolean): FaceGeometry[] {
  const w = box.x1 - box.x0;
  const h = box.y1 - box.y0;
  const d = box.z1 - box.z0;
  const dim = lampOn ? 0 : LAMP_OFF_DIM;
  const defs: Array<[Face, number, number, string]> = [
    ["front", w, h, `translateZ(${d / 2}px)`],
    ["back", w, h, `rotateY(180deg) translateZ(${d / 2}px)`],
    ["right", d, h, `rotateY(90deg) translateZ(${w / 2}px)`],
    ["left", d, h, `rotateY(-90deg) translateZ(${w / 2}px)`],
    ["top", w, d, `rotateX(90deg) translateZ(${h / 2}px)`],
  ];
  return defs
    .filter(([face]) => !box.only || box.only.includes(face))
    .map(([face, width, height, transform]) => ({
      face,
      width,
      height,
      left: -width / 2,
      top: -height / 2,
      transform,
      shade: Math.min(MAX_SHADE, (box.flat ? 0 : FACE_SHADE[face]) + dim),
    }));
}

export function boundsOf(boxes: readonly Box[]): Bounds3 {
  const b: Bounds3 = {
    x0: Infinity,
    x1: -Infinity,
    y0: Infinity,
    y1: -Infinity,
    z0: Infinity,
    z1: -Infinity,
  };
  for (const box of boxes) {
    b.x0 = Math.min(b.x0, box.x0);
    b.x1 = Math.max(b.x1, box.x1);
    b.y0 = Math.min(b.y0, box.y0);
    b.y1 = Math.max(b.y1, box.y1);
    b.z0 = Math.min(b.z0, box.z0);
    b.z1 = Math.max(b.z1, box.z1);
  }
  return b;
}

export function faceCount(boxes: readonly Box[]): number {
  return boxes.reduce((sum, box) => sum + (box.only ? box.only.length : FACES.length), 0);
}
