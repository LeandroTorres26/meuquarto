package com.meuquarto.media.domain;

import com.meuquarto.shared.domain.MediaCategory;
import com.meuquarto.shared.domain.ValidationRule;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Interface das plataformas de atividade (Letterboxd, AniList...): o sync usa só este contrato, sem instanceof.
 * Usa default methods e generics (as regras de usuário são ValidationRule).
 */
public interface ActivityProvider {

    ProviderId id();

    /** Default: false quando a plataforma não funciona agora (ex.: chave não configurada). */
    default boolean isAvailable() {
        return true;
    }

    Set<MediaCategory> categories();

    List<ValidationRule<String, UsernameProblem>> usernameRules();

    /** Default: trim; quem não diferencia maiúsculas sobrescreve para minúsculas. */
    default String normalizeUsername(String raw) {
        return raw == null ? "" : raw.strip();
    }

    /** Default: aplica as regras num usuário já normalizado; nada vai à rede antes de passar. */
    default Optional<UsernameProblem> validateUsernameFormat(String normalizedUsername) {
        return ValidationRule.firstProblem(usernameRules(), normalizedUsername);
    }

    /** Falha do provedor vira UNAVAILABLE, nunca exceção. */
    AccountCheck checkAccountExists(String username);

    /** Falha do provedor lança PROVIDER_UNAVAILABLE, para o sync registrar só essa conta e seguir com as outras. */
    ActivitySnapshot fetchActivity(String username);
}
