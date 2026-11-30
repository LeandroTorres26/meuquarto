package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.DomainException;
import com.meuquarto.shared.domain.ErrorKind;

/** Regra de conta vinculada violada; problem() é também o código de erro da API. */
public final class LinkedAccountException extends DomainException {

    public enum Problem {
        INVALID_USERNAME(ErrorKind.INVALID),
        ACCOUNT_NOT_FOUND_ON_PROVIDER(ErrorKind.INVALID),
        PROVIDER_UNAVAILABLE(ErrorKind.UNAVAILABLE),
        ALREADY_LINKED(ErrorKind.CONFLICT),
        /** Não existe ou é de outro usuário (a resposta é a mesma de propósito). */
        LINKED_ACCOUNT_NOT_FOUND(ErrorKind.NOT_FOUND),
        SYNC_NOT_SUPPORTED(ErrorKind.INVALID);

        private final ErrorKind kind;

        Problem(ErrorKind kind) {
            this.kind = kind;
        }
    }

    private final Problem problem;

    public LinkedAccountException(Problem problem) {
        super(problem.name(), problem.kind);
        this.problem = problem;
    }

    public Problem problem() {
        return problem;
    }
}
