package com.meuquarto.media.application;

import com.meuquarto.media.domain.CatalogEntry;
import com.meuquarto.media.domain.CatalogProvider;
import com.meuquarto.media.domain.CatalogRegistry;
import com.meuquarto.shared.domain.MediaCategory;
import com.meuquarto.media.domain.SearchQuery;
import java.util.List;
import org.springframework.stereotype.Service;

/** Busca no catálogo canônico da categoria (FR-08); não grava nada. */
@Service
public class CatalogSearch {

    private final CatalogRegistry registry;

    public CatalogSearch(CatalogRegistry registry) {
        this.registry = registry;
    }

    public Result search(MediaCategory category, String rawQuery) {
        SearchQuery query = SearchQuery.of(rawQuery);
        return registry.forCategory(category)
                .filter(CatalogProvider::isAvailable)
                .map(provider -> new Result(true, visible(provider.search(category, query.text()))))
                .orElseGet(() -> new Result(false, List.of()));
    }

    /** BR-08: obra adulta nunca é oferecida, mesmo que o provedor não filtre. */
    private static List<CatalogEntry> visible(List<CatalogEntry> entries) {
        return entries.stream().filter(entry -> !entry.adult()).toList();
    }

    public record Result(boolean available, List<CatalogEntry> results) {}
}
