package com.meuquarto.profile.domain;

import com.meuquarto.shared.domain.DomainException;
import com.meuquarto.shared.domain.ErrorKind;

/** Subclasse de DomainException: regra do editor de perfil violada; problem() é o código do erro. */
public final class ProfileException extends DomainException {

    public enum Problem {
        DISPLAY_NAME_REQUIRED(ErrorKind.INVALID),
        DISPLAY_NAME_TOO_LONG(ErrorKind.INVALID),
        DISPLAY_NAME_INVALID(ErrorKind.INVALID),
        BIO_TOO_LONG(ErrorKind.INVALID),
        BIO_INVALID(ErrorKind.INVALID),
        THEME_UNKNOWN(ErrorKind.INVALID),
        PROFILE_NOT_FOUND(ErrorKind.NOT_FOUND);

        private final ErrorKind kind;

        Problem(ErrorKind kind) {
            this.kind = kind;
        }
    }

    private final Problem problem;

    public ProfileException(Problem problem) {
        super(problem.name(), problem.kind);
        this.problem = problem;
    }

    public Problem problem() {
        return problem;
    }
}
