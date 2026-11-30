package com.meuquarto.media.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;

@Entity
@Table(name = "linked_accounts")
public class LinkedAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "profile_id", nullable = false, updatable = false)
    private long profileId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 16)
    private ProviderId provider;

    @Column(nullable = false, updatable = false, length = 64)
    private String username;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LinkStatus status;

    @Column(name = "last_synced_at")
    private Instant lastSyncedAt;

    @Column(name = "last_error", length = 200)
    private String lastError;

    @Column(name = "last_sync_started_at")
    private Instant lastSyncStartedAt;

    @Column(name = "consecutive_failures", nullable = false)
    private int consecutiveFailures;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LinkedAccount() {
        // exigido pelo JPA
    }

    private LinkedAccount(long profileId, ProviderId provider, String username, Instant now) {
        this.profileId = profileId;
        this.provider = provider;
        this.username = username;
        this.status = LinkStatus.ACTIVE;
        this.createdAt = now;
    }

    public static LinkedAccount link(long profileId, ProviderId provider, String username, Instant now) {
        if (provider == null || username == null || username.isBlank()) {
            throw new IllegalArgumentException("A linked account needs a provider and a username");
        }
        return new LinkedAccount(profileId, provider, username, now);
    }

    public Long id() {
        return id;
    }

    public long profileId() {
        return profileId;
    }

    public ProviderId provider() {
        return provider;
    }

    public String username() {
        return username;
    }

    /** Montado do modelo fixo da plataforma, nunca de texto do usuário. */
    public Optional<String> profileUrl() {
        return ProfileUrls.urlFor(provider, username);
    }

    public LinkStatus status() {
        return status;
    }

    public Instant lastSyncedAt() {
        return lastSyncedAt;
    }

    public String lastError() {
        return lastError;
    }

    public Instant lastSyncStartedAt() {
        return lastSyncStartedAt;
    }

    public int consecutiveFailures() {
        return consecutiveFailures;
    }

    public Instant nextAttemptAt() {
        return nextAttemptAt;
    }

    /** BR-03: quando o dono pode sincronizar à mão de novo. */
    public Instant nextManualSyncAt() {
        return SyncPolicy.nextManualSyncAt(lastSyncStartedAt);
    }

    public void syncSucceeded(Instant now) {
        lastSyncedAt = now;
        status = LinkStatus.ACTIVE;
        lastError = null;
        consecutiveFailures = 0;
        nextAttemptAt = null;
    }

    /** Guarda só nosso código de erro (nunca texto do provedor) e adia a próxima tentativa (backoff). */
    public void syncFailed(String errorCode, Instant now) {
        status = LinkStatus.ERROR;
        lastError = errorCode;
        consecutiveFailures++;
        nextAttemptAt = now.plus(SyncPolicy.backoff(consecutiveFailures));
    }

    public void syncSkipped(Instant now) {
        nextAttemptAt = now.plus(SyncPolicy.STALE_AFTER);
    }

    public Instant createdAt() {
        return createdAt;
    }
}
