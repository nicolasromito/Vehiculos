package com.proyecto.vehiculos.storage;

import com.proyecto.vehiculos.database.SpringPostgresTestSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class StorageCleanupServiceTest extends SpringPostgresTestSupport {

    @Autowired
    private StorageCleanupService service;

    @Autowired
    private StorageCleanupRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    private static String uniquePrefix() {
        return "vehicles/selftest-" + UUID.randomUUID() + "/";
    }

    private int count(String target) {
        return jdbc.queryForObject("SELECT count(*) FROM storage_cleanup WHERE target = ?", Integer.class, target);
    }

    private String kindOf(String target) {
        return jdbc.queryForObject("SELECT kind FROM storage_cleanup WHERE target = ?", String.class, target);
    }

    @Test
    void programaElBorradoDeUnaCarpeta() {
        String prefix = uniquePrefix();

        service.schedulePrefixDeletion(prefix);

        assertThat(count(prefix)).isEqualTo(1);
        assertThat(kindOf(prefix)).isEqualTo("PREFIX");
    }

    @Test
    void programaElBorradoDeUnArchivo() {
        String key = uniquePrefix() + "large.webp";

        service.scheduleKeyDeletion(key);

        assertThat(count(key)).isEqualTo(1);
        assertThat(kindOf(key)).isEqualTo("KEY");
    }

    @Test
    void programarDosVecesLoMismoNoDuplicaNiAbortaLaTransaccion() {
        String prefix = uniquePrefix();

        service.schedulePrefixDeletion(prefix);
        service.schedulePrefixDeletion(prefix);

        // Si la transacción hubiera quedado abortada, esta consulta fallaría
        assertThat(count(prefix)).isEqualTo(1);
    }

    @Test
    void laTareaSeLeeComoEntidad() {
        String prefix = uniquePrefix();
        service.schedulePrefixDeletion(prefix);

        assertThat(repository.findAll()).anySatisfy(t -> {
            assertThat(t.getTarget()).isEqualTo(prefix);
            assertThat(t.getKind()).isEqualTo(CleanupKind.PREFIX);
            assertThat(t.getAttempts()).isZero();
            assertThat(t.getNextAttemptAt()).isNotNull();
        });
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"otra/carpeta/x.webp", "vehicles/../x.webp", "vehicles//x.webp", "vehicles/12/abc/"})
    void rechazaClavesDeArchivoInvalidas(String key) {
        assertThatThrownBy(() -> service.scheduleKeyDeletion(key))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"vehicles/12", "otra/", "/", "vehicles/../", "vehicles//12/"})
    void rechazaPrefijosInvalidos(String prefix) {
        assertThatThrownBy(() -> service.schedulePrefixDeletion(prefix))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void exigeUnaTransaccionAbierta() {
        assertThatThrownBy(() -> service.schedulePrefixDeletion(uniquePrefix()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}