package com.meuquarto.profile.domain;

import com.meuquarto.shared.domain.DomainException;
import com.meuquarto.shared.domain.ErrorKind;

/** Subclasse de DomainException: regra de destaque violada; problem() é o código do erro. */
public final class HighlightException extends DomainException {

    public enum Problem {
        /** BR-02: a lista já está no limite de destaques (conflito de estado, não entrada inválida). */
        HIGHLIGHT_LIMIT_REACHED(ErrorKind.CONFLICT),
        /** Item de outro dono ou inexistente: mesma resposta de propósito. */
        NOT_IN_COLLECTION(ErrorKind.NOT_FOUND),
        ITEM_HIDDEN(ErrorKind.CONFLICT),
        CATEGORY_MISMATCH(ErrorKind.INVALID),
        /** BR-07: uma obra aparece uma vez por lista. */
        ALREADY_HIGHLIGHTED(ErrorKind.CONFLICT),
        HIGHLIGHT_NOT_FOUND(ErrorKind.NOT_FOUND),
        INVALID_ORDER(ErrorKind.INVALID);

        private final ErrorKind kind;

        Problem(ErrorKind kind) {
            this.kind = kind;
        }
    }

    private final Problem problem;

    public HighlightException(Problem problem) {
        super(problem.name(), problem.kind);
        this.problem = problem;
    }

    public Problem problem() {
        return problem;
    }
}
