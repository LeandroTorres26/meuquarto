package com.meuquarto.media.infra;

import com.meuquarto.media.domain.LinkedAccount;
import com.meuquarto.media.domain.ProviderId;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface LinkedAccountRepository extends JpaRepository<LinkedAccount, Long> {

    List<LinkedAccount> findByProfileIdOrderByCreatedAtAscIdAsc(long profileId);

    /** Filtrar pelo perfil aqui faz a conta de outro parecer inexistente. */
    Optional<LinkedAccount> findByIdAndProfileId(long id, long profileId);

    boolean existsByProfileIdAndProvider(long profileId, ProviderId provider);

    /** BR-03: um update atômico, para clique manual e agendador (ou dois cliques) não ganharem juntos. Devolve 1 se este chamador é o dono da execução. */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update LinkedAccount a set a.lastSyncStartedAt = :now
            where a.id = :id and (a.lastSyncStartedAt is null or a.lastSyncStartedAt <= :cooldownLimit)
            """)
    int claimSync(@Param("id") long id, @Param("now") Instant now, @Param("cooldownLimit") Instant cooldownLimit);

    /** O que o agendador pega (BR-03): nunca sincronizadas ou vencidas, sem backoff nem cooldown manual, fora das plataformas só de link. */
    @Query("""
            select a from LinkedAccount a
            where (a.lastSyncedAt is null or a.lastSyncedAt <= :staleBefore)
              and (a.nextAttemptAt is null or a.nextAttemptAt <= :now)
              and (a.lastSyncStartedAt is null or a.lastSyncStartedAt <= :cooldownLimit)
              and a.provider not in :linkOnly
            order by a.lastSyncedAt asc nulls first, a.id asc
            """)
    List<LinkedAccount> findDue(@Param("staleBefore") Instant staleBefore, @Param("now") Instant now,
            @Param("cooldownLimit") Instant cooldownLimit, @Param("linkOnly") Collection<ProviderId> linkOnly,
            Pageable page);
}
