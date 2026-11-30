package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.DomainException;
import com.meuquarto.shared.domain.ErrorKind;
import java.time.Duration;
import java.util.Optional;

/** BR-03: conta sincronizada há pouco; o dono espera retryAfter(). Responde 429. */
public final class SyncCooldownException extends DomainException {

    private final Duration retryAfter;

    public SyncCooldownException(Duration retryAfter) {
        super("SYNC_COOLDOWN", ErrorKind.TOO_MANY);
        this.retryAfter = retryAfter;
    }

    @Override
    public Optional<Duration> retryAfter() {
        return Optional.of(retryAfter);
    }
}
