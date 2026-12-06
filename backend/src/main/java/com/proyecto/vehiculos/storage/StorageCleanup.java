package com.proyecto.vehiculos.storage;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Tarea pendiente de borrado en el almacenamiento (tabla storage_cleanup).
 * Se crea junto con el borrado de las filas de la base y un job la cumple con reintentos.
 */
@Entity
@Table(name = "storage_cleanup")
public class StorageCleanup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 6, updatable = false)
    private CleanupKind kind;

    @Column(nullable = false, length = 255, updatable = false)
    private String target;

    @Column(nullable = false)
    private int attempts;

    /** Solo el tipo de error, nunca el mensaje del proveedor (podría revelar el endpoint). */
    @Column(name = "last_error", length = 200)
    private String lastError;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    protected StorageCleanup() {
        // requerido por JPA
    }

    public Long getId() { return id; }

    public CleanupKind getKind() { return kind; }

    public String getTarget() { return target; }

    public int getAttempts() { return attempts; }

    public String getLastError() { return lastError; }

    public Instant getNextAttemptAt() { return nextAttemptAt; }

    public Instant getCreatedAt() { return createdAt; }

        /** Registra un intento fallido y reprograma el siguiente. Guarda solo el tipo de error. */
    public void registerFailure(String error, Instant nextAttemptAt) {
        this.attempts++;
        this.lastError = (error != null && error.length() > 200) ? error.substring(0, 200) : error;
        this.nextAttemptAt = nextAttemptAt;
    }
}