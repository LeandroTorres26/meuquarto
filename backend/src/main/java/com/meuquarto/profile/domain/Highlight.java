package com.meuquarto.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Item da coleção destacado numa lista, numa posição (0 é a primeira). Só a HighlightList altera. */
@Entity
@Table(name = "highlights")
public class Highlight {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "collection_item_id", nullable = false, updatable = false)
    private long collectionItemId;

    @Column(nullable = false)
    private int position;

    protected Highlight() {
        // exigido pelo JPA
    }

    Highlight(long collectionItemId, int position) {
        this.collectionItemId = collectionItemId;
        this.position = position;
    }

    void moveTo(int newPosition) {
        this.position = newPosition;
    }

    public Long id() {
        return id;
    }

    public long collectionItemId() {
        return collectionItemId;
    }

    public int position() {
        return position;
    }
}
