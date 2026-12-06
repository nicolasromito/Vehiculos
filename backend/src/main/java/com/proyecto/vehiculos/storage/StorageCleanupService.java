package com.proyecto.vehiculos.storage;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registra archivos que hay que borrar del almacenamiento.
 *
 * Exige una transacción abierta (MANDATORY): la tarea se confirma o se deshace junto con
 * la operación que la origina (por ejemplo, borrar un vehículo). Si la transacción confirma,
 * el borrado queda garantizado aunque el servidor se caiga: un job lo cumple después.
 */
@Service
public class StorageCleanupService {

    private static final String ROOT = "vehicles/";
    private static final int MAX_LENGTH = 255;

    private final StorageCleanupRepository repository;

    public StorageCleanupService(StorageCleanupRepository repository) {
        this.repository = repository;
    }

    /** Programa el borrado de un archivo, por ejemplo "vehicles/12/abc/large.webp". */
    @Transactional(propagation = Propagation.MANDATORY)
    public void scheduleKeyDeletion(String key) {
        requireValid(key);
        if (key.endsWith("/")) {
            throw new IllegalArgumentException("La clave de un archivo no puede terminar en '/'");
        }
        repository.enqueue(CleanupKind.KEY.name(), key);
    }

    /** Programa el borrado de todo lo que cuelga de una carpeta, por ejemplo "vehicles/12/". */
    @Transactional(propagation = Propagation.MANDATORY)
    public void schedulePrefixDeletion(String prefix) {
        requireValid(prefix);
        if (!prefix.endsWith("/")) {
            throw new IllegalArgumentException("El prefijo debe terminar en '/'");
        }
        repository.enqueue(CleanupKind.PREFIX.name(), prefix);
    }

    /** Misma regla que la restricción de la base: nunca apuntar fuera de vehicles/. */
    private static void requireValid(String target) {
        if (target == null
                || target.isBlank()
                || target.length() > MAX_LENGTH
                || !target.startsWith(ROOT)
                || target.contains("..")
                || target.contains("//")) {
            throw new IllegalArgumentException("Destino de limpieza inválido");
        }
    }
}