package com.meuquarto.media.application;

import com.meuquarto.media.domain.LinkHints;
import com.meuquarto.media.domain.MediaItem;
import com.meuquarto.media.domain.MediaKey;
import com.meuquarto.media.domain.MediaLinks;
import com.meuquarto.media.infra.MediaItemRepository;
import com.meuquarto.shared.domain.MediaCategory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Leitura de media_items para outros módulos, que guardam só ids e não tocam nas tabelas. */
@Service
public class MediaSummaries {

    public enum Order { TITLE, YEAR }

    private static final int UNORDERED_CHUNK = 10_000;

    private final MediaItemRepository items;

    public MediaSummaries(MediaItemRepository items) {
        this.items = items;
    }

    @Transactional(readOnly = true)
    public Map<Long, Summary> byId(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return items.findAllById(ids).stream().map(MediaSummaries::summary)
                .collect(Collectors.toMap(Summary::id, Function.identity()));
    }

    @Transactional(readOnly = true)
    public List<Long> sortedIds(Collection<Long> ids, Order order) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return order == Order.TITLE ? items.idsByTitle(ids) : items.idsByYearDesc(ids);
    }

    /** Para páginas públicas (BR-08): tira as obras adultas. */
    @Transactional(readOnly = true)
    public List<Long> publicIds(Collection<Long> ids, String titleContains, Order order) {
        if (ids.isEmpty()) {
            return List.of();
        }
        String pattern = likePattern(titleContains);
        if (order == null) {
            // a ordem não importa, então entradas enormes podem ser cortadas no limite de parâmetros do driver
            List<Long> all = new ArrayList<>(ids);
            List<Long> result = new ArrayList<>();
            for (int from = 0; from < all.size(); from += UNORDERED_CHUNK) {
                result.addAll(items.publicIds(all.subList(from, Math.min(from + UNORDERED_CHUNK, all.size())), pattern));
            }
            return result;
        }
        return order == Order.TITLE ? items.publicIdsByTitle(ids, pattern) : items.publicIdsByYearDesc(ids, pattern);
    }

    /** Padrão "contém" com os curingas do LIKE neutralizados (escape '!'). */
    static String likePattern(String text) {
        String clean = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        return "%" + clean.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private static Summary summary(MediaItem item) {
        return new Summary(item.id(), item.key().category(), item.key().provider(), item.key().externalId(),
                item.title(), item.year(), item.imageUrl(), item.linkHints());
    }

    public record Summary(long id, MediaCategory category, String provider, String externalId, String title,
            Integer year, String imageUrl, LinkHints hints) {

        public String artist() {
            return hints.artist();
        }

        /** Montados de ids guardados em hosts fixos, nunca de entrada do usuário nem de chamada a provedor. */
        public List<Link> links(Collection<String> sources) {
            return MediaLinks.forWork(new MediaKey(category, provider, externalId), hints, sources).stream()
                    .map(link -> new Link(link.platform().name(), link.url())).toList();
        }
    }

    public record Link(String provider, String url) {}
}
