package com.proyecto.vehiculos.storage;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Procesa UNA tarea de limpieza por transacción. La fila queda bloqueada mientras se
 * borra en el almacenamiento, de modo que dos instancias de la app nunca procesan la misma.
 * Si el proceso se cae a mitad, la transacción se deshace y la tarea se reintenta.
 */
@Service
public class StorageCleanupWorker {

    private static final Logger log = LoggerFactory.getLogger(StorageCleanupWorker.class);

    private static final Duration BASE_DELAY = Duration.ofMinutes(1);
    private static final Duration MAX_DELAY = Duration.ofHours(6);

    private final StorageCleanupRepository repository;
    private final StorageService storage;

    public StorageCleanupWorker(StorageCleanupRepository repository, StorageService storage) {
        this.repository = repository;
        this.storage = storage;
    }

    /**
     * Toma y ejecuta la tarea más antigua que ya toca.
     *
     * @return true si había una tarea (haya salido bien o mal), false si no había ninguna
     */
    @Transactional
    public boolean processNext() {
        Optional<StorageCleanup> next = repository.claimNextDue();
        if (next.isEmpty()) {
            return false;
        }
        StorageCleanup task = next.get();
        try {
            execute(task);
            repository.delete(task);
            log.info("Limpieza de almacenamiento cumplida: {} {}", task.getKind(), task.getTarget());
        } catch (RuntimeException e) {
            Instant next_ = Instant.now().plus(backoff(task.getAttempts() + 1));
            task.registerFailure(errorName(e), next_);
            log.warn("Limpieza de almacenamiento fallida (intento {}): {} {}",
                    task.getAttempts(), task.getKind(), task.getTarget(), e);
        }
        // Se vuelca ya: así el siguiente claim no vuelve a ver una tarea ya resuelta
        repository.flush();
        return true;
    }

    private void execute(StorageCleanup task) {
        switch (task.getKind()) {
            case KEY -> storage.delete(task.getTarget());
            case PREFIX -> storage.deleteByPrefix(task.getTarget());
        }
    }

    /** Espera tras el n-ésimo fallo: 1, 2, 4, 8... minutos, con tope de 6 horas. */
    static Duration backoff(int failedAttempts) {
        int shift = Math.min(Math.max(failedAttempts - 1, 0), 20);
        Duration delay = BASE_DELAY.multipliedBy(1L << shift);
        return delay.compareTo(MAX_DELAY) > 0 ? MAX_DELAY : delay;
    }

    /** Solo el tipo de error: el mensaje del proveedor podría revelar el endpoint. */
    private static String errorName(RuntimeException e) {
        Throwable root = e.getCause() != null ? e.getCause() : e;
        return root.getClass().getSimpleName();
    }
}