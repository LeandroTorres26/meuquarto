package com.meuquarto.media.infra;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Liga o @Scheduled (ADR 0007); os testes desligam com meuquarto.sync.scheduler.enabled=false. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "meuquarto.sync.scheduler.enabled", havingValue = "true", matchIfMissing = true)
class SyncSchedulingConfig {
}
