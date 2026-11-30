import { CATEGORY_META, finish, safeImageUrl, type PublicItem } from "@/lib/profile-view";
import { CategoryIcon } from "./CategoryIcon";
import { CategoryTag } from "./CategoryTag";

type Props = {
  item: Pick<PublicItem, "ref" | "category" | "title" | "imageUrl" | "note">;
  alt?: string;
  eager?: boolean;
  showTag?: boolean;
  showSlip?: boolean;
  /** Capa de mesma origem do nosso código (arte da landing); nunca dado do usuário ou de provedor. */
  localSrc?: string;
};

/** O CSS fixa a proporção de cada mídia, então o espaço não se mexe quando a imagem chega. Só capas https renderizam. */
export function ItemCover({
  item,
  alt = "",
  eager = false,
  showTag = false,
  showSlip = false,
  localSrc,
}: Props) {
  const meta = CATEGORY_META[item.category];
  const src = localSrc ?? safeImageUrl(item.imageUrl);
  const ribbon = finish(item.ref, item.category)?.kind === "ribbon";
  return (
    <figure className="mq-item__cover">
      {ribbon ? <span className="mq-ribbon" aria-hidden="true" /> : null}
      {meta.shape === "vinyl" ? <span className="mq-record" aria-hidden="true" /> : null}
      {meta.shape === "game" ? (
        <span className="mq-gamebar" aria-hidden="true">
          <CategoryIcon category="GAME" className="mq-icon icon" />
        </span>
      ) : null}
      {src ? (
        // eslint-disable-next-line @next/next/no-img-element -- hotlinked provider covers (ADR 0006), https only
        <img
          className="mq-art"
          src={src}
          alt={alt}
          width={meta.width}
          height={meta.height}
          loading={eager ? "eager" : "lazy"}
          decoding="async"
          referrerPolicy="no-referrer"
        />
      ) : (
        <span
          className="mq-art mq-art--empty"
          role={alt ? "img" : undefined}
          aria-label={alt || undefined}
        >
          <CategoryIcon category={item.category} className="mq-icon icon" />
        </span>
      )}
      {showTag ? <CategoryTag category={item.category} /> : null}
      {showSlip && item.note ? <p className="mq-slip">{item.note}</p> : null}
    </figure>
  );
}
