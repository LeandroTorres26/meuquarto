package com.meuquarto.profile.domain;

import com.meuquarto.profile.domain.HighlightException.Problem;
import com.meuquarto.shared.domain.MediaCategory;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

/**
 * Lista ordenada de destaques de um perfil: uma por categoria e uma sem categoria ("Favoritos de tudo"). A
 * lista é dona das regras BR-02 e BR-07.
 */
@Entity
@Table(name = "highlight_lists")
public class HighlightList {

    /** BR-02: limite de destaques por lista, igual para todos. */
    public static final int LIMIT = 4;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private long profileId;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private MediaCategory category;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "list_id", nullable = false)
    @OrderBy("position")
    @BatchSize(size = 50)
    private List<Highlight> highlights = new ArrayList<>();

    protected HighlightList() {
        // exigido pelo JPA
    }

    private HighlightList(long profileId, MediaCategory category) {
        this.profileId = profileId;
        this.category = category;
    }

    public static HighlightList forProfile(long profileId, MediaCategory category) {
        return new HighlightList(profileId, category);
    }

    /**
     * "Destacar": adiciona no fim. O item precisa ser do dono, visível e da categoria da lista; no máximo uma
     * vez (BR-07) e até LIMIT (BR-02).
     */
    public void highlight(CollectionItem item) {
        if (item.profileId() != profileId) {
            throw new HighlightException(Problem.NOT_IN_COLLECTION);
        }
        if (item.hidden()) {
            throw new HighlightException(Problem.ITEM_HIDDEN);
        }
        if (category != null && category != item.category()) {
            throw new HighlightException(Problem.CATEGORY_MISMATCH);
        }
        if (highlights.stream().anyMatch(existing -> existing.collectionItemId() == item.id())) {
            throw new HighlightException(Problem.ALREADY_HIGHLIGHTED);
        }
        if (highlights.size() >= LIMIT) {
            throw new HighlightException(Problem.HIGHLIGHT_LIMIT_REACHED);
        }
        highlights.add(new Highlight(item.id(), highlights.size()));
    }

    /** Os seguintes sobem uma posição, mantendo 0..n-1. */
    public void unhighlight(long highlightId) {
        boolean removed = highlights.removeIf(h -> h.id() != null && h.id() == highlightId);
        if (!removed) {
            throw new HighlightException(Problem.HIGHLIGHT_NOT_FOUND);
        }
        renumber();
    }

    public void dropItem(long collectionItemId) {
        if (highlights.removeIf(h -> h.collectionItemId() == collectionItemId)) {
            renumber();
        }
    }

    /**
     * Reescreve as posições conforme orderedIds, que precisa ser exatamente os ids atuais: sem faltar, sobrar
     * ou repetir.
     */
    public void reorder(List<Long> orderedIds) {
        Set<Long> current = new HashSet<>();
        highlights.forEach(h -> current.add(h.id()));
        Set<Long> requested = new HashSet<>(orderedIds);
        if (orderedIds.size() != highlights.size() || !requested.equals(current)) {
            throw new HighlightException(Problem.INVALID_ORDER);
        }
        highlights.sort(Comparator.comparingInt(h -> orderedIds.indexOf(h.id())));
        renumber();
    }

    private void renumber() {
        for (int i = 0; i < highlights.size(); i++) {
            highlights.get(i).moveTo(i);
        }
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

    public List<Highlight> highlights() {
        return Collections.unmodifiableList(highlights);
    }
}
