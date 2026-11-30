package com.meuquarto.media.application;

import com.meuquarto.media.domain.AccountCheck;
import com.meuquarto.media.domain.ActivityProvider;
import com.meuquarto.media.domain.ActivityRegistry;
import com.meuquarto.media.domain.LinkedAccount;
import com.meuquarto.media.domain.LinkedAccountException;
import com.meuquarto.media.domain.LinkedAccountException.Problem;
import com.meuquarto.media.domain.ProfileUrls;
import com.meuquarto.media.domain.ProviderId;
import com.meuquarto.shared.domain.ValidationRule;
import com.meuquarto.media.infra.LinkedAccountRepository;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Vincular, listar e desvincular contas; o dono vem sempre da sessão e conta de outro se comporta como inexistente. */
@Service
public class LinkedAccounts {

    private static final Logger log = LoggerFactory.getLogger(LinkedAccounts.class);

    private final LinkedAccountRepository accounts;
    private final ActivityRegistry registry;
    private final AccountOwners owners;
    private final SyncService sync;
    private final Clock clock = Clock.systemUTC();

    public LinkedAccounts(LinkedAccountRepository accounts, ActivityRegistry registry, AccountOwners owners,
            SyncService sync) {
        this.accounts = accounts;
        this.registry = registry;
        this.owners = owners;
        this.sync = sync;
    }

    /**
     * Ordem por segurança: regras de formato antes de qualquer rede, e a chamada de rede fora da transação.
     * Plataforma só de link (ADR 0023) tem só o formato checado e não sincroniza.
     * Depois de vincular, roda o primeiro sync na hora; falha dele não desfaz o vínculo.
     */
    public LinkedAccount link(long userId, ProviderId providerId, String rawUsername) {
        long profileId = profileIdOf(userId);
        String username = providerId.linkOnly()
                ? linkOnlyUsername(providerId, rawUsername, profileId)
                : checkedUsername(providerId, rawUsername, profileId);
        LinkedAccount linked;
        try {
            linked = accounts.saveAndFlush(LinkedAccount.link(profileId, providerId, username, clock.instant()));
        } catch (DataIntegrityViolationException race) {
            // duas requisições juntas: a constraint única (profile, provider) decide quem ganha
            if (accounts.existsByProfileIdAndProvider(profileId, providerId)) {
                throw new LinkedAccountException(Problem.ALREADY_LINKED);
            }
            throw race;
        }
        return providerId.linkOnly() ? linked : firstSync(userId, linked);
    }

    /** O sync registra a própria falha; um erro inesperado aqui também não pode derrubar o vínculo. */
    private LinkedAccount firstSync(long userId, LinkedAccount linked) {
        try {
            sync.syncNow(userId, linked.id());
        } catch (RuntimeException e) {
            log.warn("first sync after linking {} aborted: {}", linked.provider(), e.getClass().getSimpleName());
        }
        return accounts.findById(linked.id()).orElse(linked);
    }

    private String linkOnlyUsername(ProviderId providerId, String rawUsername, long profileId) {
        String username = rawUsername == null ? "" : rawUsername.strip();
        if (ValidationRule.firstProblem(ProfileUrls.linkOnlyUsernameRules(), username).isPresent()) {
            throw new LinkedAccountException(Problem.INVALID_USERNAME);
        }
        if (accounts.existsByProfileIdAndProvider(profileId, providerId)) {
            throw new LinkedAccountException(Problem.ALREADY_LINKED);
        }
        return username;
    }

    private String checkedUsername(ProviderId providerId, String rawUsername, long profileId) {
        ActivityProvider provider = registry.find(providerId)
                .orElseThrow(() -> new LinkedAccountException(Problem.PROVIDER_UNAVAILABLE));
        String username = provider.normalizeUsername(rawUsername);
        if (provider.validateUsernameFormat(username).isPresent()) {
            throw new LinkedAccountException(Problem.INVALID_USERNAME);
        }
        if (accounts.existsByProfileIdAndProvider(profileId, providerId)) {
            throw new LinkedAccountException(Problem.ALREADY_LINKED);
        }
        AccountCheck check = provider.checkAccountExists(username);
        switch (check) {
            case NOT_FOUND -> throw new LinkedAccountException(Problem.ACCOUNT_NOT_FOUND_ON_PROVIDER);
            case UNAVAILABLE -> throw new LinkedAccountException(Problem.PROVIDER_UNAVAILABLE);
            case EXISTS -> { }
        }
        return username;
    }

    public record ProviderAvailability(ProviderId provider, boolean available) {}

    /** Sem rede: só pergunta a cada provedor sobre a própria configuração. */
    public List<ProviderAvailability> availability() {
        return Arrays.stream(ProviderId.values())
                .flatMap(id -> registry.find(id).stream()
                        .map(provider -> new ProviderAvailability(id, provider.isAvailable())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LinkedAccount> list(long userId) {
        return accounts.findByProfileIdOrderByCreatedAtAscIdAsc(profileIdOf(userId));
    }

    /** FR-16: libera a coleção e depois apaga a conta, na mesma transação. */
    @Transactional
    public void unlink(long userId, long accountId) {
        long profileId = profileIdOf(userId);
        LinkedAccount account = accounts.findByIdAndProfileId(accountId, profileId)
                .orElseThrow(() -> new LinkedAccountException(Problem.LINKED_ACCOUNT_NOT_FOUND));
        owners.releaseCollectionItems(profileId, account.id());
        accounts.delete(account);
        accounts.flush();
    }

    private long profileIdOf(long userId) {
        return owners.profileIdOf(userId)
                .orElseThrow(() -> new LinkedAccountException(Problem.LINKED_ACCOUNT_NOT_FOUND));
    }
}
