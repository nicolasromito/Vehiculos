package com.proyecto.vehiculos.storage;

import com.proyecto.vehiculos.database.SpringPostgresTestSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class StorageCleanupWorkerTest extends SpringPostgresTestSupport {

    @Autowired
    private StorageCleanupWorker worker;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private StorageService storage;

    @BeforeEach
    void limpiarTabla() {
        jdbc.update("DELETE FROM storage_cleanup");
    }

    private static String uniquePrefix() {
        return "vehicles/selftest-" + UUID.randomUUID() + "/";
    }

    private void insertDue(String kind, String target, int minutesAgo) {
        jdbc.update("INSERT INTO storage_cleanup (kind, target, next_attempt_at) "
                + "VALUES (?, ?, now() - make_interval(mins => ?))", kind, target, minutesAgo);
    }

    private int count() {
        return jdbc.queryForObject("SELECT count(*) FROM storage_cleanup", Integer.class);
    }

    @Test
    void sinTareasDevuelveFalse() {
        assertThat(worker.processNext()).isFalse();
        verifyNoInteractions(storage);
    }

    @Test
    void cumpleUnaTareaDeCarpetaYLaBorra() {
        String prefix = uniquePrefix();
        insertDue("PREFIX", prefix, 1);

        assertThat(worker.processNext()).isTrue();

        verify(storage).deleteByPrefix(prefix);
        assertThat(count()).isZero();
    }

    @Test
    void cumpleUnaTareaDeArchivoYLaBorra() {
        String key = uniquePrefix() + "large.webp";
        insertDue("KEY", key, 1);

        assertThat(worker.processNext()).isTrue();

        verify(storage).delete(key);
        assertThat(count()).isZero();
    }

    @Test
    void unaTareaQueTodaviaNoTocaSeIgnora() {
        jdbc.update("INSERT INTO storage_cleanup (kind, target, next_attempt_at) "
                + "VALUES ('PREFIX', ?, now() + interval '1 hour')", uniquePrefix());

        assertThat(worker.processNext()).isFalse();

        verifyNoInteractions(storage);
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void procesaPrimeroLaTareaMasAntigua() {
        String vieja = uniquePrefix();
        String nueva = uniquePrefix();
        insertDue("PREFIX", nueva, 1);
        insertDue("PREFIX", vieja, 10);

        worker.processNext();

        verify(storage).deleteByPrefix(vieja);
        verify(storage, never()).deleteByPrefix(nueva);
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void siFallaConservaLaTareaYLaReprogramaSinGuardarElMensaje() {
        String prefix = uniquePrefix();
        insertDue("PREFIX", prefix, 1);
        doThrow(new StorageException("fallo", new IllegalStateException("endpoint-secreto")))
                .when(storage).deleteByPrefix(prefix);

        assertThat(worker.processNext()).isTrue();

        assertThat(count()).isEqualTo(1);
        Integer attempts = jdbc.queryForObject(
                "SELECT attempts FROM storage_cleanup WHERE target = ?", Integer.class, prefix);
        String lastError = jdbc.queryForObject(
                "SELECT last_error FROM storage_cleanup WHERE target = ?", String.class, prefix);
        Boolean reprogramada = jdbc.queryForObject(
                "SELECT next_attempt_at > now() + interval '30 seconds' FROM storage_cleanup WHERE target = ?",
                Boolean.class, prefix);

        assertThat(attempts).isEqualTo(1);
        assertThat(lastError).isEqualTo("IllegalStateException").doesNotContain("secreto");
        assertThat(reprogramada).isTrue();
    }

    @Test
    void laEsperaCreceDuplicandoseYTieneTope() {
        assertThat(StorageCleanupWorker.backoff(0)).isEqualTo(Duration.ofMinutes(1));
        assertThat(StorageCleanupWorker.backoff(1)).isEqualTo(Duration.ofMinutes(1));
        assertThat(StorageCleanupWorker.backoff(2)).isEqualTo(Duration.ofMinutes(2));
        assertThat(StorageCleanupWorker.backoff(3)).isEqualTo(Duration.ofMinutes(4));
        assertThat(StorageCleanupWorker.backoff(4)).isEqualTo(Duration.ofMinutes(8));
        assertThat(StorageCleanupWorker.backoff(10)).isEqualTo(Duration.ofHours(6));
        assertThat(StorageCleanupWorker.backoff(1000)).isEqualTo(Duration.ofHours(6));
    }
}