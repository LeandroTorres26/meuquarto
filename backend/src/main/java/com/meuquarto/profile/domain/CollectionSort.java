package com.meuquarto.profile.domain;

import com.meuquarto.profile.domain.CollectionException.Problem;
import java.util.Locale;

public enum CollectionSort {
    RECENT, TITLE, YEAR;

    public static CollectionSort parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return RECENT;
        }
        try {
            return valueOf(raw.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            throw new CollectionException(Problem.INVALID_SORT);
        }
    }
}
