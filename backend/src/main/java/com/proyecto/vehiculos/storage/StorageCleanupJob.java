package com.proyecto.vehiculos.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Ejecuta periódicamente las tareas pendientes de storage_cleanup.
 * Se desactiva con app.storage.cleanup.enabled=false.
 */
@Component
@ConditionalOnProperty(prefix = "app.storage.cleanup", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StorageCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(StorageCleanupJob.class);

    /** Tope por ciclo, para que un ciclo nunca monopolice la conexión a la base. */
    static final int MAX_PER_RUN = 100;

    private final StorageCleanupWorker worker;

    public StorageCleanupJob(StorageCleanupWorker worker) {
        this.worker = worker;
    }

    @Scheduled(initialDelayString = "${app.storage.cleanup.initial-delay-ms:30000}",
            fixedDelayString = "${app.storage.cleanup.interval-ms:60000}")
    public void run() {
        runOnce();
    }

    /** @return cuántas tareas se procesaron en este ciclo (cumplidas o reprogramadas) */
    int runOnce() {
        int processed = 0;
        try {
            while (processed < MAX_PER_RUN && worker.processNext()) {
                processed++;
            }
        } catch (RuntimeException e) {
            // Por ejemplo, la base caída: se reintenta en el próximo ciclo
            log.error("La limpieza de almacenamiento falló", e);
        }
        return processed;
    }
}