package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.LengthRule;

/** Regra de tamanho do usuário (só ASCII, então chars e code points coincidem). */
final class UsernameLengthRule extends LengthRule<String, UsernameProblem> {

    UsernameLengthRule(int min, int max) {
        super(min, max);
    }

    @Override
    protected int lengthOf(String value) {
        return value.codePointCount(0, value.length());
    }

    @Override
    protected UsernameProblem tooShort() {
        return UsernameProblem.TOO_SHORT;
    }

    @Override
    protected UsernameProblem tooLong() {
        return UsernameProblem.TOO_LONG;
    }
}
