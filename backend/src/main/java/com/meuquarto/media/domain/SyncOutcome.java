package com.meuquarto.media.domain;

public record SyncOutcome(SyncStatus status, int itemsCount, String error) {

    public static SyncOutcome success(int itemsCount) {
        return new SyncOutcome(SyncStatus.SUCCESS, itemsCount, null);
    }

    public static SyncOutcome failed(String errorCode) {
        return new SyncOutcome(SyncStatus.FAILED, 0, errorCode);
    }

    public static SyncOutcome skipped(String reasonCode) {
        return new SyncOutcome(SyncStatus.SKIPPED, 0, reasonCode);
    }
}
