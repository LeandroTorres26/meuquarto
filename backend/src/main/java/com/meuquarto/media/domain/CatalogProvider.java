package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.MediaCategory;
import java.util.List;
import java.util.Optional;

/** Interface dos catálogos (TMDB, AniList...): quem chama usa só este contrato; falha do provedor vira resultado vazio. */
public interface CatalogProvider {

    /** Nome canônico do catálogo; não é id() porque uma classe que também é ActivityProvider já tem id(). */
    String catalogName();

    boolean serves(MediaCategory category);

    boolean isAvailable();

    List<CatalogEntry> search(MediaCategory category, String query);

    Optional<CatalogEntry> fetch(MediaCategory category, String externalId);
}
