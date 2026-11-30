import type { RoomObject } from "./objects/RoomObject";

/** Um <button> real por objeto numa camada acima da árvore 3D, para as paredes não cobrirem.
Os ocultos deixam o ponteiro passar mas continuam na ordem do Tab. */
export function LabelLayer({
  objects,
  shown,
  selected,
  registerPin,
  onPick,
  onFocusChange,
}: {
  objects: readonly RoomObject[];
  shown: ReadonlySet<string>;
  selected: string | null;
  registerPin: (id: string, el: HTMLElement | null) => void;
  onPick: (id: string) => void;
  onFocusChange: (id: string | null) => void;
}) {
  return (
    <div>
      {objects.map((object) => (
        <div key={object.id} className="pin-anchor" ref={(el) => registerPin(object.id, el)}>
          <button
            type="button"
            className={shown.has(object.id) ? "room-pin is-shown" : "room-pin"}
            data-k={object.id}
            aria-pressed={selected === object.id}
            onClick={() => onPick(object.id)}
            onFocus={() => onFocusChange(object.id)}
            onBlur={() => onFocusChange(null)}
          >
            <span className="room-pin__label">{object.label}</span>
            <span className="room-pin__dot" aria-hidden="true" />
          </button>
        </div>
      ))}
    </div>
  );
}
