package com.meuquarto.profile.infra;

import com.meuquarto.shared.domain.MediaCategory;

public record VisibleRef(long itemId, long mediaItemId, MediaCategory category) {}
