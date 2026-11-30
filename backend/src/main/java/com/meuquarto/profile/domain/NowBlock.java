package com.meuquarto.profile.domain;

import com.meuquarto.shared.domain.MediaCategory;
import java.util.Optional;

/**
 * BR-06: o que o "Agora" mostra numa categoria: a escolha oculta vence, depois o item fixado, depois o último
 * sincronizado. Sem framework.
 */
public final class NowBlock {

    public record Shown(long collectionItemId, NowSource source) {}

    private NowBlock() {
    }

    public static boolean hasAutomaticSource(MediaCategory category) {
        return category != MediaCategory.SERIES && category != MediaCategory.GAME;
    }

    /** Se o item fixado não puder ser mostrado, a fixação é ignorada e o espaço volta ao automático. */
    public static Optional<Shown> shown(MediaCategory category, NowEntry entry, boolean pinnedShowable,
            Optional<Long> latestSynced) {
        if (entry != null && entry.mode() == NowMode.HIDDEN) {
            return Optional.empty();
        }
        if (entry != null && entry.mode() == NowMode.PINNED && pinnedShowable) {
            return Optional.of(new Shown(entry.collectionItemId(), NowSource.MANUAL));
        }
        if (!hasAutomaticSource(category)) {
            return Optional.empty();
        }
        return latestSynced.map(id -> new Shown(id, NowSource.AUTO));
    }
}
