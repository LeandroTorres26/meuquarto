package com.meuquarto.media.application;

import com.meuquarto.shared.domain.MediaCategory;
import java.time.Instant;
import java.util.Optional;

/** Porta que o módulo media usa para falar com o perfil; o profile implementa, então a dependência vai só num sentido (ADR 0020). */
public interface AccountOwners {

    Optional<Long> profileIdOf(long userId);

    /** FR-16: roda na transação do desvincular; itens só dessa conta saem da coleção, menos os com destaque ou nota, que viram manuais. */
    void releaseCollectionItems(long profileId, long linkedAccountId);

    /** BR-10: cada atividade (inProgress: a plataforma diz que a obra está em andamento, BR-06) entra na coleção visível; item oculto continua oculto (FR-09). Idempotente. */
    void recordSyncedItem(long profileId, long linkedAccountId, String provider, MediaCategory category,
            long mediaItemId, Instant occurredAt, boolean inProgress);
}
