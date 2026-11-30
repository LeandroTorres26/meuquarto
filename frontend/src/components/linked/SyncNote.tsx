import { Link as LinkIcon, RefreshCw } from "lucide-react";
import { syncNote, type ProviderInfo } from "@/lib/linked-accounts";

export function SyncNote({ provider }: { provider: ProviderInfo }) {
  const { lead, text } = syncNote(provider);
  const Icon = provider.syncs ? RefreshCw : LinkIcon;
  return (
    <p className="t-cap sync-note region__note">
      <Icon className="icon" aria-hidden="true" />
      <span>
        <strong>{lead}</strong> {text}
      </span>
    </p>
  );
}
