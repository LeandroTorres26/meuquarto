package com.meuquarto.shared.domain;

import java.time.Duration;
import java.util.Optional;

/**
 * Base abstrata dos erros de negócio: não existe "erro genérico", sempre se lança um específico. Cada
 * subclasse passa código e tipo em super(code, kind).
 */
public abstract class DomainException extends RuntimeException {

    private final String code;
    private final ErrorKind kind;

    protected DomainException(String code, ErrorKind kind) {
        super(code);
        this.code = code;
        this.kind = kind;
    }

    public String code() {
        return code;
    }

    public ErrorKind kind() {
        return kind;
    }

    /** Espera sugerida ao cliente; só os erros de limite de tentativas sobrescrevem. */
    public Optional<Duration> retryAfter() {
        return Optional.empty();
    }
}
