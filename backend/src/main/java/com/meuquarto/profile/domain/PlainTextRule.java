package com.meuquarto.profile.domain;

import com.meuquarto.profile.domain.ProfileException.Problem;
import com.meuquarto.shared.domain.ValidationRule;
import java.util.Optional;

/**
 * Regra de texto do dono: sem caracteres de controle; quebra de linha só onde o campo permite (bio). Não é
 * escape de HTML.
 */
final class PlainTextRule implements ValidationRule<String, Problem> {

    private final boolean allowLineBreaks;
    private final Problem problem;

    PlainTextRule(boolean allowLineBreaks, Problem problem) {
        this.allowLineBreaks = allowLineBreaks;
        this.problem = problem;
    }

    @Override
    public Optional<Problem> check(String value) {
        if (value != null && value.codePoints().anyMatch(this::isForbidden)) {
            return Optional.of(problem);
        }
        return Optional.empty();
    }

    private boolean isForbidden(int codePoint) {
        if (codePoint == '\n') {
            return !allowLineBreaks;
        }
        return Character.isISOControl(codePoint);
    }
}
