package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.MediaCategory;

public record CatalogEntry(
        MediaCategory category,
        String provider,
        String externalId,
        String title,
        Integer year,
        String imageUrl,
        boolean adult,
        LinkHints hints) {

    public CatalogEntry {
        hints = hints == null ? LinkHints.NONE : hints;
    }

    public CatalogEntry(MediaCategory category, String provider, String externalId, String title, Integer year,
            String imageUrl, boolean adult) {
        this(category, provider, externalId, title, year, imageUrl, adult, LinkHints.NONE);
    }

    public MediaKey key() {
        return new MediaKey(category, provider, externalId);
    }
}
