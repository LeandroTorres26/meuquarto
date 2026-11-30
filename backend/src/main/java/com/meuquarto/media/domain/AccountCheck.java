package com.meuquarto.media.domain;

/** Resposta de checkAccountExists: falha do provedor é um valor, não uma exceção. */
public enum AccountCheck {
    EXISTS,
    NOT_FOUND,
    UNAVAILABLE
}
