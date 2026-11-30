package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.ValidationRule;
import java.util.List;
import java.util.regex.Pattern;

/** Monta o par de regras (tamanho, depois caracteres); o tamanho vem primeiro para recusar texto enorme antes do regex. */
public final class UsernameRules {

    private UsernameRules() {}

    public static List<ValidationRule<String, UsernameProblem>> of(int minLength, int maxLength, String characters) {
        return List.of(
                new UsernameLengthRule(minLength, maxLength),
                new UsernamePatternRule(Pattern.compile(characters)));
    }
}
