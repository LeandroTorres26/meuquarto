package com.meuquarto.media.infra;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Liga o AniList ao Spring, fora da hierarquia. É um só bean, visto por duas interfaces: CatalogProvider e ActivityProvider. */
@Configuration
class AniListConfig {

    @Bean
    AniListProvider aniListProvider() {
        return new AniListProvider(Clock.systemUTC());
    }
}
