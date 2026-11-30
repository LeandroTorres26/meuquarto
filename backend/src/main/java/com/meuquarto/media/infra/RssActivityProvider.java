package com.meuquarto.media.infra;

import com.meuquarto.media.domain.AccountCheck;
import com.meuquarto.media.domain.ActivityEntry;
import com.meuquarto.media.domain.ActivityProvider;
import com.meuquarto.media.domain.ActivitySnapshot;
import com.meuquarto.media.domain.LinkedAccountException;
import com.meuquarto.media.domain.LinkedAccountException.Problem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Base dos provedores de atividade por RSS (Letterboxd, Goodreads): fetchActivity e checkAccountExists são o template method
 * e cada folha preenche os passos abstratos. O feed vem de um estranho: host fixo, sem redirects, limites, XML sem DOCTYPE (XXE).
 */
public abstract class RssActivityProvider implements ActivityProvider {

    public static final int MAX_BODY_BYTES = 2 * 1024 * 1024;
    public static final int MAX_ITEMS = 200;
    public static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

    private static final Logger log = LoggerFactory.getLogger(RssActivityProvider.class);

    private final HttpClient client;
    private final Duration requestTimeout;

    protected RssActivityProvider(HttpClient client) {
        this(client, REQUEST_TIMEOUT);
    }

    protected RssActivityProvider(HttpClient client, Duration requestTimeout) {
        this.client = client;
        this.requestTimeout = requestTimeout;
    }

    @Override
    public final AccountCheck checkAccountExists(String username) {
        try {
            Download download = download(feedUri(username, feedQueries().getFirst()));
            if (download.status() == 404 || download.status() == 410) {
                return AccountCheck.NOT_FOUND;
            }
            if (download.status() != 200) {
                return unavailable("HTTP " + download.status());
            }
            parse(download.body());
            return AccountCheck.EXISTS;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return unavailable("interrupted");
        } catch (IOException | SAXException | ParserConfigurationException | RuntimeException e) {
            return unavailable(e.getClass().getSimpleName());
        }
    }

    @Override
    public final ActivitySnapshot fetchActivity(String username) {
        try {
            List<ActivityEntry> entries = new ArrayList<>();
            for (String query : feedQueries()) {
                Download download = download(feedUri(username, query));
                if (download.status() != 200) {
                    throw failed("HTTP " + download.status());
                }
                Element root = parse(download.body()).getDocumentElement();
                entries.addAll(mapItems(root.getElementsByTagName("item"), query));
            }
            return new ActivitySnapshot(entries);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failed("interrupted");
        } catch (IOException | SAXException | ParserConfigurationException e) {
            throw failed(e.getClass().getSimpleName());
        } catch (LinkedAccountException e) {
            throw e;
        } catch (RuntimeException e) {
            throw failed(e.getClass().getSimpleName());
        }
    }

    private List<ActivityEntry> mapItems(NodeList items, String feedQuery) {
        List<ActivityEntry> entries = new ArrayList<>();
        int count = Math.min(items.getLength(), MAX_ITEMS);
        for (int i = 0; i < count; i++) {
            try {
                toEntry((Element) items.item(i), feedQuery).ifPresent(entries::add);
            } catch (RuntimeException brokenItem) {
                // um item malformado não esconde os outros
                log.warn("Activity {} skipped an unreadable item ({})", id(), brokenItem.getClass().getSimpleName());
            }
        }
        return entries;
    }

    /** URL do feed: base fixa da folha mais o caminho; o usuário é recusado se as regras não o aceitam, é codificado, e o resultado mantém esquema, host e porta da base. */
    private URI feedUri(String username, String query) {
        if (username == null || validateUsernameFormat(username).isPresent()) {
            throw new IllegalArgumentException("invalid username");
        }
        URI base = baseUri();
        String encoded = URLEncoder.encode(username, StandardCharsets.UTF_8);
        URI uri = URI.create(base.getScheme() + "://" + base.getRawAuthority() + feedPath(encoded));
        boolean sameOrigin = base.getScheme().equals(uri.getScheme())
                && base.getHost().equalsIgnoreCase(uri.getHost()) && base.getPort() == uri.getPort()
                && uri.getRawUserInfo() == null && uri.getRawQuery() == null && uri.getRawFragment() == null;
        if (!sameOrigin) {
            throw new IllegalStateException("feed URL left the allowed host");
        }
        return query.isEmpty() ? uri : URI.create(uri + "?" + query);
    }

    private record Download(int status, byte[] body) {}

    private Download download(URI uri) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .GET()
                .timeout(requestTimeout)
                .header("Accept", "application/rss+xml, application/xml;q=0.9, text/xml;q=0.8")
                .header("User-Agent", "meuquarto/1.0")
                .build();
        HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = response.body()) {
            if (response.statusCode() != 200) {
                return new Download(response.statusCode(), new byte[0]);
            }
            byte[] bytes = in.readNBytes(MAX_BODY_BYTES + 1);
            if (bytes.length > MAX_BODY_BYTES) {
                throw new IOException("response too large");
            }
            return new Download(200, bytes);
        }
    }

    /** XML sem confiança: DOCTYPE é recusado, o que fecha XXE e expansão de entidades. */
    static Document parse(byte[] xml) throws ParserConfigurationException, SAXException, IOException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setNamespaceAware(true);
        try (InputStream in = new ByteArrayInputStream(xml)) {
            return factory.newDocumentBuilder().parse(in);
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

    protected abstract URI baseUri();

    protected abstract String feedPath(String encodedUsername);

    /** Query strings fixas dos feeds a ler, uma requisição cada; são constantes da folha, nunca montadas da entrada do usuário. */
    protected List<String> feedQueries() {
        return List.of("");
    }

    /** Transforma um item do feed em entrada, ou vazio para pular. O texto do feed não é confiável: pega só o necessário e limita. */
    protected abstract Optional<ActivityEntry> toEntry(Element item, String feedQuery);
}
