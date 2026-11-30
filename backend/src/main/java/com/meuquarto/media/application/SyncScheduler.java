package com.meuquarto.media.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Timer do sync (ADR 0007): a cada 15 min pede ao SyncService um lote de contas; as regras ficam no serviço e no domínio.
 * Só uma instância: com duas, ambas rodariam; o claim atômico evita sincronizar a mesma conta duas vezes.
 */
@Component
public class SyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(SyncScheduler.class);

    private final SyncService sync;
    private final int batchSize;

    public SyncScheduler(SyncService sync, @Value("${meuquarto.sync.batch-size:20}") int batchSize) {
        this.sync = sync;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${meuquarto.sync.scheduler.interval:PT15M}",
            initialDelayString = "${meuquarto.sync.scheduler.initial-delay:PT1M}")
    public void runBatch() {
        try {
            int synced = sync.syncDueAccounts(batchSize);
            if (synced > 0) {
                log.info("scheduled sync: {} account(s) synced", synced);
            }
        } catch (RuntimeException e) {
            log.warn("scheduled sync batch failed: {}", e.getClass().getSimpleName());
        }
    }
}
