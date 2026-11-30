package com.meuquarto.shared.domain;

import java.util.Optional;

/** Template method de "tamanho entre mínimo e máximo": cada subclasse define como medir e qual problema devolver. */
public abstract class LengthRule<T, P> implements ValidationRule<T, P> {

    private final int min;
    private final int max;

    protected LengthRule(int min, int max) {
        if (min < 0 || max < min) {
            throw new IllegalArgumentException("Invalid length bounds");
        }
        this.min = min;
        this.max = max;
    }

    protected abstract int lengthOf(T value);

    protected abstract P tooShort();

    protected abstract P tooLong();

    @Override
    public final Optional<P> check(T value) {
        int length = value == null ? 0 : lengthOf(value);
        if (length < min) {
            return Optional.of(tooShort());
        }
        if (length > max) {
            return Optional.of(tooLong());
        }
        return Optional.empty();
    }
}
