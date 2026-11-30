package com.meuquarto.profile.application;

import com.meuquarto.shared.domain.MediaCategory;
import java.time.Instant;
import java.util.List;

/**
 * O que um visitante anônimo pode ver, só de dados locais. Não guarda e-mail, id de usuário nem item oculto ou
 * adulto.
 */
public record PublicProfile(String slug, String displayName, String bio, String theme,
        List<NowItem> now, List<PublicItem> favorites, List<Section> categories,
        List<PlatformLink> platforms) {

    /** A url é montada no servidor a partir do usuário e de um modelo fixo. */
    public record PlatformLink(String platform, String url) {}

    /**
     * total é o tamanho da coleção visível; mostRecent marca quando não há destaque e os itens são os mais
     * recentes.
     */
    public record Section(MediaCategory category, long total, boolean mostRecent, List<PublicItem> items) {}

    /** ref é o id do item da coleção: só tem sentido dentro de um perfil. */
    public record PublicItem(long ref, MediaCategory category, String title, String artist, Integer year,
            String imageUrl, String note) {}

    public record NowItem(long ref, MediaCategory category, String title, String artist, Integer year,
            String imageUrl, String source, Instant at, boolean inProgress) {}

    public record Detail(PublicItem item, List<Origin> origin, List<Link> links) {}

    public record Origin(String source, Instant firstSeenAt) {}

    /** A url é a página da obra, em host fixo (FR-10a). */
    public record Link(String provider, String url) {}

    public record Listing(List<Entry> items, int page, int size, long total) {}

    public record Entry(PublicItem item, boolean highlighted) {}
}
