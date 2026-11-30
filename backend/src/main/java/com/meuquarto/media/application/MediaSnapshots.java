package com.meuquarto.media.application;

import com.meuquarto.media.domain.CatalogEntry;
import com.meuquarto.media.domain.CatalogRegistry;
import com.meuquarto.shared.domain.MediaCategory;
import com.meuquarto.media.domain.MediaItem;
import com.meuquarto.media.domain.MetadataSource;
import com.meuquarto.media.infra.MediaItemRepository;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Grava os metadados de uma obra em media_items. Vêm do catálogo, nunca da requisição: o cliente não planta título nem imagem. */
@Service
public class MediaSnapshots {

    private final MediaItemRepository items;
    private final CatalogRegistry registry;
    private final Clock clock = Clock.systemUTC();

    public MediaSnapshots(MediaItemRepository items, CatalogRegistry registry) {
        this.items = items;
        this.registry = registry;
    }

    @Transactional
    public Optional<Snapshot> snapshotFromCatalog(MediaCategory category, String externalId) {
        return registry.forCategory(category)
                .flatMap(provider -> provider.fetch(category, externalId))
                .map(this::snapshot);
    }

    @Transactional
    public Snapshot snapshot(CatalogEntry entry) {
        return snapshot(entry, MetadataSource.catalog(entry));
    }

    /** BR-04: o catálogo canônico atualiza título, ano e imagem; outra fonte só preenche campos nulos. */
    @Transactional
    public Snapshot snapshot(CatalogEntry entry, MetadataSource source) {
        items.upsert(entry.category().name(), entry.provider(), entry.externalId(), entry.title(), entry.year(),
                entry.imageUrl(), entry.adult(), clock.instant(), source.name(), source.overwrites(entry),
                entry.hints().malId(), entry.hints().artist(), entry.hints().album());
        MediaItem item = items.findByCategoryAndCanonicalProviderAndExternalId(
                entry.category(), entry.provider(), entry.externalId()).orElseThrow();
        return new Snapshot(item.id(), entry.category(), entry.provider(), entry.externalId(), item.title(),
                item.year(), item.imageUrl(), item.adult());
    }

    public record Snapshot(long id, MediaCategory category, String provider, String externalId, String title,
            Integer year, String imageUrl, boolean adult) {}
}
