package com.meuquarto.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

/** Por que um item está na coleção: adicionado à mão ou visto por um sync de um provedor. Objeto de valor. */
@Embeddable
public record ItemSource(
        @Column(name = "source", nullable = false, updatable = false, length = 32) String source,
        @Column(name = "linked_account_id", updatable = false) Long linkedAccountId,
        @Column(name = "first_seen_at", nullable = false, updatable = false) Instant firstSeenAt) {

    public static final String MANUAL = "MANUAL";

    public static ItemSource manual(Instant now) {
        return new ItemSource(MANUAL, null, now);
    }

    /** provider nunca pode ser o marcador manual. */
    public static ItemSource synced(String provider, Long linkedAccountId, Instant now) {
        if (provider == null || provider.isBlank() || MANUAL.equals(provider)) {
            throw new IllegalArgumentException("A sync source needs a provider name other than " + MANUAL);
        }
        return new ItemSource(provider, linkedAccountId, now);
    }

    public boolean isManual() {
        return MANUAL.equals(source);
    }
}
