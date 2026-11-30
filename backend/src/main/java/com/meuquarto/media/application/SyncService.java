package com.meuquarto.media.application;

import com.meuquarto.media.domain.ActivityEntry;
import com.meuquarto.media.domain.ActivityType;
import com.meuquarto.media.domain.ActivityProvider;
import com.meuquarto.media.domain.ActivityRegistry;
import com.meuquarto.media.domain.ActivitySnapshot;
import com.meuquarto.media.domain.CatalogEntry;
import com.meuquarto.media.domain.LinkedAccount;
import com.meuquarto.media.domain.LinkedAccountException;
import com.meuquarto.media.domain.LinkedAccountException.Problem;
import com.meuquarto.media.domain.MetadataSource;
import com.meuquarto.media.domain.ProviderId;
import com.meuquarto.media.domain.SyncCooldownException;
import com.meuquarto.media.domain.SyncOutcome;
import com.meuquarto.media.domain.SyncPolicy;
import com.meuquarto.media.domain.SyncRun;
import com.meuquarto.media.infra.LinkedAccountRepository;
import com.meuquarto.media.infra.SyncRunRepository;
import com.meuquarto.media.infra.SyncedEntryRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Motor do sync: usa o polimorfismo de ActivityProvider (como o PetShop chamando gritaria() em cada animal).
 * Não sabe qual plataforma é, então adicionar uma não muda esta classe.
 */
@Service
public class SyncService {

    static final int MAX_ENTRIES_PER_RUN = 1000;

    private static final String FAILURE_CODE = "SYNC_FAILED";
    private static final String NO_PROVIDER_CODE = Problem.PROVIDER_UNAVAILABLE.name();

    private static final Logger log = LoggerFactory.getLogger(SyncService.class);

    private final LinkedAccountRepository accounts;
    private final SyncRunRepository runs;
    private final SyncedEntryRepository entries;
    private final ActivityRegistry registry;
    private final MediaSnapshots snapshots;
    private final AccountOwners owners;
    private final TransactionTemplate transaction;
    private final Clock clock = Clock.systemUTC();

    public SyncService(LinkedAccountRepository accounts, SyncRunRepository runs, SyncedEntryRepository entries,
            ActivityRegistry registry, MediaSnapshots snapshots, AccountOwners owners,
            PlatformTransactionManager transactionManager) {
        this.accounts = accounts;
        this.runs = runs;
        this.entries = entries;
        this.registry = registry;
        this.snapshots = snapshots;
        this.owners = owners;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /** "Sincronizar agora" (BR-03): a conta tem de ser do usuário logado; falha do provedor é resultado (FAILED), não erro. */
    public SyncOutcome syncNow(long userId, long accountId) {
        long profileId = owners.profileIdOf(userId)
                .orElseThrow(() -> new LinkedAccountException(Problem.LINKED_ACCOUNT_NOT_FOUND));
        LinkedAccount account = accounts.findByIdAndProfileId(accountId, profileId)
                .orElseThrow(() -> new LinkedAccountException(Problem.LINKED_ACCOUNT_NOT_FOUND));
        if (account.provider().linkOnly()) {
            throw new LinkedAccountException(Problem.SYNC_NOT_SUPPORTED); // plataforma só de link nunca é lida
        }
        Instant now = clock.instant();
        Optional<Duration> wait = SyncPolicy.cooldownRemaining(account.lastSyncStartedAt(), now);
        if (wait.isPresent()) {
            throw new SyncCooldownException(wait.get());
        }
        if (!claim(account.id(), now)) {
            // outra execução (clique ou agendador) começou entre a checagem e o claim
            Duration remaining = accounts.findById(account.id())
                    .flatMap(fresh -> SyncPolicy.cooldownRemaining(fresh.lastSyncStartedAt(), clock.instant()))
                    .orElse(SyncPolicy.MANUAL_COOLDOWN);
            throw new SyncCooldownException(remaining);
        }
        return run(account.id(), now);
    }

    /** Chamado pelo agendador: sincroniza até batchSize contas vencidas, as mais antigas primeiro. */
    public int syncDueAccounts(int batchSize) {
        Instant now = clock.instant();
        List<LinkedAccount> due = accounts.findDue(now.minus(SyncPolicy.STALE_AFTER), now,
                now.minus(SyncPolicy.MANUAL_COOLDOWN), ProviderId.linkOnlyPlatforms(), PageRequest.of(0, batchSize));
        int synced = 0;
        for (LinkedAccount account : due) {
            try {
                Instant startedAt = clock.instant();
                if (claim(account.id(), startedAt)) {
                    run(account.id(), startedAt);
                    synced++;
                }
            } catch (RuntimeException e) {
                // defensivo: uma conta não pode encerrar o lote
                log.warn("scheduled sync of one account aborted: {}", e.getClass().getSimpleName());
            }
        }
        return synced;
    }

    private boolean claim(long accountId, Instant now) {
        return accounts.claimSync(accountId, now, now.minus(SyncPolicy.MANUAL_COOLDOWN)) == 1;
    }

    /** Uma execução: busca (sem transação), aplica (uma transação) e registra. Falha do provedor não lança. */
    private SyncOutcome run(long accountId, Instant startedAt) {
        Optional<LinkedAccount> found = accounts.findById(accountId);
        if (found.isEmpty()) {
            return SyncOutcome.skipped(Problem.LINKED_ACCOUNT_NOT_FOUND.name()); // desvinculada no meio
        }
        LinkedAccount account = found.get();
        Optional<ActivityProvider> provider = registry.find(account.provider());
        SyncOutcome outcome;
        if (provider.isEmpty()) {
            outcome = SyncOutcome.skipped(NO_PROVIDER_CODE);
        } else {
            outcome = fetchAndApply(account, provider.get());
        }
        finish(accountId, startedAt, outcome);
        return outcome;
    }

    private SyncOutcome fetchAndApply(LinkedAccount account, ActivityProvider provider) {
        ActivitySnapshot activity;
        try {
            activity = provider.fetchActivity(account.username()); // rede: sem transação aberta
        } catch (LinkedAccountException e) {
            return SyncOutcome.failed(e.code());
        } catch (RuntimeException e) {
            log.warn("sync fetch failed for {}: {}", account.provider(), e.getClass().getSimpleName());
            return SyncOutcome.failed(FAILURE_CODE);
        }
        try {
            return transaction.execute(status -> apply(account, provider, activity));
        } catch (RuntimeException e) {
            log.warn("sync apply failed for {}: {}", account.provider(), e.getClass().getSimpleName());
            return SyncOutcome.failed(FAILURE_CODE);
        }
    }

    /** BR-10 e BR-08, igual para toda plataforma; o que conta como atividade é regra do provedor. */
    private SyncOutcome apply(LinkedAccount account, ActivityProvider provider, ActivitySnapshot activity) {
        int applied = 0;
        for (ActivityEntry entry : activity.entries().stream().limit(MAX_ENTRIES_PER_RUN).toList()) {
            CatalogEntry work = entry.work();
            if (work.adult() || !provider.categories().contains(work.category())) {
                continue; // BR-08: obra adulta nunca entra; categoria que a plataforma não alimenta não é confiável
            }
            MediaSnapshots.Snapshot media = snapshots.snapshot(work, MetadataSource.activity(account.provider()));
            int inserted = entries.insertIfNew(account.id(), media.id(), entry.type().name(), entry.occurredAt());
            if (inserted == 1) {
                owners.recordSyncedItem(account.profileId(), account.id(), account.provider().name(),
                        work.category(), media.id(), entry.occurredAt(), entry.type() == ActivityType.IN_PROGRESS);
            }
            applied++;
        }
        return SyncOutcome.success(applied);
    }

    /** Grava a execução e atualiza a saúde da conta (se foi desvinculada, não há o que atualizar). */
    private void finish(long accountId, Instant startedAt, SyncOutcome outcome) {
        try {
            transaction.executeWithoutResult(status -> accounts.findById(accountId).ifPresent(account -> {
                Instant now = clock.instant();
                switch (outcome.status()) {
                    case SUCCESS -> account.syncSucceeded(now);
                    case FAILED -> account.syncFailed(outcome.error(), now);
                    case SKIPPED -> account.syncSkipped(now);
                }
                accounts.save(account);
                runs.save(new SyncRun(accountId, startedAt, now, outcome));
            }));
        } catch (RuntimeException e) {
            log.warn("could not record a sync run: {}", e.getClass().getSimpleName());
        }
    }
}
