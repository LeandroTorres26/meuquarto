package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.ValidationRule;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Perfil da conta em cada plataforma: host fixo, e só o usuário validado e codificado é anexado.
 * Guarda também as regras de formato das plataformas só de link (sem provider).
 */
public final class ProfileUrls {

    /** Letras, dígitos, _ . -; nunca só pontos (seria "." ou ".." no caminho). */
    private static final String LINK_ONLY_CHARACTERS = "(?!\\.+\\z)[A-Za-z0-9_.-]+";
    private static final Pattern SAFE_NAME = Pattern.compile(LINK_ONLY_CHARACTERS);
    private static final int MAX_NAME = 64;
    private static final Pattern STEAM_ID64 = Pattern.compile("7656[0-9]{13}");

    private ProfileUrls() {}

    public static Optional<String> urlFor(ProviderId platform, String username) {
        if (platform == null || username == null || username.length() > MAX_NAME
                || !SAFE_NAME.matcher(username).matches()) {
            return Optional.empty();
        }
        String name = URLEncoder.encode(username, StandardCharsets.UTF_8);
        return Optional.of(switch (platform) {
            case LETTERBOXD -> "https://letterboxd.com/" + name + "/";
            case ANILIST -> "https://anilist.co/user/" + name + "/";
            case MYANIMELIST -> "https://myanimelist.net/profile/" + name;
            case LASTFM -> "https://www.last.fm/user/" + name;
            case STEAM -> STEAM_ID64.matcher(username).matches()
                    ? "https://steamcommunity.com/profiles/" + name
                    : "https://steamcommunity.com/id/" + name;
            case GOODREADS -> "https://www.goodreads.com/user/show/" + name;
            case BACKLOGGD -> "https://backloggd.com/u/" + name + "/";
            case TRAKT -> "https://trakt.tv/users/" + name;
            case STORYGRAPH -> "https://app.thestorygraph.com/profile/" + name;
        });
    }

    public static List<ValidationRule<String, UsernameProblem>> linkOnlyUsernameRules() {
        return UsernameRules.of(1, 40, LINK_ONLY_CHARACTERS);
    }
}
