package com.meuquarto.media.domain;

import java.util.Arrays;
import java.util.List;

/** Plataformas que o usuário pode vincular; o nome é gravado no banco, então não muda. A ordem é a de exibição. */
public enum ProviderId {
    LETTERBOXD(false), ANILIST(false), MYANIMELIST(false), LASTFM(false), STEAM(true), GOODREADS(false),
    BACKLOGGD(true), TRAKT(true), STORYGRAPH(true);

    private final boolean linkOnly;

    ProviderId(boolean linkOnly) {
        this.linkOnly = linkOnly;
    }

    public boolean linkOnly() {
        return linkOnly;
    }

    public static List<ProviderId> linkOnlyPlatforms() {
        return Arrays.stream(values()).filter(ProviderId::linkOnly).toList();
    }
}
