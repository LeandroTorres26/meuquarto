import { memo, useMemo, type CSSProperties } from "react";
import { RASTER_SCALE, boxTransform, faceGeometry, scalePx, type Box } from "./box";
import type { RoomObject } from "./objects/RoomObject";

function faceStyle(
  box: Box,
  lamp: boolean,
  face: ReturnType<typeof faceGeometry>[number],
): CSSProperties {
  const texture = box.textures?.[face.face];
  return {
    left: face.left * RASTER_SCALE,
    top: face.top * RASTER_SCALE,
    width: face.width * RASTER_SCALE,
    height: face.height * RASTER_SCALE,
    transform: scalePx(face.transform),
    background: scalePx(texture?.background ?? box.color),
    border: texture?.border ? scalePx(texture.border) : undefined,
    borderRadius: texture?.borderRadius ? scalePx(texture.borderRadius) : undefined,
    // o brilho é --fc-glow (site.css); a capa nunca passa por filter, que achataria o raster
    boxShadow:
      face.shade > 0
        ? `var(--fc-glow,0 0 0 0 transparent),inset 0 0 0 9999px hsl(240 33% 5% / ${face.shade.toFixed(2)})`
        : "var(--fc-glow,0 0 0 0 transparent)",
  };
}

function BoxView({ box, lamp, lit }: { box: Box; lamp: boolean; lit: boolean }) {
  return (
    <div
      className={lit ? "bx is-lit" : "bx"}
      data-g={box.group || undefined}
      style={{ transform: scalePx(boxTransform(box)) }}
    >
      {faceGeometry(box, lamp).map((face) => {
        const image = box.textures?.[face.face]?.image;
        return (
          <div key={face.face} className="fc" style={faceStyle(box, lamp, face)}>
            {image ? (
              // eslint-disable-next-line @next/next/no-img-element -- hotlinked provider cover (ADR 0006), https only
              <img src={image} alt="" draggable={false} referrerPolicy="no-referrer" />
            ) : null}
          </div>
        );
      })}
    </div>
  );
}

/** Um objeto do quarto como suas caixas: chama `boxes(view)` sem checar o tipo,
o mesmo componente desenha parede, estante e TV. */
export const ObjectView = memo(function ObjectView({
  object,
  lamp,
  revealed,
  lit,
}: {
  object: RoomObject;
  lamp: boolean;
  revealed: boolean;
  lit: boolean;
}) {
  const boxes = useMemo(
    () => object.boxes({ lamp, revealed: revealed ? object.id : null }),
    [object, lamp, revealed],
  );
  return (
    <>
      {boxes.map((box, index) => (
        <BoxView key={index} box={box} lamp={lamp} lit={lit} />
      ))}
    </>
  );
});
