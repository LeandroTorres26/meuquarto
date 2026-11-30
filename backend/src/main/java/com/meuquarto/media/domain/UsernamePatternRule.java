package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.ValidationRule;
import java.util.Optional;
import java.util.regex.Pattern;

/** O nome inteiro tem de casar com o padrão, para não levar /, ?, #, @ nem espaços a um URL (SSRF). Usa matches(), nunca find(). */
final class UsernamePatternRule implements ValidationRule<String, UsernameProblem> {

    private final Pattern allowed;

    UsernamePatternRule(Pattern allowed) {
        this.allowed = allowed;
    }

    @Override
    public Optional<UsernameProblem> check(String value) {
        return allowed.matcher(value).matches() ? Optional.empty() : Optional.of(UsernameProblem.INVALID_CHARACTERS);
    }
}
