package com.meuquarto.media.infra;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.json.JsonMapper;

/** Stub local da API v2 do MyAnimeList: registra cada requisição e nunca leva o client id na URL. */
final class MyAnimeListStub implements AutoCloseable {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Pattern PATH = Pattern.compile("/v2/users/([^/]+)/(animelist|mangalist)");

    record Request(String path, String rawQuery, String clientIdHeader) {}

    final List<Request> requests = new CopyOnWriteArrayList<>();
    final String clientId;
    final Map<String, List<Map<String, Object>>> anime = new ConcurrentHashMap<>();
    final Map<String, List<Map<String, Object>>> manga = new ConcurrentHashMap<>();
    final List<String> privateLists = new CopyOnWriteArrayList<>();
    volatile int status = 0;
    volatile String forcedBody;
    volatile long delayMillis = 0;

    private final HttpServer server;

    MyAnimeListStub(String clientId) {
        this.clientId = clientId;
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext("/", exchange -> {
            try {
                String path = exchange.getRequestURI().getRawPath();
                String query = String.valueOf(exchange.getRequestURI().getRawQuery());
                requests.add(new Request(path, query, exchange.getRequestHeaders().getFirst("X-MAL-CLIENT-ID")));
                if (delayMillis > 0) {
                    Thread.sleep(delayMillis);
                }
                int code = 200;
                String body;
                Matcher match = PATH.matcher(path);
                if (status != 0) {
                    code = status;
                    body = forcedBody == null ? "" : forcedBody;
                    if (code == 302) {
                        exchange.getResponseHeaders().add("Location", "/v2/elsewhere");
                    }
                } else if (forcedBody != null) {
                    body = forcedBody;
                } else if (!clientId.equals(exchange.getRequestHeaders().getFirst("X-MAL-CLIENT-ID"))) {
                    code = 401;
                    body = "{\"error\":\"invalid_token\"}";
                } else if (!match.matches()) {
                    code = 404;
                    body = "{\"error\":\"not_found\"}";
                } else {
                    String name = URLDecoder.decode(match.group(1), StandardCharsets.UTF_8);
                    String list = match.group(2);
                    if (!anime.containsKey(name) && !manga.containsKey(name)) {
                        code = 404;
                        body = "{\"error\":\"not_found\"}";
                    } else if (privateLists.contains(name) || privateLists.contains(name + ":" + list)) {
                        code = 403;
                        body = "{\"error\":\"forbidden\"}";
                    } else {
                        body = page(name, list, parse(query));
                    }
                }
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                if (bytes.length == 0) {
                    exchange.sendResponseHeaders(code, -1);
                } else {
                    exchange.sendResponseHeaders(code, bytes.length);
                    exchange.getResponseBody().write(bytes);
                }
            } catch (IOException | InterruptedException clientGaveUp) {
                // cliente que estourou o timeout fecha a conexão enquanto o stub ainda responde
            } finally {
                exchange.close();
            }
        });
        server.setExecutor(Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable);
            thread.setDaemon(true); // handler lento (testes de timeout) não pode travar a próxima requisição
            return thread;
        }));
        server.start();
    }

    URI uri() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/v2/");
    }

    @Override
    public void close() {
        server.stop(0);
    }

    void reset() {
        requests.clear();
        anime.clear();
        manga.clear();
        privateLists.clear();
        status = 0;
        forcedBody = null;
        delayMillis = 0;
    }

    void user(String name, List<Map<String, Object>> animeList, List<Map<String, Object>> mangaList) {
        anime.put(name, animeList);
        manga.put(name, mangaList);
    }

    List<Request> listRequests() {
        return requests.stream().filter(r -> PATH.matcher(r.path()).matches()).toList();
    }

    private String page(String name, String list, Map<String, String> query) {
        List<Map<String, Object>> all = (list.equals("animelist") ? anime : manga).getOrDefault(name, List.of());
        int limit = Math.min(Integer.parseInt(query.getOrDefault("limit", "100")), 1000);
        int offset = Integer.parseInt(query.getOrDefault("offset", "0"));
        List<Map<String, Object>> slice = all.subList(Math.min(offset, all.size()), Math.min(offset + limit, all.size()));
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("data", slice);
        Map<String, Object> paging = new LinkedHashMap<>();
        if (offset + limit < all.size()) {
            paging.put("next", "https://next.invalid/v2/users/" + name + "/" + list + "?offset=" + (offset + limit)
                    + "&limit=" + limit);
        }
        answer.put("paging", paging);
        return JSON.writeValueAsString(answer);
    }

    private static Map<String, String> parse(String raw) {
        Map<String, String> query = new LinkedHashMap<>();
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                query.put(pair.substring(0, eq), URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
            }
        }
        return query;
    }

    static Map<String, Object> entry(long malId, String status, boolean repeating, boolean manga, String start,
            String finish, String updatedAt) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("id", malId);
        node.put("title", "MAL title " + malId);
        node.put("main_picture", Map.of("medium", "https://cdn.myanimelist.net/images/x/" + malId + ".jpg"));
        Map<String, Object> listStatus = new LinkedHashMap<>();
        listStatus.put("status", status);
        listStatus.put("score", 8);
        listStatus.put(manga ? "num_chapters_read" : "num_episodes_watched", 3);
        listStatus.put(manga ? "is_rereading" : "is_rewatching", repeating);
        listStatus.put("updated_at", updatedAt);
        if (start != null) {
            listStatus.put("start_date", start);
        }
        if (finish != null) {
            listStatus.put("finish_date", finish);
        }
        return Map.of("node", node, "list_status", listStatus);
    }

    static Map<String, Object> anime(long malId, String status, String updatedAt) {
        return entry(malId, status, false, false, null, null, updatedAt);
    }

    static Map<String, Object> manga(long malId, String status, String updatedAt) {
        return entry(malId, status, false, true, null, null, updatedAt);
    }

    static List<Map<String, Object>> completed(long firstId, int count) {
        List<Map<String, Object>> entries = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            entries.add(anime(firstId + i, "completed", java.time.Instant.parse("2026-10-30T12:00:00Z")
                    .minusSeconds(60L * i).toString().replace("Z", "+00:00")));
        }
        return entries;
    }
}
