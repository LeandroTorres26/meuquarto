package com.meuquarto.profile.domain;

import com.meuquarto.profile.domain.NowException.Problem;
import com.meuquarto.shared.domain.MediaCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Escolha do dono para o "Agora" de uma categoria (BR-06): automático, fixado ou oculto, exclusivos. Só guarda
 * e valida; quem decide o que aparece é NowBlock.
 */
@Entity
@Table(name = "now_entries")
public class NowEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private long profileId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    private MediaCategory category;

    @Column(name = "collection_item_id")
    private Long collectionItemId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private NowSource source = NowSource.AUTO;

    @Column(nullable = false)
    private boolean hidden;

    protected NowEntry() {
        // exigido pelo JPA
    }

    private NowEntry(long profileId, MediaCategory category) {
        this.profileId = profileId;
        this.category = category;
    }

    public static NowEntry automatic(long profileId, MediaCategory category) {
        return new NowEntry(profileId, category);
    }

    public void change(NowMode mode, CollectionItem item) {
        if (mode == NowMode.PINNED) {
            pin(item);
            return;
        }
        if (item != null) {
            throw new NowException(Problem.UNEXPECTED_ITEM);
        }
        if (mode == NowMode.HIDDEN) {
            hide();
        } else {
            useAutomatic();
        }
    }

    /** O item fixado precisa ser do dono, visível e da categoria. */
    private void pin(CollectionItem item) {
        if (item == null) {
            throw new NowException(Problem.ITEM_REQUIRED);
        }
        if (item.profileId() != profileId) {
            throw new NowException(Problem.NOT_IN_COLLECTION);
        }
        if (item.category() != category) {
            throw new NowException(Problem.CATEGORY_MISMATCH);
        }
        if (item.hidden()) {
            throw new NowException(Problem.ITEM_HIDDEN);
        }
        source = NowSource.MANUAL;
        collectionItemId = item.id();
        hidden = false;
    }

    private void hide() {
        source = NowSource.AUTO;
        collectionItemId = null;
        hidden = true;
    }

    private void useAutomatic() {
        source = NowSource.AUTO;
        collectionItemId = null;
        hidden = false;
    }

    /** O dono ocultou o item: a fixação volta ao automático. */
    public void releaseItem(long itemId) {
        if (source == NowSource.MANUAL && collectionItemId != null && collectionItemId == itemId) {
            useAutomatic();
        }
    }

    public NowMode mode() {
        if (hidden) {
            return NowMode.HIDDEN;
        }
        return source == NowSource.MANUAL ? NowMode.PINNED : NowMode.AUTOMATIC;
    }

    public Long id() {
        return id;
    }

    public long profileId() {
        return profileId;
    }

    public MediaCategory category() {
        return category;
    }

    public NowSource source() {
        return source;
    }

    public Long collectionItemId() {
        return collectionItemId;
    }

    public boolean hidden() {
        return hidden;
    }
}
