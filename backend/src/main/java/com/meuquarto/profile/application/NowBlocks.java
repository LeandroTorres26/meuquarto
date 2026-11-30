package com.meuquarto.profile.application;

import com.meuquarto.media.application.MediaSummaries;
import com.meuquarto.profile.application.PublicProfile.NowItem;
import com.meuquarto.profile.domain.CollectionItem;
import com.meuquarto.profile.domain.NowBlock;
import com.meuquarto.profile.domain.NowBlock.Shown;
import com.meuquarto.profile.domain.NowEntry;
import com.meuquarto.profile.domain.NowMode;
import com.meuquarto.profile.domain.NowSource;
import com.meuquarto.profile.infra.CollectionItemRepository;
import com.meuquarto.shared.domain.MediaCategory;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/**
 * Decide o que o "Agora" mostra por categoria (BR-06) com dados locais; descarta o que o público não vê
 * (oculto, adulto).
 */
@Component
class NowBlocks {

    private static final int CANDIDATES_PER_CATEGORY = 10;

    private final CollectionItemRepository items;
    private final MediaSummaries summaries;

    NowBlocks(CollectionItemRepository items, MediaSummaries summaries) {
        this.items = items;
        this.summaries = summaries;
    }

    Map<MediaCategory, NowItem> resolve(long profileId, List<NowEntry> storedEntries) {
        Map<MediaCategory, NowEntry> entries = new EnumMap<>(MediaCategory.class);
        storedEntries.forEach(entry -> entries.put(entry.category(), entry));

        Map<Long, CollectionItem> known = new HashMap<>();
        List<Long> pinnedIds = storedEntries.stream().filter(entry -> entry.mode() == NowMode.PINNED)
                .map(NowEntry::collectionItemId).toList();
        items.findAllById(pinnedIds).stream().filter(item -> item.profileId() == profileId && !item.hidden())
                .forEach(item -> known.put(item.id(), item));

        Map<MediaCategory, List<CollectionItem>> candidates = new EnumMap<>(MediaCategory.class);
        for (MediaCategory category : MediaCategory.values()) {
            NowEntry entry = entries.get(category);
            boolean hidden = entry != null && entry.mode() == NowMode.HIDDEN;
            if (!hidden && NowBlock.hasAutomaticSource(category)) {
                List<CollectionItem> found = items.findVisibleSynced(profileId, category,
                        PageRequest.of(0, CANDIDATES_PER_CATEGORY));
                candidates.put(category, found);
                found.forEach(item -> known.put(item.id(), item));
            }
        }

        // BR-08: o módulo media descarta obras adultas.
        Set<Long> allowedMedia = new HashSet<>(summaries.publicIds(
                known.values().stream().map(CollectionItem::mediaItemId).distinct().toList(), "", null));

        Map<MediaCategory, Shown> shown = new EnumMap<>(MediaCategory.class);
        for (MediaCategory category : MediaCategory.values()) {
            NowEntry entry = entries.get(category);
            CollectionItem pinned = entry != null && entry.mode() == NowMode.PINNED
                    ? known.get(entry.collectionItemId()) : null;
            boolean pinnedShowable = pinned != null && allowedMedia.contains(pinned.mediaItemId());
            Optional<Long> latest = candidates.getOrDefault(category, List.of()).stream()
                    .filter(item -> allowedMedia.contains(item.mediaItemId()))
                    .map(CollectionItem::id).findFirst();
            NowBlock.shown(category, entry, pinnedShowable, latest).ifPresent(s -> shown.put(category, s));
        }

        Map<Long, MediaSummaries.Summary> media = summaries.byId(shown.values().stream()
                .map(s -> known.get(s.collectionItemId()).mediaItemId()).toList());
        Map<MediaCategory, NowItem> result = new EnumMap<>(MediaCategory.class);
        for (Map.Entry<MediaCategory, Shown> found : shown.entrySet()) {
            MediaCategory category = found.getKey();
            Shown s = found.getValue();
            CollectionItem item = known.get(s.collectionItemId());
            result.put(category, nowItem(item, s.source(), media.get(item.mediaItemId())));
        }
        return result;
    }

    private static NowItem nowItem(CollectionItem item, NowSource source, MediaSummaries.Summary media) {
        if (source == NowSource.MANUAL) {
            return new NowItem(item.id(), item.category(), media.title(), media.artist(), media.year(), media.imageUrl(),
                    NowSource.MANUAL.name(), null, true);
        }
        return new NowItem(item.id(), item.category(), media.title(), media.artist(), media.year(), media.imageUrl(),
                item.syncedProvider().orElse(NowSource.AUTO.name()), item.lastActivityAt(), item.inProgress());
    }
}
