import { CategoryTag } from "@/components/profile/CategoryTag";
import type { ProviderInfo } from "@/lib/linked-accounts";

export function ProviderTags({ provider }: { provider: ProviderInfo }) {
  return (
    <span className="row">
      {provider.categories.map((category) => (
        <CategoryTag key={category} category={category} />
      ))}
    </span>
  );
}
