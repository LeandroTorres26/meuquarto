package com.meuquarto.media.infra;

import com.meuquarto.media.domain.CatalogProvider;
import com.meuquarto.media.domain.CatalogRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Liga os catálogos ao Spring, fora da hierarquia; as credenciais vêm só do ambiente. */
@Configuration
class CatalogConfig {

    @Bean
    CatalogProvider tmdbCatalog(
            @Value("${meuquarto.catalog.tmdb.token:}") String token,
            @Value("${meuquarto.catalog.tmdb.base-url:https://api.themoviedb.org/3}") String baseUrl) {
        return new TmdbCatalog(HttpCatalogProvider.newClient(), Clock.systemUTC(), Duration.ofMinutes(10), baseUrl, token);
    }

    /** IGDB: id e secret da Twitch só do ambiente; sem eles o catálogo fica indisponível. */
    @Bean
    CatalogProvider igdbCatalog(
            @Value("${meuquarto.catalog.igdb.client-id:}") String clientId,
            @Value("${meuquarto.catalog.igdb.client-secret:}") String clientSecret) {
        return new IgdbCatalog(Clock.systemUTC(), clientId, clientSecret);
    }

    @Bean
    CatalogProvider openLibraryCatalog() {
        return new OpenLibraryCatalog(Clock.systemUTC());
    }

    @Bean
    CatalogProvider deezerCatalog() {
        return new DeezerCatalog(Clock.systemUTC());
    }

    @Bean
    CatalogRegistry catalogRegistry(List<CatalogProvider> providers) {
        return new CatalogRegistry(providers);
    }
}
