import { itemClasses, itemStyle, type PublicItem } from "@/lib/profile-view";
import { ItemCover } from "./ItemCover";

// Obras de exemplo com as capas de placeholder do design system, só para perfil vazio.
const SAMPLES: { item: PublicItem; cover: string }[] = [
  {
    item: {
      ref: 1,
      category: "MOVIE",
      title: "Perfect Days",
      artist: null,
      year: 2023,
      imageUrl: null,
      note: null,
    },
    cover: "/covers/c01.svg",
  },
  {
    item: {
      ref: 2,
      category: "BOOK",
      title: "A Guerra dos Tronos",
      artist: null,
      year: 1996,
      imageUrl: null,
      note: null,
    },
    cover: "/covers/c10.svg",
  },
  {
    item: {
      ref: 3,
      category: "MANGA",
      title: "Attack on Titan",
      artist: null,
      year: 2009,
      imageUrl: null,
      note: null,
    },
    cover: "/covers/c06.svg",
  },
];

/** Mini perfil dentro de um wrapper `data-theme`, para o dono ver o tema antes de salvar. */
export function ThemePreview({
  theme,
  name,
  slug,
  bio,
  label,
  items,
}: {
  theme: string;
  name: string;
  slug: string;
  bio: string;
  label: string;
  /** As obras do próprio perfil; vazio mostra os exemplos. */
  items: PublicItem[];
}) {
  const shown: { item: PublicItem; cover?: string }[] =
    items.length > 0 ? items.map((item) => ({ item })) : SAMPLES;
  return (
    <div className="theme-preview profile-themed" data-theme={theme} role="img" aria-label={label}>
      <div aria-hidden="true">
        <p className="mq-profile__slug">meuquarto.com.br/{slug}</p>
        <p className="mq-profile__name">{name}</p>
        {bio ? <p className="mq-profile__bio bio-text">{bio}</p> : null}
        <ul className="shelf" style={{ marginTop: "var(--space-3)" }}>
          {shown.map(({ item, cover }) => (
            <li key={item.ref}>
              <article className={itemClasses(item)} style={itemStyle(item)}>
                <div className="mq-item__link">
                  <ItemCover item={item} localSrc={cover} />
                  <div className="mq-item__meta">
                    <h3 className="mq-item__title">{item.title}</h3>
                  </div>
                </div>
              </article>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}
