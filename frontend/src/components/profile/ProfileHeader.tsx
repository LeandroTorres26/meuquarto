import { DoorOpen } from "lucide-react";
import Link from "next/link";
import { countLabel, visibleSections, type PublicProfileData } from "@/lib/profile-view";
import { CategoryTag } from "./CategoryTag";
import { CopyLinkButton } from "./CopyLinkButton";
import { PlatformLinks } from "./PlatformLinks";

/** Public host shown in the address line; the copy button uses the real origin of the page. */
const PUBLIC_HOST = "meuquarto.com.br";

/**
 * ProfileHeader (design system): taped polaroid with the initial of the name (there are no profile photos in the P2),
 * slug, name and bio. The handwritten tagline of the prototype is not built: the profile has no
 * data for it (docs/data-model.md). The stickers show how many works each category holds. "Ver quarto"
 * opens the room (S5); it is not prefetched, so the profile never pays for the room.
 */
export function ProfileHeader({ profile }: { profile: PublicProfileData }) {
  const sections = visibleSections(profile.categories);
  return (
    <header className="mq-profile">
      <div className="mq-polaroid">
        <span className="mq-tape" aria-hidden="true" />
        <div
          className="mq-art mq-art--initial"
          role="img"
          aria-label={`${profile.displayName}, sem foto`}
        >
          {Array.from(profile.displayName)[0]?.toUpperCase() ?? "?"}
        </div>
      </div>
      <div style={{ minWidth: 0 }}>
        <p className="mq-profile__slug">
          {PUBLIC_HOST}/{profile.slug}
        </p>
        <h1 className="mq-profile__name">{profile.displayName}</h1>
        {profile.bio ? <p className="mq-profile__bio bio-text">{profile.bio}</p> : null}
        {sections.length > 0 ? (
          <ul className="mq-profile__tags" aria-label="Itens por categoria">
            {sections.map((section) => (
              <li key={section.category}>
                <CategoryTag category={section.category} count={section.total} />
                <span className="sr"> ({countLabel(section.category, section.total)})</span>
              </li>
            ))}
          </ul>
        ) : null}
        <div className="mq-profile__actions">
          <CopyLinkButton slug={profile.slug} />
          <Link
            href={`/${encodeURIComponent(profile.slug)}/quarto`}
            prefetch={false}
            className="mq-btn mq-btn--secondary"
          >
            <DoorOpen className="icon" aria-hidden="true" />
            Ver quarto
          </Link>
        </div>
        <PlatformLinks
          ownerSlug={profile.slug}
          displayName={profile.displayName}
          platforms={profile.platforms}
        />
      </div>
    </header>
  );
}
