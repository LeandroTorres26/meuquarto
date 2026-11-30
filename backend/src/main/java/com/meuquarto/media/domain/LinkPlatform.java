package com.meuquarto.media.domain;

import java.util.Optional;

public enum LinkPlatform {
    LETTERBOXD, TMDB, ANILIST, MYANIMELIST, OPENLIBRARY, LASTFM, DEEZER;

    public static Optional<LinkPlatform> ofSource(String source) {
        for (LinkPlatform platform : values()) {
            if (platform.name().equals(source)) {
                return Optional.of(platform);
            }
        }
        return Optional.empty();
    }
}
