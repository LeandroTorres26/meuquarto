package com.meuquarto.profile.application;

import com.meuquarto.media.application.MediaSnapshots;
import com.meuquarto.media.application.MediaSummaries;
import com.meuquarto.profile.domain.CollectionException;
import com.meuquarto.profile.domain.CollectionException.Problem;
import com.meuquarto.profile.domain.CollectionItem;
import com.meuquarto.profile.domain.CollectionSort;
import com.meuquarto.profile.domain.HighlightList;
import com.meuquarto.profile.domain.ItemSource;
import com.meuquarto.profile.domain.Profile;
import com.meuquarto.profile.infra.CollectionItemRepository;
import com.meuquarto.profile.infra.HighlightListRepository;
import com.meuquarto.profile.infra.ItemRef;
import com.meuquarto.profile.infra.NowEntryRepository;
import com.meuquarto.profile.infra.ProfileRepository;
import com.meuquarto.shared.domain.MediaCategory;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** Coleção do dono. Item de outro dono se comporta como item inexistente. */
@Service
public class ProfileCollection {

    public static final int MAX_PAGE_SIZE = 50;

    private final ProfileRepository profiles;
    private final CollectionItemRepository items;
    private final HighlightListRepository highlightLists;
    private final NowEntryRepository nowEntries;
    private final MediaSnapshots snapshots;
    private final MediaSummaries summaries;
    private final TransactionTemplate transaction;
    private final Clock clock = Clock.systemUTC();

    public ProfileCollection(ProfileRepository profiles, CollectionItemRepository items,
            HighlightListRepository highlightLists, NowEntryRepository nowEntries, MediaSnapshots snapshots, MediaSummaries summaries,
            PlatformTransactionManager transactionManager) {
        this.profiles = profiles;
        this.items = items;
        this.highlightLists = highlightLists;
        this.nowEntries = nowEntries;
        this.snapshots = snapshots;
        this.summaries = summaries;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /**
     * O catálogo (lento e externo) é chamado antes de abrir a transação. Adicionar obra já existente devolve o
     * item (BR-07).
     */
    public AddResult add(long userId, MediaCategory category, String externalId) {
        long profileId = profileIdOf(userId);
        MediaSnapshots.Snapshot work = snapshots.snapshotFromCatalog(category, externalId)
                .orElseThrow(() -> new CollectionException(Problem.CATALOG_UNAVAILABLE));
        if (work.adult()) {
            throw new CollectionException(Problem.ADULT_NOT_ALLOWED);
        }
        return transaction.execute(status -> {
            Profile profile = profiles.lockById(profileId).orElseThrow(() -> new CollectionException(Problem.ITEM_NOT_FOUND));
            Instant now = clock.instant();
            Optional<CollectionItem> existing = items.findByProfileIdAndMediaItemId(profileId, work.id());
            if (existing.isPresent()) {
                existing.get().addAgainByHand(now);
                return new AddResult(view(items.saveAndFlush(existing.get())), false);
            }
            CollectionItem created = CollectionItem.addedManually(profileId, work.id(), work.category(), now);
            return new AddResult(view(items.saveAndFlush(created)), true);
        });
    }

    @Transactional
    public void recordSyncedItem(long profileId, MediaCategory category, long mediaItemId, String provider,
            Long linkedAccountId) {
        recordSyncedItem(profileId, category, mediaItemId, provider, linkedAccountId, clock.instant(), false);
    }

    /**
     * Usado pelo sync (BR-10): item novo nasce visível; existente só atualiza fonte e atividade (o maior
     * tempo, então repetir não muda nada). Oculto continua oculto.
     */
    @Transactional
    public void recordSyncedItem(long profileId, MediaCategory category, long mediaItemId, String provider,
            Long linkedAccountId, Instant occurredAt, boolean inProgress) {
        Profile profile = profiles.lockById(profileId).orElseThrow(() -> new CollectionException(Problem.ITEM_NOT_FOUND));
        Instant now = clock.instant();
        Optional<CollectionItem> existing = items.findByProfileIdAndMediaItemId(profileId, mediaItemId);
        if (existing.isPresent()) {
            existing.get().seenBySync(provider, linkedAccountId, occurredAt, now, inProgress);
            items.saveAndFlush(existing.get());
        } else {
            items.saveAndFlush(CollectionItem.foundBySync(profileId, mediaItemId, category, provider, linkedAccountId,
                    occurredAt, now, inProgress));
        }
    }

    /**
     * FR-16: ao desvincular a conta saem os itens que ela trouxe, exceto os destacados ou com nota, que viram
     * manuais.
     */
    @Transactional
    public void releaseLinkedAccount(long profileId, long linkedAccountId) {
        Profile profile = profiles.lockById(profileId).orElseThrow(() -> new CollectionException(Problem.ITEM_NOT_FOUND));
        Instant now = clock.instant();
        for (CollectionItem item : items.findFromAccount(profileId, linkedAccountId)) {
            boolean highlighted = !highlightLists.findContainingItem(item.id(), profileId).isEmpty();
            if (item.releaseAccount(linkedAccountId, highlighted, now)) {
                items.delete(item);
            } else {
                items.save(item);
            }
        }
        items.flush();
    }

    @Transactional(readOnly = true)
    public Listing list(long userId, MediaCategory category, CollectionSort sort, int page, int size,
            boolean includeHidden) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("page must be >= 0 and size between 1 and " + MAX_PAGE_SIZE);
        }
        long profileId = profileIdOf(userId);
        if (sort == CollectionSort.RECENT) {
            var result = items.findPage(profileId, category, includeHidden,
                    PageRequest.of(page, size, Sort.by(Sort.Order.desc("lastActivityAt"), Sort.Order.desc("id"))));
            return new Listing(views(result.getContent()), page, size, result.getTotalElements());
        }
        // Título e ano ficam no media: ele ordena os ids, aqui só se corta a página.
        List<ItemRef> refs = items.findRefs(profileId, category, includeHidden);
        Map<Long, Long> itemIdByMediaId = new HashMap<>();
        refs.forEach(ref -> itemIdByMediaId.put(ref.mediaItemId(), ref.itemId()));
        MediaSummaries.Order order = sort == CollectionSort.TITLE ? MediaSummaries.Order.TITLE : MediaSummaries.Order.YEAR;
        List<Long> orderedItemIds = summaries.sortedIds(itemIdByMediaId.keySet(), order).stream()
                .map(itemIdByMediaId::get).toList();
        int from = (int) Math.min((long) page * size, orderedItemIds.size());
        int to = Math.min(from + size, orderedItemIds.size());
        Map<Long, CollectionItem> loaded = new HashMap<>();
        items.findAllById(orderedItemIds.subList(from, to)).forEach(item -> loaded.put(item.id(), item));
        List<CollectionItem> pageItems = orderedItemIds.subList(from, to).stream().map(loaded::get).toList();
        return new Listing(views(pageItems), page, size, orderedItemIds.size());
    }

    @Transactional
    public ItemView update(long userId, long itemId, String note, Boolean hidden) {
        if (note == null && hidden == null) {
            throw new CollectionException(Problem.EMPTY_UPDATE);
        }
        CollectionItem item = ownedItem(userId, itemId);
        if (note != null) {
            item.changeNote(note);
        }
        if (hidden != null) {
            if (hidden) {
                item.hide();
                leaveHighlights(item);
                leaveNow(item);
            } else {
                item.unhide();
            }
        }
        return view(items.saveAndFlush(item));
    }

    /** FR-09: só item exclusivamente manual pode ser apagado. */
    @Transactional
    public void remove(long userId, long itemId) {
        CollectionItem item = ownedItem(userId, itemId);
        item.ensureRemovable();
        leaveHighlights(item);
        items.delete(item);
    }

    /** Item oculto ou apagado sai dos destaques; flush antes para as linhas dos destaques sumirem antes do item. */
    private void leaveHighlights(CollectionItem item) {
        List<HighlightList> containing = highlightLists.findContainingItem(item.id(), item.profileId());
        containing.forEach(list -> list.dropItem(item.id()));
        highlightLists.saveAllAndFlush(containing);
    }

    /** BR-06: item oculto não pode ficar fixado no "Agora"; a categoria volta ao automático. */
    private void leaveNow(CollectionItem item) {
        nowEntries.findByProfileIdAndCollectionItemId(item.profileId(), item.id()).ifPresent(entry -> {
            entry.releaseItem(item.id());
            nowEntries.saveAndFlush(entry);
        });
    }

    private CollectionItem ownedItem(long userId, long itemId) {
        long profileId = profileIdOf(userId);
        // Mesmo lock dos destaques: ocultar ou apagar não pode se misturar com "Destacar" do mesmo item.
        Profile profile = profiles.lockById(profileId).orElseThrow(() -> new CollectionException(Problem.ITEM_NOT_FOUND));
        return items.findByIdAndProfileId(itemId, profileId)
                .orElseThrow(() -> new CollectionException(Problem.ITEM_NOT_FOUND));
    }

    private long profileIdOf(long userId) {
        return profiles.findByUserId(userId).map(Profile::id)
                .orElseThrow(() -> new CollectionException(Problem.ITEM_NOT_FOUND));
    }

    private ItemView view(CollectionItem item) {
        return views(List.of(item)).getFirst();
    }

    private List<ItemView> views(List<CollectionItem> pageItems) {
        Map<Long, MediaSummaries.Summary> media =
                summaries.byId(pageItems.stream().map(CollectionItem::mediaItemId).toList());
        return pageItems.stream().map(item -> ItemView.of(item, media.get(item.mediaItemId()))).toList();
    }

    public record AddResult(ItemView item, boolean created) {}

    public record Listing(List<ItemView> items, int page, int size, long total) {}

    public record ItemView(long id, MediaCategory category, MediaSummaries.Summary media, String note, boolean hidden,
            List<String> sources, boolean removable, Instant addedAt, Instant lastActivityAt) {

        static ItemView of(CollectionItem item, MediaSummaries.Summary media) {
            List<String> sources = item.sources().stream().map(ItemSource::source).sorted().toList();
            return new ItemView(item.id(), item.category(), media, item.note(), item.hidden(), sources,
                    item.isRemovable(), item.addedAt(), item.lastActivityAt());
        }
    }
}
