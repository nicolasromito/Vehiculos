package com.proyecto.vehiculos.storage;

import com.proyecto.vehiculos.database.SpringPostgresTestSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifica contra la base real la tabla storage_cleanup (V2): valores por defecto,
 * restricciones de seguridad y permisos del usuario de la aplicación.
 * Cada test corre en una transacción que se revierte: no deja datos.
 */
@SpringBootTest
@Transactional
class StorageCleanupSchemaTest extends SpringPostgresTestSupport {

    @Autowired
    private JdbcTemplate jdbc;

    private int insert(String kind, String target) {
        return jdbc.update("INSERT INTO storage_cleanup (kind, target) VALUES (?, ?)", kind, target);
    }

    @Test
    void insertaConValoresPorDefecto() {
        assertThat(insert("PREFIX", "vehicles/12/abc-123/")).isEqualTo(1);

        Integer attempts = jdbc.queryForObject(
                "SELECT attempts FROM storage_cleanup WHERE target = ?", Integer.class, "vehicles/12/abc-123/");
        Boolean hasNextAttempt = jdbc.queryForObject(
                "SELECT next_attempt_at IS NOT NULL FROM storage_cleanup WHERE target = ?",
                Boolean.class, "vehicles/12/abc-123/");

        assertThat(attempts).isZero();
        assertThat(hasNextAttempt).isTrue();
    }

    @Test
    void aceptaUnArchivoYUnaCarpeta() {
        assertThat(insert("KEY", "vehicles/12/abc-123/large.webp")).isEqualTo(1);
        assertThat(insert("PREFIX", "vehicles/12/")).isEqualTo(1);
    }

    @Test
    void rechazaUnTipoInvalido() {
        assertThatThrownBy(() -> insert("TODO", "vehicles/12/"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rechazaUnPrefijoSinBarraFinal() {
        assertThatThrownBy(() -> insert("PREFIX", "vehicles/12"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rechazaUnArchivoConBarraFinal() {
        assertThatThrownBy(() -> insert("KEY", "vehicles/12/abc/"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rechazaObjetivosFueraDeVehicles() {
        assertThatThrownBy(() -> insert("PREFIX", "/"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rechazaRecorridoDeDirectoriosYBarrasDobles() {
        assertThatThrownBy(() -> insert("PREFIX", "vehicles/../otro/"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rechazaBarrasDobles() {
        assertThatThrownBy(() -> insert("PREFIX", "vehicles//12/"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rechazaCaracteresRaros() {
        assertThatThrownBy(() -> insert("KEY", "bad path.webp"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rechazaTareasDuplicadas() {
        insert("PREFIX", "vehicles/12/");

        assertThatThrownBy(() -> insert("PREFIX", "vehicles/12/"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rechazaIntentosNegativos() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO storage_cleanup (kind, target, attempts) VALUES (?, ?, ?)",
                "PREFIX", "vehicles/12/", -1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void laAppPuedeActualizarYBorrarSusTareas() {
        insert("PREFIX", "vehicles/12/");

        int actualizadas = jdbc.update(
                "UPDATE storage_cleanup SET attempts = attempts + 1, last_error = ? WHERE target = ?",
                "StorageException", "vehicles/12/");
        int borradas = jdbc.update("DELETE FROM storage_cleanup WHERE target = ?", "vehicles/12/");

        assertThat(actualizadas).isEqualTo(1);
        assertThat(borradas).isEqualTo(1);
    }
}