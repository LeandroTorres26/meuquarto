package com.meuquarto.profile.domain;

import com.meuquarto.profile.domain.CollectionException.Problem;
import com.meuquarto.shared.domain.MediaCategory;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

/**
 * Obra na coleção de um perfil. Referencia o item de mídia só pelo id; é dona das fontes e das regras que
 * dependem delas.
 */
@Entity
@Table(name = "collection_items")
public class CollectionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private long profileId;

    @Column(name = "media_item_id", nullable = false, updatable = false)
    private long mediaItemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private MediaCategory category;

    @Column(length = Note.MAX_LENGTH)
    private String note;

    @Column(nullable = false)
    private boolean hidden;

    @Column(name = "added_at", nullable = false, updatable = false)
    private Instant addedAt;

    @Column(name = "last_activity_at", nullable = false)
    private Instant lastActivityAt;

    @Column(name = "in_progress", nullable = false)
    private boolean inProgress;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "collection_item_sources", joinColumns = @JoinColumn(name = "collection_item_id"))
    @BatchSize(size = 50)
    private Set<ItemSource> sources = new HashSet<>();

    protected CollectionItem() {
        // exigido pelo JPA
    }

    private CollectionItem(long profileId, long mediaItemId, MediaCategory category, ItemSource first, Instant now) {
        this(profileId, mediaItemId, category, first, now, now, false);
    }

    private CollectionItem(long profileId, long mediaItemId, MediaCategory category, ItemSource first, Instant now,
            Instant lastActivityAt, boolean inProgress) {
        this.profileId = profileId;
        this.mediaItemId = mediaItemId;
        this.category = category;
        this.addedAt = now;
        this.lastActivityAt = lastActivityAt;
        this.inProgress = inProgress;
        this.sources.add(first);
    }

    public static CollectionItem addedManually(long profileId, long mediaItemId, MediaCategory category, Instant now) {
        return new CollectionItem(profileId, mediaItemId, category, ItemSource.manual(now), now);
    }

    public static CollectionItem foundBySync(long profileId, long mediaItemId, MediaCategory category,
            String provider, Long linkedAccountId, Instant now) {
        return foundBySync(profileId, mediaItemId, category, provider, linkedAccountId, now, now, false);
    }

    /** Usa a hora da atividade na plataforma, não a do sync. */
    public static CollectionItem foundBySync(long profileId, long mediaItemId, MediaCategory category,
            String provider, Long linkedAccountId, Instant occurredAt, Instant now, boolean inProgress) {
        return new CollectionItem(profileId, mediaItemId, category, ItemSource.synced(provider, linkedAccountId, now),
                now, occurredAt, inProgress);
    }

    /** BR-07: adicionar de novo é o mesmo item, nunca outra linha; vira manual e, se oculto, volta a aparecer. */
    public void addAgainByHand(Instant now) {
        addSourceIfMissing(ItemSource.manual(now));
        hidden = false;
        lastActivityAt = now;
        inProgress = false;
    }

    /** O sync viu a obra de novo: nunca muda hidden (item oculto continua oculto). */
    public void seenBySync(String provider, Long linkedAccountId, Instant now) {
        seenBySync(provider, linkedAccountId, now, now, false);
    }

    /**
     * A última atividade só avança, então repetir uma atividade antiga não muda nada; "em andamento" é o da
     * atividade mais recente (BR-06).
     */
    public void seenBySync(String provider, Long linkedAccountId, Instant occurredAt, Instant now,
            boolean inProgress) {
        addSourceIfMissing(ItemSource.synced(provider, linkedAccountId, now));
        if (occurredAt.isAfter(lastActivityAt)) {
            lastActivityAt = occurredAt;
            this.inProgress = inProgress;
        }
    }

    /**
     * FR-16: a conta foi desvinculada e sua fonte sai. Se nada mais mantém o item ele sai, exceto se destacado
     * ou com nota (vira manual). Retorna true se deve ser apagado.
     */
    public boolean releaseAccount(long linkedAccountId, boolean highlighted, Instant now) {
        boolean wasFromIt = sources.removeIf(
                source -> source.linkedAccountId() != null && source.linkedAccountId() == linkedAccountId);
        if (!wasFromIt || !sources.isEmpty()) {
            return false;
        }
        if (highlighted || note != null) {
            sources.add(ItemSource.manual(now));
            return false;
        }
        return true;
    }

    public void hide() {
        hidden = true;
    }

    public void unhide() {
        hidden = false;
    }

    public void changeNote(String raw) {
        note = Note.clean(raw);
    }

    public boolean isRemovable() {
        return sources.stream().allMatch(ItemSource::isManual);
    }

    /** A plataforma que viu a obra por último (a que o "Agora" credita). */
    public Optional<String> syncedProvider() {
        return sources.stream().filter(source -> !source.isManual())
                .max(Comparator.comparing(ItemSource::firstSeenAt).thenComparing(ItemSource::source))
                .map(ItemSource::source);
    }

    /** FR-09: apagar um item sincronizado o traria de volta no próximo sync, então só se oculta. */
    public void ensureRemovable() {
        if (!isRemovable()) {
            throw new CollectionException(Problem.CANNOT_REMOVE_SYNCED);
        }
    }

    private void addSourceIfMissing(ItemSource candidate) {
        boolean present = sources.stream().anyMatch(existing -> existing.source().equals(candidate.source()));
        if (!present) {
            sources.add(candidate);
        }
    }

    public Long id() {
        return id;
    }

    public long profileId() {
        return profileId;
    }

    public long mediaItemId() {
        return mediaItemId;
    }

    public MediaCategory category() {
        return category;
    }

    public String note() {
        return note;
    }

    public boolean hidden() {
        return hidden;
    }

    public Instant addedAt() {
        return addedAt;
    }

    public Instant lastActivityAt() {
        return lastActivityAt;
    }

    public boolean inProgress() {
        return inProgress;
    }

    public Set<ItemSource> sources() {
        return Collections.unmodifiableSet(sources);
    }
}
