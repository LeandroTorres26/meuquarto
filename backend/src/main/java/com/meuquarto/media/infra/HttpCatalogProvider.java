package com.meuquarto.media.infra;

import com.meuquarto.media.domain.CatalogEntry;
import com.meuquarto.media.domain.CatalogProvider;
import com.meuquarto.shared.domain.MediaCategory;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Base dos catálogos HTTP: o template method (search e fetch) fica aqui e cada plataforma preenche os passos abstratos.
 * Falha vira resposta vazia e um aviso que nunca traz URL nem header, para nenhum segredo ir parar no log.
 */
public abstract class HttpCatalogProvider implements CatalogProvider {

    public static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    public static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);
    static final int MAX_BODY_BYTES = 2 * 1024 * 1024;
    static final int MAX_CACHE_ENTRIES = 500;

    private static final Logger log = LoggerFactory.getLogger(HttpCatalogProvider.class);

    private record Cached(String body, Instant expiresAt) {}

    private final HttpClient client;
    private final Clock clock;
    private final Duration cacheTtl;
    private final Duration requestTimeout;
    private final Map<String, Cached> cache = new HashMap<>();

    protected HttpCatalogProvider(HttpClient client, Clock clock, Duration cacheTtl) {
        this(client, clock, cacheTtl, REQUEST_TIMEOUT);
    }

    protected HttpCatalogProvider(HttpClient client, Clock clock, Duration cacheTtl, Duration requestTimeout) {
        this.client = client;
        this.clock = clock;
        this.cacheTtl = cacheTtl;
        this.requestTimeout = requestTimeout;
    }

    /** Sem redirects: um catálogo nunca precisa nos mandar para outro lugar. */
    public static HttpClient newClient() {
        return HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public final List<CatalogEntry> search(MediaCategory category, String query) {
        if (!isAvailable() || !serves(category)) {
            return List.of();
        }
        return load(() -> new Call(searchUri(category, query), searchBody(category, query))).map(body -> parse(() -> parseSearch(category, body), List.<CatalogEntry>of()))
                .orElse(List.of());
    }

    @Override
    public final Optional<CatalogEntry> fetch(MediaCategory category, String externalId) {
        if (!isAvailable() || !serves(category)) {
            return Optional.empty();
        }
        return load(() -> new Call(fetchUri(category, externalId), fetchBody(category, externalId)))
                .flatMap(body -> parse(() -> parseFetch(category, body), Optional.<CatalogEntry>empty()));
    }

    private record Call(URI uri, String body) {}

    protected record Reply(int status, String body) {}

    private interface Step<T> {
        T run();
    }

    private <T> T parse(Step<T> step, T fallback) {
        try {
            return step.run();
        } catch (RuntimeException e) {
            failed("unreadable response (" + e.getClass().getSimpleName() + ")");
            return fallback;
        }
    }

    private Optional<String> load(Step<Call> callStep) {
        Call call;
        try {
            call = callStep.run();
        } catch (RuntimeException e) {
            return failed("bad request (" + e.getClass().getSimpleName() + ")");
        }
        String key = call.uri() + (call.body() == null ? "" : "\n" + call.body());
        Optional<String> hit = cached(key);
        if (hit.isPresent()) {
            return hit;
        }
        try {
            Optional<String> body = download(call);
            body.ifPresent(text -> store(key, text));
            return body;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return failed("interrupted");
        } catch (IOException | RuntimeException e) {
            return failed(e.getClass().getSimpleName());
        }
    }

    private Optional<String> download(Call call) throws IOException, InterruptedException {
        Reply reply = attempt(call);
        if (reply.status() == 401 && onUnauthorized()) {
            reply = attempt(call); // nova tentativa, com a credencial que a folha renovou
        }
        if (reply.status() != 200) {
            return failed("HTTP " + reply.status());
        }
        return Optional.of(reply.body());
    }

    private Reply attempt(Call call) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(call.uri())
                .timeout(requestTimeout)
                .header("Accept", "application/json");
        if (call.body() == null) {
            request.GET();
        } else {
            request.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(call.body()));
        }
        authorize(request);
        return send(request.build());
    }

    /** POST de corpo JSON com os mesmos limites seguros, para a subclasse que fala com a mesma API fora do catálogo (atividade do AniList). */
    protected final Reply postJson(URI uri, String jsonBody) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .timeout(requestTimeout)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody));
        authorize(request);
        return send(request.build());
    }

    private Reply send(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = response.body()) {
            if (response.statusCode() != 200) {
                return new Reply(response.statusCode(), "");
            }
            byte[] bytes = in.readNBytes(MAX_BODY_BYTES + 1);
            if (bytes.length > MAX_BODY_BYTES) {
                throw new IOException("response too large");
            }
            return new Reply(200, new String(bytes, StandardCharsets.UTF_8));
        }
    }

    private <T> Optional<T> failed(String reason) {
        log.warn("Catalog {} failed: {}", catalogName(), reason);
        return Optional.empty();
    }

    private synchronized Optional<String> cached(String key) {
        Cached entry = cache.get(key);
        if (entry == null || !entry.expiresAt().isAfter(clock.instant())) {
            return Optional.empty();
        }
        return Optional.of(entry.body());
    }

    private synchronized void store(String key, String body) {
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            Instant now = clock.instant();
            cache.values().removeIf(entry -> !entry.expiresAt().isAfter(now));
            if (cache.size() >= MAX_CACHE_ENTRIES) {
                cache.clear();
            }
        }
        cache.put(key, new Cached(body, clock.instant().plus(cacheTtl)));
    }

    protected abstract URI searchUri(MediaCategory category, String query);

    protected abstract URI fetchUri(MediaCategory category, String externalId);

    protected abstract List<CatalogEntry> parseSearch(MediaCategory category, String body);

    protected abstract Optional<CatalogEntry> parseFetch(MediaCategory category, String body);

    /** Passo opcional: corpo JSON de busca que precisa ser POST (GraphQL); o padrão null mantém o GET. */
    protected String searchBody(MediaCategory category, String query) {
        return null;
    }

    protected String fetchBody(MediaCategory category, String externalId) {
        return null;
    }

    /** Passo opcional: a plataforma respondeu 401; quem tem credencial que expira (IGDB) a descarta e devolve true para repetir a chamada uma vez. */
    protected boolean onUnauthorized() {
        return false;
    }

    protected void authorize(HttpRequest.Builder request) {
        // catálogo público: nada a acrescentar
    }
}
