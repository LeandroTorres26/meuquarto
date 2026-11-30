package com.meuquarto.profile.domain;

import com.meuquarto.profile.domain.ProfileException.Problem;
import com.meuquarto.shared.domain.LengthRule;

/** Regra de tamanho da bio: 0 a 160 caracteres, por code points. */
final class BioLengthRule extends LengthRule<String, Problem> {

    BioLengthRule() {
        super(0, Bio.MAX_LENGTH);
    }

    @Override
    protected int lengthOf(String value) {
        return value.codePointCount(0, value.length());
    }

    @Override
    protected Problem tooShort() {
        // O mínimo é 0, então o template nunca pede isto.
        throw new IllegalStateException("a bio has no minimum length");
    }

    @Override
    protected Problem tooLong() {
        return Problem.BIO_TOO_LONG;
    }
}
