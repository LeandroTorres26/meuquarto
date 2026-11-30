package com.meuquarto.profile.domain;

import com.meuquarto.shared.domain.DomainException;
import com.meuquarto.shared.domain.ErrorKind;

/** Subclasse de DomainException: regra do "Agora" violada; problem() é o código do erro. */
public final class NowException extends DomainException {

    public enum Problem {
        /** Item de outro dono ou inexistente: mesma resposta de propósito. */
        NOT_IN_COLLECTION(ErrorKind.NOT_FOUND),
        ITEM_HIDDEN(ErrorKind.CONFLICT),
        CATEGORY_MISMATCH(ErrorKind.INVALID),
        ITEM_REQUIRED(ErrorKind.INVALID),
        UNEXPECTED_ITEM(ErrorKind.INVALID);

        private final ErrorKind kind;

        Problem(ErrorKind kind) {
            this.kind = kind;
        }
    }

    private final Problem problem;

    public NowException(Problem problem) {
        super(problem.name(), problem.kind);
        this.problem = problem;
    }

    public Problem problem() {
        return problem;
    }
}
