package com.meuquarto.media.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Regras de tempo do sync em Java puro, com o relógio recebido: cooldown manual, conta velha e backoff. */
public final class SyncPolicy {

    /** BR-03: cooldown de 15 minutos desde o início do último sync. */
    public static final Duration MANUAL_COOLDOWN = Duration.ofMinutes(15);
    /** BR-03: o agendador pega contas cujo último sucesso tem mais de 6 horas. */
    public static final Duration STALE_AFTER = Duration.ofHours(6);
    public static final Duration BASE_BACKOFF = Duration.ofMinutes(15);
    public static final Duration MAX_BACKOFF = Duration.ofHours(24);

    private SyncPolicy() {
    }

    public static Optional<Duration> cooldownRemaining(Instant lastSyncStartedAt, Instant now) {
        if (lastSyncStartedAt == null) {
            return Optional.empty();
        }
        Duration remaining = Duration.between(now, lastSyncStartedAt.plus(MANUAL_COOLDOWN));
        return remaining.isPositive() ? Optional.of(remaining) : Optional.empty();
    }

    public static Instant nextManualSyncAt(Instant lastSyncStartedAt) {
        return lastSyncStartedAt == null ? null : lastSyncStartedAt.plus(MANUAL_COOLDOWN);
    }

    public static boolean isStale(Instant lastSyncedAt, Instant now) {
        return lastSyncedAt == null || !lastSyncedAt.plus(STALE_AFTER).isAfter(now);
    }

    /** Backoff: 15 min vezes 2 elevado ao número de falhas seguidas, limitado a MAX_BACKOFF. */
    public static Duration backoff(int consecutiveFailures) {
        if (consecutiveFailures <= 0) {
            return Duration.ZERO;
        }
        int doublings = Math.min(consecutiveFailures, 16); // já passa do teto: evita overflow
        Duration wait = BASE_BACKOFF.multipliedBy(1L << doublings);
        return wait.compareTo(MAX_BACKOFF) > 0 ? MAX_BACKOFF : wait;
    }
}
