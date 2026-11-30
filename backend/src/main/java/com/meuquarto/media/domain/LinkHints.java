package com.meuquarto.media.domain;

public record LinkHints(Integer malId, String artist, String album) {

    public static final int MAX_NAME_LENGTH = 200;

    public static final LinkHints NONE = new LinkHints(null, null, null);

    public LinkHints {
        malId = malId != null && malId > 0 ? malId : null;
        artist = clean(artist);
        album = clean(album);
    }

    public static LinkHints ofMalId(long malId) {
        return new LinkHints(malId > 0 && malId <= Integer.MAX_VALUE ? (int) malId : null, null, null);
    }

    public static LinkHints ofAlbum(String artist, String album) {
        return new LinkHints(null, artist, album);
    }

    private static String clean(String name) {
        if (name == null) {
            return null;
        }
        String stripped = name.strip();
        return stripped.isEmpty() || stripped.length() > MAX_NAME_LENGTH ? null : stripped;
    }
}
