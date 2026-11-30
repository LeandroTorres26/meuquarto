package com.meuquarto.profile.domain;

import com.meuquarto.shared.domain.DomainException;
import com.meuquarto.shared.domain.ErrorKind;

/** Subclasse de DomainException: a leitura pública não achou nada; qualquer motivo dá a mesma resposta ao visitante. */
public final class PublicProfileException extends DomainException {

    public enum Problem {
        PROFILE_NOT_FOUND,
        ITEM_NOT_FOUND
    }

    private final Problem problem;

    public PublicProfileException(Problem problem) {
        super(problem.name(), ErrorKind.NOT_FOUND);
        this.problem = problem;
    }

    public Problem problem() {
        return problem;
    }
}
