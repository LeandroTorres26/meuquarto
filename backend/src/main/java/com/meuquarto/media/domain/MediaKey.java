package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.MediaCategory;

/** Chave canônica (BR-04): categoria + catálogo + id nele; igualdade por valor (record). */
public record MediaKey(MediaCategory category, String provider, String externalId) {

    public MediaKey {
        if (category == null || provider == null || provider.isBlank() || externalId == null || externalId.isBlank()) {
            throw new IllegalArgumentException("A media key needs category, provider and external id");
        }
    }
}
