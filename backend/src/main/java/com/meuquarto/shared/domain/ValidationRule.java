package com.meuquarto.shared.domain;

import java.util.List;
import java.util.Optional;

/** Interface de uma regra: devolve o problema P ou vazio. Dois parâmetros de tipo, como Dupla<S, W> da disciplina. */
public interface ValidationRule<T, P> {

    Optional<P> check(T value);

    /** Método default: toda regra responde sim ou não sem repetir código. */
    default boolean accepts(T value) {
        return check(value).isEmpty();
    }

    /**
     * Método estático: pergunta a cada regra em ordem e devolve o primeiro problema (polimorfismo de subtipo,
     * como no PetShop).
     */
    static <T, P> Optional<P> firstProblem(List<? extends ValidationRule<T, P>> rules, T value) {
        for (ValidationRule<T, P> rule : rules) {
            Optional<P> problem = rule.check(value);
            if (problem.isPresent()) {
                return problem;
            }
        }
        return Optional.empty();
    }
}
