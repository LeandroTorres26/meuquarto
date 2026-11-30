package com.meuquarto.profile.domain;

import com.meuquarto.profile.domain.CollectionException.Problem;

/** Nota pessoal do item: texto curto e simples. Nada aqui interpreta HTML ou Markdown; a UI deve exibir como texto. */
public final class Note {

    public static final int MAX_LENGTH = 140;

    private Note() {}

    public static String clean(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.strip();
        if (text.isEmpty()) {
            return null;
        }
        if (text.codePointCount(0, text.length()) > MAX_LENGTH) {
            throw new CollectionException(Problem.NOTE_TOO_LONG);
        }
        if (text.codePoints().anyMatch(Character::isISOControl)) {
            throw new CollectionException(Problem.NOTE_INVALID);
        }
        return text;
    }
}
