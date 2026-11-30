package com.meuquarto.media.infra;

import com.meuquarto.media.domain.ActivityEntry;
import com.meuquarto.media.domain.ActivityType;
import com.meuquarto.media.domain.CatalogEntry;
import com.meuquarto.media.domain.ProviderId;
import com.meuquarto.media.domain.UsernameProblem;
import com.meuquarto.media.domain.UsernameRules;
import com.meuquarto.shared.domain.MediaCategory;
import com.meuquarto.shared.domain.ValidationRule;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Primeira folha de RssActivityProvider: só diz onde está o feed (baseUri, feedPath) e como um item vira ActivityEntry (toEntry). */
public final class LetterboxdProvider extends RssActivityProvider {

    static final URI BASE = URI.create("https://letterboxd.com");

    static final Set<String> IMAGE_HOSTS = Set.of("a.ltrbxd.com", "image.tmdb.org");

    private static final String TMDB = "TMDB";
    private static final String ANY_NAMESPACE = "*";
    private static final Pattern TMDB_ID = Pattern.compile("[0-9]{1,10}");
    private static final Pattern IMG_SRC = Pattern.compile("<img\\s[^>]*?src\\s*=\\s*[\"']([^\"'<>\\s]{1,500})[\"']",
            Pattern.CASE_INSENSITIVE);
    private static final int MAX_TITLE = 300;
    private static final int MAX_DESCRIPTION = 20_000;
    private static final int MIN_YEAR = 1870;
    private static final int MAX_YEAR = 2200;

    private final URI base;

    public LetterboxdProvider() {
        this(HttpCatalogProvider.newClient(), BASE, REQUEST_TIMEOUT);
    }

    /** Só para testes (servidor local); o endereço nunca vem de configuração nem do usuário. */
    LetterboxdProvider(HttpClient client, URI base, Duration timeout) {
        super(client, timeout);
        this.base = base;
    }

    @Override
    public ProviderId id() {
        return ProviderId.LETTERBOXD;
    }

    @Override
    public Set<MediaCategory> categories() {
        return Set.of(MediaCategory.MOVIE);
    }

    /** Formato observado no cadastro, não uma especificação publicada; se a realidade for mais frouxa recusamos por segurança, nunca o contrário. */
    @Override
    public List<ValidationRule<String, UsernameProblem>> usernameRules() {
        return UsernameRules.of(2, 15, "[a-z0-9_]+");
    }

    @Override
    public String normalizeUsername(String raw) {
        return super.normalizeUsername(raw).toLowerCase(Locale.ROOT);
    }

    @Override
    protected URI baseUri() {
        return base;
    }

    @Override
    protected String feedPath(String encodedUsername) {
        return "/" + encodedUsername + "/rss/";
    }

    @Override
    protected Optional<ActivityEntry> toEntry(Element item, String feedQuery) {
        if (!isDiaryEntry(text(item, "guid"))) {
            return Optional.empty(); // uma lista, ou algo que não é registro de filme
        }
        String movieId = text(item, "movieId");
        String title = text(item, "filmTitle");
        if (!TMDB_ID.matcher(movieId).matches() || Long.parseLong(movieId) <= 0 || title.isEmpty()) {
            return Optional.empty(); // sem filme TMDB (série só tem tvId): não pode ser a obra canônica
        }
        Optional<Instant> when = watchedAt(text(item, "watchedDate"), text(item, "pubDate"));
        if (when.isEmpty()) {
            return Optional.empty();
        }
        CatalogEntry work = new CatalogEntry(MediaCategory.MOVIE, TMDB, Long.toString(Long.parseLong(movieId)),
                bounded(title, MAX_TITLE), year(text(item, "filmYear")), poster(text(item, "description")), false);
        return Optional.of(new ActivityEntry(work, ActivityType.FINISHED, when.get()));
    }

    private static boolean isDiaryEntry(String guid) {
        return guid.startsWith("letterboxd-review-") || guid.startsWith("letterboxd-watch-");
    }

    private static Optional<Instant> watchedAt(String watchedDate, String pubDate) {
        try {
            return Optional.of(LocalDate.parse(watchedDate).atStartOfDay(ZoneOffset.UTC).toInstant());
        } catch (DateTimeParseException noDay) {
            try {
                return Optional.of(ZonedDateTime.parse(pubDate, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
            } catch (DateTimeParseException noDate) {
                return Optional.empty();
            }
        }
    }

    private static Integer year(String raw) {
        if (raw.length() == 4 && raw.chars().allMatch(Character::isDigit)) {
            int year = Integer.parseInt(raw);
            return year >= MIN_YEAR && year <= MAX_YEAR ? year : null;
        }
        return null;
    }

    private static String poster(String description) {
        Matcher match = IMG_SRC.matcher(bounded(description, MAX_DESCRIPTION));
        if (!match.find()) {
            return null;
        }
        try {
            URI uri = new URI(match.group(1));
            boolean allowed = "https".equals(uri.getScheme()) && uri.getHost() != null
                    && IMAGE_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT))
                    && uri.getRawUserInfo() == null && uri.getPort() == -1 && uri.getRawFragment() == null;
            return allowed ? uri.toString() : null;
        } catch (URISyntaxException notAUrl) {
            return null;
        }
    }

    private static String text(Element item, String localName) {
        NodeList found = item.getElementsByTagNameNS(ANY_NAMESPACE, localName);
        return found.getLength() == 0 ? "" : found.item(0).getTextContent().strip();
    }

    private static String bounded(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
