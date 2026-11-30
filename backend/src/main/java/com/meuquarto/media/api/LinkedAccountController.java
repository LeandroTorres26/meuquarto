package com.meuquarto.media.api;

import com.meuquarto.media.application.LinkedAccounts;
import com.meuquarto.media.application.SyncService;
import com.meuquarto.media.domain.LinkStatus;
import com.meuquarto.media.domain.LinkedAccount;
import com.meuquarto.media.domain.ProviderId;
import com.meuquarto.media.domain.SyncOutcome;
import com.meuquarto.media.domain.SyncStatus;
import com.meuquarto.shared.security.CurrentUserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Contas vinculadas do dono logado; toda rota exige sessão e o dono vem dela. */
@RestController
@RequestMapping("/api/linked-accounts")
public class LinkedAccountController {

    /** Só limita o corpo antes das regras da plataforma. */
    private static final int MAX_USERNAME = 100;

    private final LinkedAccounts linkedAccounts;
    private final SyncService sync;

    public LinkedAccountController(LinkedAccounts linkedAccounts, SyncService sync) {
        this.linkedAccounts = linkedAccounts;
        this.sync = sync;
    }

    @GetMapping
    public List<AccountResponse> list(@CurrentUserId long userId) {
        return linkedAccounts.list(userId).stream().map(AccountResponse::of).toList();
    }

    @GetMapping("/providers")
    public List<ProviderResponse> providers() {
        return linkedAccounts.availability().stream()
                .map(item -> new ProviderResponse(item.provider(), item.available())).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse link(@CurrentUserId long userId, @Valid @RequestBody LinkRequest body) {
        return AccountResponse.of(linkedAccounts.link(userId, body.provider(), body.username()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(@CurrentUserId long userId, @PathVariable long id) {
        linkedAccounts.unlink(userId, id);
    }

    /** BR-03: síncrono. 429 SYNC_COOLDOWN com Retry-After; 404 se a conta não for do usuário; falha da plataforma é 200 com status FAILED. */
    @PostMapping("/{id}/sync")
    public SyncResponse syncNow(@CurrentUserId long userId, @PathVariable long id) {
        return SyncResponse.of(sync.syncNow(userId, id));
    }

    public record ProviderResponse(ProviderId provider, boolean available) {}

    public record LinkRequest(@NotNull ProviderId provider, @NotBlank @Size(max = MAX_USERNAME) String username) {}

    /** profileUrl é montado pelo servidor a partir do modelo fixo, nunca de entrada do usuário. */
    public record AccountResponse(long id, ProviderId provider, String username, String profileUrl, boolean syncs,
            LinkStatus status, Instant lastSyncedAt, String lastError, Instant nextManualSyncAt) {

        static AccountResponse of(LinkedAccount account) {
            return new AccountResponse(account.id(), account.provider(), account.username(),
                    account.profileUrl().orElse(null), !account.provider().linkOnly(), account.status(),
                    account.lastSyncedAt(), account.lastError(), account.nextManualSyncAt());
        }
    }

    public record SyncResponse(SyncStatus status, int itemsCount, String error) {

        static SyncResponse of(SyncOutcome outcome) {
            return new SyncResponse(outcome.status(), outcome.itemsCount(), outcome.error());
        }
    }
}
