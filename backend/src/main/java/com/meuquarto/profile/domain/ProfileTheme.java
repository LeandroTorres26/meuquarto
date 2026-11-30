package com.meuquarto.profile.domain;

import java.util.Arrays;
import java.util.Optional;

public enum ProfileTheme {
    NOITE("noite"),
    DIA("dia"),
    LOCADORA("locadora"),
    ESTUFA("estufa");

    public static final ProfileTheme DEFAULT = NOITE;

    private final String id;

    ProfileTheme(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static ProfileTheme of(String id) {
        return find(id).orElseThrow(() -> new ProfileException(ProfileException.Problem.THEME_UNKNOWN));
    }

    public static Optional<ProfileTheme> find(String id) {
        return Arrays.stream(values()).filter(theme -> theme.id.equals(id)).findFirst();
    }
}
