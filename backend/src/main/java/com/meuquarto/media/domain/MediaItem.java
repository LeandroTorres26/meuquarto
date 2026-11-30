package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.MediaCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "media_items")
public class MediaItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private MediaCategory category;

    @Column(name = "canonical_provider", nullable = false, updatable = false)
    private String canonicalProvider;

    @Column(name = "external_id", nullable = false, updatable = false)
    private String externalId;

    @Column(nullable = false)
    private String title;

    private Integer year;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(nullable = false)
    private boolean adult;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    @Column(name = "metadata_source", nullable = false)
    private String metadataSource;

    @Column(name = "mal_id")
    private Integer malId;

    @Column(name = "music_artist")
    private String musicArtist;

    @Column(name = "music_album")
    private String musicAlbum;

    protected MediaItem() {
        // exigido pelo JPA
    }

    public Long id() {
        return id;
    }

    public MediaKey key() {
        return new MediaKey(category, canonicalProvider, externalId);
    }

    public String title() {
        return title;
    }

    public Integer year() {
        return year;
    }

    public String imageUrl() {
        return imageUrl;
    }

    public boolean adult() {
        return adult;
    }

    public Instant fetchedAt() {
        return fetchedAt;
    }

    public LinkHints linkHints() {
        return new LinkHints(malId, musicArtist, musicAlbum);
    }

    public String metadataSource() {
        return metadataSource;
    }
}
