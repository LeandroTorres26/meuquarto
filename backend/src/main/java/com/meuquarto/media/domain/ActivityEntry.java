package com.meuquarto.media.domain;

import java.time.Instant;

/** Uma atividade já normalizada: todo provedor responde com este tipo, então o sync não vê o formato da plataforma. */
public record ActivityEntry(CatalogEntry work, ActivityType type, Instant occurredAt) {

    public ActivityEntry {
        if (work == null || type == null || occurredAt == null) {
            throw new IllegalArgumentException("An activity entry needs a work, a type and a time");
        }
    }
}
