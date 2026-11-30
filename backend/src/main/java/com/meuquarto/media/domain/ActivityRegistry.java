package com.meuquarto.media.domain;

import java.util.List;
import java.util.Optional;

/** Guarda os provedores e acha um perguntando a cada um (como no PetShop): sem instanceof nem switch. */
public final class ActivityRegistry {

    private final List<ActivityProvider> providers;

    public ActivityRegistry(List<? extends ActivityProvider> providers) {
        this.providers = List.copyOf(providers);
    }

    public Optional<ActivityProvider> find(ProviderId id) {
        for (ActivityProvider provider : providers) {
            if (provider.id() == id) {
                return Optional.of(provider);
            }
        }
        return Optional.empty();
    }

    public List<ActivityProvider> all() {
        return providers;
    }
}
