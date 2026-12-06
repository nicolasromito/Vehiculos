package com.proyecto.vehiculos.storage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
public interface StorageCleanupRepository extends JpaRepository<StorageCleanup, Long> {

    /**
     * Agrega una tarea. Si ya había una igual pendiente, no hace nada (ni falla):
     * un error de duplicado abortaría la transacción de quien la llama.
     *
     * @return 1 si se agregó, 0 si ya existía
     */
    @Modifying
    @Query(value = "INSERT INTO storage_cleanup (kind, target) VALUES (:kind, :target) "
            + "ON CONFLICT (kind, target) DO NOTHING", nativeQuery = true)
    int enqueue(@Param("kind") String kind, @Param("target") String target);
        /**
     * Toma la tarea más antigua que ya toca ejecutar y la bloquea. Las tareas que otra
     * instancia está procesando se saltean (SKIP LOCKED). Debe llamarse dentro de una transacción.
     */
    @Query(value = "SELECT * FROM storage_cleanup WHERE next_attempt_at <= now() "
            + "ORDER BY next_attempt_at, id LIMIT 1 FOR UPDATE SKIP LOCKED", nativeQuery = true)
    Optional<StorageCleanup> claimNextDue();
}