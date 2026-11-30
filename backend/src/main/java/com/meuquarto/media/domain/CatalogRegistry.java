package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.MediaCategory;
import java.util.List;
import java.util.Optional;

/** Guarda os catálogos e acha o da categoria perguntando a cada um (serves), como no PetShop. */
public final class CatalogRegistry {

    private final List<CatalogProvider> providers;

    public CatalogRegistry(List<? extends CatalogProvider> providers) {
        this.providers = List.copyOf(providers);
    }

    public Optional<CatalogProvider> forCategory(MediaCategory category) {
        for (CatalogProvider provider : providers) {
            if (provider.serves(category)) {
                return Optional.of(provider);
            }
        }
        return Optional.empty();
    }
}
