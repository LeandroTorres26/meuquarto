import { CATEGORY_META, safeImageUrl, type PublicNowItem } from "@/lib/profile-view";
import { nowStatus, nowVerb } from "@/lib/now";
import { CategoryIcon } from "./CategoryIcon";

/** `serverNow` vem pronto para o tempo relativo ser calculado uma vez, no servidor. O bloco some se nenhuma entrada restar. */
export function NowBlock({ items, serverNow }: { items: PublicNowItem[]; serverNow: number }) {
  if (items.length === 0) return null;
  return (
    <aside className="now" aria-labelledby="agora-h">
      <h2 id="agora-h" className="t-h3">
        Agora
      </h2>
      <ul className="list">
        {items.map((item) => {
          const src = safeImageUrl(item.imageUrl);
          const square = CATEGORY_META[item.category].shape === "vinyl";
          return (
            <li className="mq-now" key={item.ref}>
              {src ? (
                // eslint-disable-next-line @next/next/no-img-element -- hotlinked provider covers (ADR 0006), https only
                <img
                  className={square ? "thumb thumb--sq" : "thumb"}
                  src={src}
                  alt=""
                  loading="lazy"
                  decoding="async"
                  referrerPolicy="no-referrer"
                />
              ) : (
                <span className={square ? "thumb thumb--sq" : "thumb"} aria-hidden="true">
                  <CategoryIcon category={item.category} className="mq-icon icon" />
                </span>
              )}
              <div className="grow">
                <p className="mq-now__kicker">
                  <span className="mq-now__lamp" aria-hidden="true" />
                  {nowVerb(item.category, item.inProgress)}
                </p>
                <p className="mq-now__title">
                  <a
                    className="mq-now__link"
                    href={`?item=${item.ref}`}
                    data-item-ref={item.ref}
                    data-item-category={item.category}
                  >
                    {item.title}
                  </a>
                </p>
                <p className="mq-now__status">{nowStatus(item.source, item.at, serverNow)}</p>
              </div>
            </li>
          );
        })}
      </ul>
    </aside>
  );
}
