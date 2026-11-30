package com.meuquarto.profile.domain;

import com.meuquarto.shared.domain.DomainException;
import com.meuquarto.shared.domain.ErrorKind;

/** Subclasse de DomainException: regra da coleção violada; problem() é o código do erro. */
public final class CollectionException extends DomainException {

    public enum Problem {
        /** Item inexistente ou de outro dono (mesma resposta de propósito). */
        ITEM_NOT_FOUND(ErrorKind.NOT_FOUND),
        /** FR-09: item que também veio de sync só pode ser ocultado. */
        CANNOT_REMOVE_SYNCED(ErrorKind.CONFLICT),
        CATALOG_UNAVAILABLE(ErrorKind.UNAVAILABLE),
        /** BR-08: obra adulta não é aceita na P2. */
        ADULT_NOT_ALLOWED(ErrorKind.INVALID),
        NOTE_TOO_LONG(ErrorKind.INVALID),
        NOTE_INVALID(ErrorKind.INVALID),
        INVALID_SORT(ErrorKind.INVALID),
        EMPTY_UPDATE(ErrorKind.INVALID);

        private final ErrorKind kind;

        Problem(ErrorKind kind) {
            this.kind = kind;
        }
    }

    private final Problem problem;

    public CollectionException(Problem problem) {
        super(problem.name(), problem.kind);
        this.problem = problem;
    }

    public Problem problem() {
        return problem;
    }
}
