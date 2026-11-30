package com.meuquarto.profile.domain;

import com.meuquarto.shared.domain.ValidationRule;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Endereço público do perfil (BR-01): 3 a 30 caracteres a-z, 0-9 e hífens simples, fora das palavras reservadas. */
public record Slug(String value) {

    public static final int MIN_LENGTH = 3;
    public static final int MAX_LENGTH = 30;

    /** Em ordem: o primeiro problema encontrado é o reportado (polimorfismo sobre a lista). */
    private static final List<ValidationRule<String, Problem>> RULES = List.of(
            new SlugLengthRule(),
            new SlugCharactersRule(),
            new SlugHyphenRule(),
            new SlugReservedRule());

    public Slug {
        Problem problem = check(value).orElse(null);
        if (problem != null) {
            throw new InvalidSlugException(problem);
        }
    }

    public static Slug of(String raw) {
        return new Slug(normalize(raw));
    }

    public static String normalize(String raw) {
        return raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
    }

    public static Optional<Problem> check(String normalized) {
        return ValidationRule.firstProblem(RULES, normalized);
    }

    @Override
    public String toString() {
        return value;
    }

    public enum Problem {
        TOO_SHORT,
        TOO_LONG,
        INVALID_CHARACTERS,
        INVALID_HYPHEN,
        RESERVED
    }
}
