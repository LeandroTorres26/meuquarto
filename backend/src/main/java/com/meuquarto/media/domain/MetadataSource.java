package com.meuquarto.media.domain;

/** BR-04: o catálogo canônico manda em título, ano e imagem; outras fontes só preenchem lacunas. */
public record MetadataSource(String name) {

    public MetadataSource {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("A metadata source needs a name");
        }
    }

    public static MetadataSource catalog(CatalogEntry entry) {
        return new MetadataSource(entry.provider());
    }

    public static MetadataSource activity(ProviderId platform) {
        return new MetadataSource(platform.name());
    }

    /** Linhas de uma plataforma que só faz as vezes do catálogo real: ninguém sobrescreve, os primeiros valores ficam. */
    private static final java.util.Set<String> PROVISIONAL = java.util.Set.of("GOODREADS", "LASTFM");

    public boolean overwrites(CatalogEntry entry) {
        return name.equalsIgnoreCase(entry.provider()) && !PROVISIONAL.contains(entry.provider().toUpperCase(java.util.Locale.ROOT));
    }
}
