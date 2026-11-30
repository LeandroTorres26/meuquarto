package com.meuquarto.media.domain;

import java.util.List;

public record ActivitySnapshot(List<ActivityEntry> entries) {

    public ActivitySnapshot {
        entries = List.copyOf(entries);
    }
}
