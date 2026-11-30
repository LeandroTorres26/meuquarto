import { Star } from "lucide-react";
import { byline, itemClasses, itemLabel, itemStyle, type PublicItem } from "@/lib/profile-view";
import { ItemCover } from "./ItemCover";

/** O link é `?item={ref}`: o ItemDialog intercepta o clique; sem JavaScript é um link comum para a mesma página. */
export function HighlightCard({
  item,
  showTag = false,
  eager = false,
  interactive = true,
  highlighted = false,
  href,
}: {
  item: PublicItem;
  showTag?: boolean;
  eager?: boolean;
  /** Falso no painel: o card é só prévia, então a caixa não é link. */
  interactive?: boolean;
  highlighted?: boolean;
  href?: string;
}) {
  const line = byline(item.artist, item.year);
  const body = (
    <>
      <ItemCover item={item} showTag={showTag} showSlip eager={eager} />
      <div className="mq-item__meta">
        <h3 className="mq-item__title">{item.title}</h3>
        {line ? <p className="mq-item__sub">{line}</p> : null}
        {highlighted ? (
          <span className="hl-seal">
            <Star className="icon" aria-hidden="true" />
            Destaque
          </span>
        ) : null}
      </div>
    </>
  );
  return (
    <article className={itemClasses(item)} style={itemStyle(item)}>
      {interactive ? (
        <a
          className="mq-item__link"
          href={href ?? `?item=${item.ref}`}
          data-item-ref={item.ref}
          data-item-category={item.category}
          aria-label={highlighted ? `${itemLabel(item)}, destaque` : itemLabel(item)}
        >
          {body}
        </a>
      ) : (
        <div className="mq-item__link">{body}</div>
      )}
    </article>
  );
}
