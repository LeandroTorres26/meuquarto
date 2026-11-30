import { OwnerPlatformsInvite } from "@/components/SessionSlots";
import { PlatformMark } from "@/components/PlatformMark";
import { shownPlatformLinks, type PublicPlatformLink } from "@/lib/platforms";

/** As URLs vêm da API (montadas no servidor com o usuário e um modelo fixo por plataforma). Sem vínculos, só o dono vê o convite. */
export function PlatformLinks({
  ownerSlug,
  displayName,
  platforms,
}: {
  ownerSlug: string;
  displayName: string;
  platforms: readonly PublicPlatformLink[];
}) {
  const links = shownPlatformLinks(platforms);
  if (links.length === 0) return <OwnerPlatformsInvite ownerSlug={ownerSlug} />;
  return (
    <nav aria-label={`${displayName} em outras plataformas`}>
      <ul className="mq-profile__links">
        {links.map((link) => (
          <li key={link.platform}>
            <a className="mq-link" href={link.url} target="_blank" rel="noopener noreferrer">
              <PlatformMark platform={link.platform} />
              {link.name}
              <span className="sr"> (abre em nova aba)</span>
            </a>
          </li>
        ))}
      </ul>
    </nav>
  );
}
