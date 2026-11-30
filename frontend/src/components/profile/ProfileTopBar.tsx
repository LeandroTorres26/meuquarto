import { SessionLogo } from "@/components/SessionLogo";
import { SessionActions, type OwnerSlug } from "@/components/SessionActions";

export function ProfileTopBar({ ownerSlug }: { ownerSlug?: OwnerSlug }) {
  return (
    <header className="topbar">
      <div className="wrap topbar__in">
        <SessionLogo />
        <SessionActions ownerSlug={ownerSlug} />
      </div>
    </header>
  );
}
