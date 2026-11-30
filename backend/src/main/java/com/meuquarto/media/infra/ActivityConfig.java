package com.meuquarto.media.infra;

import com.meuquarto.media.domain.ActivityProvider;
import com.meuquarto.media.domain.ActivityRegistry;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Liga os provedores de atividade ao Spring, fora da hierarquia: as classes dela não conhecem o Spring. Plataforma nova é só um bean novo. */
@Configuration
class ActivityConfig {

    @Bean
    ActivityProvider letterboxdProvider() {
        return new LetterboxdProvider();
    }

    @Bean
    ActivityProvider goodreadsProvider() {
        return new GoodreadsProvider();
    }

    /** Last.fm: a chave vem só do ambiente (LASTFM_API_KEY); sem ela o provedor se declara indisponível e nada é enviado. */
    @Bean
    ActivityProvider lastFmProvider(@Value("${meuquarto.activity.lastfm.api-key:}") String apiKey) {
        return new LastFmProvider(apiKey, Clock.systemUTC());
    }

    /** MyAnimeList: o client id vem só do ambiente (MAL_CLIENT_ID); usa o primeiro bean do AniList, para um teste poder pôr o seu antes. */
    @Bean
    ActivityProvider myAnimeListProvider(@Value("${meuquarto.activity.myanimelist.client-id:}") String clientId,
            ObjectProvider<AniListProvider> anilist) {
        return new MyAnimeListProvider(clientId, anilist.orderedStream().findFirst().orElseThrow());
    }

    @Bean
    ActivityRegistry activityRegistry(ObjectProvider<ActivityProvider> providers) {
        return new ActivityRegistry(providers.orderedStream().toList());
    }
}
