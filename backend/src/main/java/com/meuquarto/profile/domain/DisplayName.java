package com.meuquarto.profile.domain;

import com.meuquarto.profile.domain.ProfileException.Problem;
import com.meuquarto.shared.domain.ValidationRule;
import java.util.List;
import java.util.Optional;

/** Nome no topo do perfil: texto simples, 1 a 40 caracteres, validado pela mesma lista de ValidationRule do Slug. */
public record DisplayName(String value) {

    public static final int MIN_LENGTH = 1;
    public static final int MAX_LENGTH = 40;

    private static final List<ValidationRule<String, Problem>> RULES = List.of(
            new DisplayNameLengthRule(),
            new PlainTextRule(false, Problem.DISPLAY_NAME_INVALID));

    public DisplayName {
        Optional<Problem> problem = check(value);
        if (problem.isPresent()) {
            throw new ProfileException(problem.get());
        }
    }

    public static DisplayName of(String raw) {
        return new DisplayName(normalize(raw));
    }

    public static String normalize(String raw) {
        return raw == null ? "" : raw.strip();
    }

    public static Optional<Problem> check(String normalized) {
        return ValidationRule.firstProblem(RULES, normalized);
    }

    @Override
    public String toString() {
        return value;
    }
}
