package com.meuquarto.profile.application;

import com.meuquarto.media.application.MediaSummaries;
import com.meuquarto.profile.domain.CollectionItem;
import com.meuquarto.profile.domain.Highlight;
import com.meuquarto.profile.domain.HighlightException;
import com.meuquarto.profile.domain.HighlightException.Problem;
import com.meuquarto.profile.domain.HighlightList;
import com.meuquarto.profile.domain.Profile;
import com.meuquarto.profile.infra.CollectionItemRepository;
import com.meuquarto.profile.infra.HighlightListRepository;
import com.meuquarto.profile.infra.ProfileRepository;
import com.meuquarto.shared.domain.MediaCategory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Listas de destaques do dono (BR-02, BR-07). Item de outro dono se comporta como inexistente. category null é
 * "Favoritos de tudo".
 */
@Service
public class ProfileHighlights {

    private final ProfileRepository profiles;
    private final CollectionItemRepository items;
    private final HighlightListRepository lists;
    private final MediaSummaries summaries;

    public ProfileHighlights(ProfileRepository profiles, CollectionItemRepository items, HighlightListRepository lists,
            MediaSummaries summaries) {
        this.profiles = profiles;
        this.items = items;
        this.lists = lists;
        this.summaries = summaries;
    }

    @Transactional(readOnly = true)
    public Overview overview(long userId) {
        long profileId = profileIdOf(userId);
        List<HighlightList> stored = lists.findByProfileId(profileId);
        Map<Optional<MediaCategory>, HighlightList> byCategory = new HashMap<>();
        stored.forEach(list -> byCategory.put(Optional.ofNullable(list.category()), list));

        Views views = viewsOf(stored);
        List<ListView> result = new ArrayList<>();
        result.add(views.listView(null, byCategory.get(Optional.<MediaCategory>empty())));
        for (MediaCategory category : MediaCategory.values()) {
            result.add(views.listView(category, byCategory.get(Optional.of(category))));
        }
        return new Overview(HighlightList.LIMIT, result);
    }

    @Transactional
    public HighlightView add(long userId, MediaCategory category, long collectionItemId) {
        long profileId = lockedProfileIdOf(userId);
        CollectionItem item = items.findByIdAndProfileId(collectionItemId, profileId)
                .orElseThrow(() -> new HighlightException(Problem.NOT_IN_COLLECTION));
        HighlightList list = findList(profileId, category)
                .orElseGet(() -> HighlightList.forProfile(profileId, category));
        list.highlight(item);
        HighlightList saved = lists.saveAndFlush(list);
        Highlight added = saved.highlights().stream()
                .filter(h -> h.collectionItemId() == collectionItemId).findFirst().orElseThrow();
        return viewsOf(List.of(saved)).highlightView(added);
    }

    @Transactional
    public void remove(long userId, long highlightId) {
        long profileId = lockedProfileIdOf(userId);
        HighlightList list = lists.findByHighlightIdAndProfileId(highlightId, profileId)
                .orElseThrow(() -> new HighlightException(Problem.HIGHLIGHT_NOT_FOUND));
        list.unhighlight(highlightId);
        lists.saveAndFlush(list);
    }

    /** Salva a ordem enviada: precisa ser exatamente os ids atuais da lista. */
    @Transactional
    public ListView reorder(long userId, MediaCategory category, List<Long> orderedIds) {
        long profileId = lockedProfileIdOf(userId);
        Optional<HighlightList> found = findList(profileId, category);
        if (found.isEmpty()) {
            // Sem lista, só a ordem vazia é válida.
            if (!orderedIds.isEmpty()) {
                throw new HighlightException(Problem.INVALID_ORDER);
            }
            return viewsOf(List.of()).listView(category, null);
        }
        HighlightList list = found.get();
        list.reorder(orderedIds);
        lists.saveAndFlush(list);
        return viewsOf(List.of(list)).listView(category, list);
    }

    private Optional<HighlightList> findList(long profileId, MediaCategory category) {
        return category == null
                ? lists.findByProfileIdAndCategoryIsNull(profileId)
                : lists.findByProfileIdAndCategory(profileId, category);
    }

    private long profileIdOf(long userId) {
        return profiles.findByUserId(userId).map(Profile::id)
                .orElseThrow(() -> new HighlightException(Problem.NOT_IN_COLLECTION));
    }

    /** Quem escreve nas listas passa pelo lock da linha do perfil, para o limite não ser furado em paralelo. */
    private long lockedProfileIdOf(long userId) {
        long profileId = profileIdOf(userId);
        profiles.lockById(profileId).orElseThrow(() -> new HighlightException(Problem.NOT_IN_COLLECTION));
        return profileId;
    }

    /** Carrega a mídia de todos os destaques com duas consultas, não importa quantas listas. */
    private Views viewsOf(List<HighlightList> stored) {
        List<Long> itemIds = stored.stream().flatMap(list -> list.highlights().stream())
                .map(Highlight::collectionItemId).toList();
        Map<Long, Long> mediaIdByItemId = new HashMap<>();
        items.findAllById(itemIds).forEach(item -> mediaIdByItemId.put(item.id(), item.mediaItemId()));
        Map<Long, MediaSummaries.Summary> media = summaries.byId(mediaIdByItemId.values());
        return new Views(mediaIdByItemId, media);
    }

    private record Views(Map<Long, Long> mediaIdByItemId, Map<Long, MediaSummaries.Summary> media) {

        HighlightView highlightView(Highlight highlight) {
            return new HighlightView(highlight.id(), highlight.collectionItemId(), highlight.position(),
                    media.get(mediaIdByItemId.get(highlight.collectionItemId())));
        }

        ListView listView(MediaCategory category, HighlightList list) {
            List<HighlightView> highlights = list == null ? List.of()
                    : list.highlights().stream().map(this::highlightView).toList();
            return new ListView(category, highlights);
        }
    }

    public record Overview(int limit, List<ListView> lists) {}

    public record ListView(MediaCategory category, List<HighlightView> items) {}

    public record HighlightView(long id, long collectionItemId, int position, MediaSummaries.Summary media) {}
}
