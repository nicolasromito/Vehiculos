package com.proyecto.vehiculos.storage;

import com.proyecto.vehiculos.database.SpringPostgresTestSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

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
class StorageCleanupJobTest extends SpringPostgresTestSupport {

    @Autowired
    private StorageCleanupJob job;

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

    private void insertDue(String target, int minutesAgo) {
        jdbc.update("INSERT INTO storage_cleanup (kind, target, next_attempt_at) "
                + "VALUES ('PREFIX', ?, now() - make_interval(mins => ?))", target, minutesAgo);
    }

    private int count() {
        return jdbc.queryForObject("SELECT count(*) FROM storage_cleanup", Integer.class);
    }

    @Test
    void sinTareasNoProcesaNada() {
        assertThat(job.runOnce()).isZero();
    }

    @Test
    void procesaTodasLasTareasPendientesEnUnCiclo() {
        insertDue(uniquePrefix(), 3);
        insertDue(uniquePrefix(), 2);
        insertDue(uniquePrefix(), 1);

        assertThat(job.runOnce()).isEqualTo(3);

        verify(storage, times(3)).deleteByPrefix(anyString());
        assertThat(count()).isZero();
    }

    @Test
    void unaTareaQueFallaNoImpideLasSiguientesNiGeneraUnBucle() {
        String queFalla = uniquePrefix();
        String queAnda = uniquePrefix();
        insertDue(queFalla, 10);   // más antigua: se intenta primero
        insertDue(queAnda, 1);
        doThrow(new StorageException("fallo")).when(storage).deleteByPrefix(queFalla);

        // Las dos se procesan una vez: una se cumple y la otra se reprograma hacia el futuro
        assertThat(job.runOnce()).isEqualTo(2);

        assertThat(count()).isEqualTo(1);
        Integer attempts = jdbc.queryForObject(
                "SELECT attempts FROM storage_cleanup WHERE target = ?", Integer.class, queFalla);
        assertThat(attempts).isEqualTo(1);
        verify(storage, times(1)).deleteByPrefix(queFalla);
    }
}