package com.meuquarto.media.infra;

import com.meuquarto.media.domain.AccountCheck;
import com.meuquarto.media.domain.ActivityEntry;
import com.meuquarto.media.domain.ActivityProvider;
import com.meuquarto.media.domain.ActivitySnapshot;
import com.meuquarto.media.domain.ActivityType;
import com.meuquarto.media.domain.CatalogEntry;
import com.meuquarto.media.domain.LinkHints;
import com.meuquarto.media.domain.LinkedAccountException;
import com.meuquarto.media.domain.LinkedAccountException.Problem;
import com.meuquarto.media.domain.ProviderId;
import com.meuquarto.media.domain.UsernameProblem;
import com.meuquarto.media.domain.UsernameRules;
import com.meuquarto.shared.domain.MediaCategory;
import com.meuquarto.shared.domain.ValidationRule;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * AniList tem dois papéis: estende HttpCatalogProvider (catálogo) e implementa ActivityProvider, como
 * Cachorro extends Animal implements Brincavel, Nadavel. É um só objeto; cada registro o vê pela sua interface.
 */
public final class AniListProvider extends HttpCatalogProvider implements ActivityProvider {

    public static final String CATALOG_NAME = "ANILIST";
    static final URI ENDPOINT = URI.create("https://graphql.anilist.co");
    static final Set<String> IMAGE_HOSTS = Set.of("s4.anilist.co");
    static final int MAX_ENTRIES = 500;

    private static final Logger log = LoggerFactory.getLogger(AniListProvider.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int MAX_RESULTS = 20;
    private static final int MAX_TITLE = 300;
    private static final int MAX_IMAGE_URL = 500;
    private static final int MIN_YEAR = 1800;
    private static final int MAX_YEAR = 2200;
    private static final Pattern NUMERIC_ID = Pattern.compile("[0-9]{1,10}");
    private static final List<MediaCategory> ACTIVITY_CATEGORIES = List.of(MediaCategory.ANIME, MediaCategory.MANGA);

    /** Campos de uma obra, comuns às consultas. idMal vira dica de link (FR-10a). */
    private static final String MEDIA_FIELDS =
            "id idMal isAdult title { romaji english } startDate { year } seasonYear coverImage { large }";

    private static final String SEARCH_QUERY = "query ($search: String, $type: MediaType) {"
            + " Page(page: 1, perPage: " + MAX_RESULTS + ") {"
            + " media(search: $search, type: $type, isAdult: false, sort: SEARCH_MATCH) { " + MEDIA_FIELDS + " } } }";

    private static final String FETCH_QUERY = "query ($id: Int, $type: MediaType) {"
            + " Media(id: $id, type: $type) { " + MEDIA_FIELDS + " } }";

    private static final String CHECK_QUERY = "query ($name: String) {"
            + " User(name: $name) { id }"
            + " MediaListCollection(userName: $name, type: ANIME, perChunk: 1, chunk: 1) { hasNextChunk } }";

    private static final String LIST_QUERY = "query ($name: String, $type: MediaType) {"
            + " MediaListCollection(userName: $name, type: $type,"
            + " status_in: [COMPLETED, CURRENT, PAUSED, REPEATING],"
            + " sort: UPDATED_TIME_DESC, forceSingleCompletedList: true, perChunk: " + MAX_ENTRIES + ", chunk: 1) {"
            + " lists { isCustomList entries { status updatedAt startedAt { year month day }"
            + " completedAt { year month day } media { " + MEDIA_FIELDS + " } } } } }";

    static final int MAL_BATCH = 50;
    private static final long MAX_MAL_ID = Integer.MAX_VALUE; // Int do GraphQL

    private static final String MAL_QUERY = "query ($ids: [Int], $type: MediaType) {"
            + " Page(page: 1, perPage: " + MAL_BATCH + ") {"
            + " media(idMal_in: $ids, type: $type) { " + MEDIA_FIELDS + " } } }";

    /** Status de lista aceitos (BR-10); PLANNING e DROPPED ficam de fora. */
    private enum ListStatus {
        COMPLETED(ActivityType.FINISHED),
        REPEATING(ActivityType.FINISHED),
        CURRENT(ActivityType.IN_PROGRESS),
        PAUSED(ActivityType.IN_PROGRESS);

        private final ActivityType type;

        ListStatus(ActivityType type) {
            this.type = type;
        }

        static Optional<ListStatus> of(String raw) {
            for (ListStatus status : values()) {
                if (status.name().equals(raw)) {
                    return Optional.of(status);
                }
            }
            return Optional.empty();
        }
    }

    private final URI endpoint;

    public AniListProvider(Clock clock) {
        this(HttpCatalogProvider.newClient(), clock, Duration.ofMinutes(10), ENDPOINT, REQUEST_TIMEOUT);
    }

    /** Só para testes (servidor local); o endereço nunca vem de configuração nem do usuário. */
    AniListProvider(HttpClient client, Clock clock, Duration cacheTtl, URI endpoint, Duration timeout) {
        super(client, clock, cacheTtl, timeout);
        this.endpoint = endpoint;
    }

    @Override
    public String catalogName() {
        return CATALOG_NAME;
    }

    @Override
    public boolean serves(MediaCategory category) {
        return ACTIVITY_CATEGORIES.contains(category);
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    protected URI searchUri(MediaCategory category, String query) {
        return endpoint;
    }

    @Override
    protected String searchBody(MediaCategory category, String query) {
        return body(SEARCH_QUERY, Map.of("search", query, "type", category.name()));
    }

    @Override
    protected URI fetchUri(MediaCategory category, String externalId) {
        if (externalId == null || !NUMERIC_ID.matcher(externalId).matches()) {
            throw new IllegalArgumentException("Not an AniList id");
        }
        return endpoint;
    }

    @Override
    protected String fetchBody(MediaCategory category, String externalId) {
        return body(FETCH_QUERY, Map.of("id", Long.parseLong(externalId), "type", category.name()));
    }

    @Override
    protected List<CatalogEntry> parseSearch(MediaCategory category, String body) {
        List<CatalogEntry> entries = new ArrayList<>();
        for (JsonNode node : JSON.readTree(body).path("data").path("Page").path("media")) {
            toWork(category, node).filter(entry -> !entry.adult()).ifPresent(entries::add);
            if (entries.size() == MAX_RESULTS) {
                break;
            }
        }
        return entries;
    }

    @Override
    protected Optional<CatalogEntry> parseFetch(MediaCategory category, String body) {
        return toWork(category, JSON.readTree(body).path("data").path("Media"));
    }

    @Override
    public ProviderId id() {
        return ProviderId.ANILIST;
    }

    @Override
    public Set<MediaCategory> categories() {
        return Set.copyOf(ACTIVITY_CATEGORIES);
    }

    /** Formato observado no cadastro, não uma especificação publicada; é propositalmente um pouco frouxo, quem decide é a checagem de existência. */
    @Override
    public List<ValidationRule<String, UsernameProblem>> usernameRules() {
        return UsernameRules.of(2, 20, "[a-z0-9_]+");
    }

    @Override
    public String normalizeUsername(String raw) {
        return ActivityProvider.super.normalizeUsername(raw).toLowerCase(Locale.ROOT);
    }

    /** 404 vale para usuário inexistente e também para lista privada. */
    @Override
    public AccountCheck checkAccountExists(String username) {
        try {
            requireValid(username);
            Reply reply = postJson(endpoint, body(CHECK_QUERY, Map.of("name", username)));
            if (reply.status() == 404) {
                return AccountCheck.NOT_FOUND;
            }
            if (reply.status() != 200) {
                return unavailable("HTTP " + reply.status());
            }
            boolean found = JSON.readTree(reply.body()).path("data").path("User").isObject();
            return found ? AccountCheck.EXISTS : unavailable("unexpected answer");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return unavailable("interrupted");
        } catch (IOException | RuntimeException e) {
            return unavailable(e.getClass().getSimpleName());
        }
    }

    @Override
    public ActivitySnapshot fetchActivity(String username) {
        try {
            requireValid(username);
            List<ActivityEntry> all = new ArrayList<>();
            for (MediaCategory category : ACTIVITY_CATEGORIES) {
                Reply reply = postJson(endpoint, body(LIST_QUERY, Map.of("name", username, "type", category.name())));
                if (reply.status() != 200) {
                    throw failed("HTTP " + reply.status());
                }
                all.addAll(parseList(category, reply.body()));
            }
            all.sort(Comparator.comparing(ActivityEntry::occurredAt).reversed());
            return new ActivitySnapshot(all.size() > MAX_ENTRIES ? all.subList(0, MAX_ENTRIES) : all);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failed("interrupted");
        } catch (LinkedAccountException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw failed(e.getClass().getSimpleName());
        }
    }

    /** Obras com os MAL ids dados, montadas como em fetchActivity: a mesma obra pelas duas plataformas é um item só (ADR 0005). */
    Map<Long, CatalogEntry> worksByMalId(MediaCategory category, Collection<Long> malIds)
            throws IOException, InterruptedException {
        Set<Long> unique = new LinkedHashSet<>();
        for (Long id : malIds) {
            if (id != null && id > 0 && id <= MAX_MAL_ID) {
                unique.add(id);
            }
        }
        List<Long> ids = List.copyOf(unique);
        Map<Long, CatalogEntry> found = new HashMap<>();
        for (int from = 0; from < ids.size(); from += MAL_BATCH) {
            List<Long> batch = ids.subList(from, Math.min(from + MAL_BATCH, ids.size()));
            Reply reply = postJson(endpoint, body(MAL_QUERY, Map.of("ids", batch, "type", category.name())));
            if (reply.status() != 200) {
                throw new IOException("HTTP " + reply.status());
            }
            for (JsonNode node : JSON.readTree(reply.body()).path("data").path("Page").path("media")) {
                long malId = node.path("idMal").asLong(0);
                if (malId > 0) {
                    toWork(category, node).ifPresent(work -> found.putIfAbsent(malId, work));
                }
            }
        }
        return found;
    }

    private List<ActivityEntry> parseList(MediaCategory category, String body) {
        JsonNode collection = JSON.readTree(body).path("data").path("MediaListCollection");
        if (!collection.isObject()) {
            throw new IllegalStateException("no list in the answer");
        }
        List<ActivityEntry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int skipped = 0;
        for (JsonNode list : collection.path("lists")) {
            if (list.path("isCustomList").asBoolean(false)) {
                continue; // uma lista personalizada repete entradas das listas reais
            }
            for (JsonNode node : list.path("entries")) {
                Optional<ActivityEntry> entry = toActivity(category, node);
                if (entry.isEmpty() || !seen.add(entry.get().work().externalId())) {
                    skipped++;
                } else {
                    entries.add(entry.get());
                }
            }
        }
        if (skipped > 0) {
            log.warn("Activity {} skipped {} unusable entries", id(), skipped);
        }
        return entries;
    }

    private static Optional<ActivityEntry> toActivity(MediaCategory category, JsonNode node) {
        try {
            Optional<ListStatus> status = ListStatus.of(node.path("status").asString(""));
            Optional<CatalogEntry> work = toWork(category, node.path("media"));
            if (status.isEmpty() || work.isEmpty() || work.get().adult()) {
                return Optional.empty(); // PLANNING, DROPPED, obra quebrada ou adulta (BR-08)
            }
            ActivityType type = status.get().type;
            JsonNode day = node.path(type == ActivityType.FINISHED ? "completedAt" : "startedAt");
            Optional<Instant> when = date(day).or(() -> updatedAt(node.path("updatedAt")));
            return when.map(time -> new ActivityEntry(work.get(), type, time));
        } catch (RuntimeException broken) {
            return Optional.empty(); // uma entrada malformada não esconde as outras
        }
    }

    private static Optional<CatalogEntry> toWork(MediaCategory category, JsonNode media) {
        long id = media.path("id").asLong(0);
        String title = bounded(firstText(media.path("title").path("romaji"), media.path("title").path("english")));
        if (id <= 0 || title.isEmpty()) {
            return Optional.empty();
        }
        Integer year = year(media.path("startDate").path("year")).or(() -> year(media.path("seasonYear"))).orElse(null);
        return Optional.of(new CatalogEntry(category, CATALOG_NAME, Long.toString(id), title, year,
                cover(media.path("coverImage").path("large").asString("")), media.path("isAdult").asBoolean(false),
                LinkHints.ofMalId(media.path("idMal").asLong(0))));
    }

    private static String firstText(JsonNode first, JsonNode second) {
        String text = first.asString("").strip();
        return text.isEmpty() ? second.asString("").strip() : text;
    }

    private static String bounded(String value) {
        return value.length() <= MAX_TITLE ? value : value.substring(0, MAX_TITLE);
    }

    private static Optional<Integer> year(JsonNode node) {
        int year = node.asInt(0);
        return year >= MIN_YEAR && year <= MAX_YEAR ? Optional.of(year) : Optional.empty();
    }

    private static Optional<Instant> date(JsonNode day) {
        int year = day.path("year").asInt(0);
        int month = day.path("month").asInt(0);
        int dayOfMonth = day.path("day").asInt(0);
        try {
            return year < MIN_YEAR || year > MAX_YEAR
                    ? Optional.empty()
                    : Optional.of(LocalDate.of(year, month, dayOfMonth).atStartOfDay(ZoneOffset.UTC).toInstant());
        } catch (DateTimeException impossible) {
            return Optional.empty();
        }
    }

    private static Optional<Instant> updatedAt(JsonNode seconds) {
        long value = seconds.asLong(0);
        return value > 0 ? Optional.of(Instant.ofEpochSecond(value)) : Optional.empty();
    }

    /** Só imagem https de host permitido, sem user info, porta nem fragmento; senão sem capa. */
    private static String cover(String raw) {
        if (raw.isEmpty() || raw.length() > MAX_IMAGE_URL) {
            return null;
        }
        try {
            URI uri = new URI(raw);
            boolean allowed = "https".equals(uri.getScheme()) && uri.getHost() != null
                    && IMAGE_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT))
                    && uri.getRawUserInfo() == null && uri.getPort() == -1 && uri.getRawFragment() == null;
            return allowed ? uri.toString() : null;
        } catch (URISyntaxException notAUrl) {
            return null;
        }
    }

    /** Corpo GraphQL: query constante mais variables (a entrada do usuário vive só nelas). */
    private static String body(String query, Map<String, Object> variables) {
        return JSON.writeValueAsString(Map.of("query", query, "variables", variables));
    }

    /** Defesa em profundidade: nada inválido é enviado. */
    private void requireValid(String username) {
        if (username == null || validateUsernameFormat(username).isPresent()) {
            throw new IllegalArgumentException("invalid username");
        }
    }

    private AccountCheck unavailable(String reason) {
        log.warn("Activity {} check failed: {}", id(), reason);
        return AccountCheck.UNAVAILABLE;
    }

    private LinkedAccountException failed(String reason) {
        log.warn("Activity {} fetch failed: {}", id(), reason);
        return new LinkedAccountException(Problem.PROVIDER_UNAVAILABLE);
    }
}
