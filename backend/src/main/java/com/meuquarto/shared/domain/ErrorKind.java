package com.meuquarto.shared.domain;

/** Classificação dos erros sem framework; a camada api decide o status HTTP de cada tipo. */
public enum ErrorKind {
    INVALID,
    CONFLICT,
    TOO_MANY,
    NOT_FOUND,
    UNAVAILABLE
}
