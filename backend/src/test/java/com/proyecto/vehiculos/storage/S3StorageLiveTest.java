package com.proyecto.vehiculos.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;

/**
 * Prueba REAL contra el bucket configurado. No corre en la suite normal.
 *
 * Ejecutar con: -Dstorage.live=true -Dspring.profiles.active=dev
 * Crea y borra archivos bajo vehicles/selftest-<uuid>/ (nunca toca fotos reales).
 */
@SpringBootTest(classes = {StorageConfig.class, S3StorageService.class})
@EnabledIfSystemProperty(named = "storage.live", matches = "true")
class S3StorageLiveTest {

    // PNG de 1x1 píxel
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");

    @Autowired
    private StorageService storage;

    @Autowired
    private S3Client s3;

    @Autowired
    private StorageProperties props;

    private String prefix;

    @BeforeEach
    void setUp() {
        prefix = "vehicles/selftest-" + UUID.randomUUID() + "/";
    }

    @AfterEach
    void cleanUp() {
        storage.deleteByPrefix(prefix);
    }

    private int countObjects() {
        return s3.listObjectsV2(ListObjectsV2Request.builder()
                .bucket(props.bucket())
                .prefix(prefix)
                .build()).keyCount();
    }

    @Test
    void guardaYSeLeePorLaUrlPublica() throws Exception {
        String key = prefix + "foto.png";

        storage.save(key, PNG, "image/png");

        HttpResponse<byte[]> res = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create(storage.publicUrl(key)))
                        .timeout(Duration.ofSeconds(15))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());

        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(res.body()).isEqualTo(PNG);
        assertThat(res.headers().firstValue("content-type"))
                .hasValueSatisfying(v -> assertThat(v).startsWith("image/png"));
        System.out.println("[storage-live] Cache-Control recibido: "
                + res.headers().firstValue("cache-control").orElse("(ausente)"));
    }

    @Test
    void borraUnArchivoYBorrarDeNuevoNoFalla() {
        String key = prefix + "foto.png";
        storage.save(key, PNG, "image/png");
        assertThat(countObjects()).isEqualTo(1);

        storage.delete(key);
        assertThat(countObjects()).isZero();

        // Idempotente: borrar algo que ya no existe no es un error
        storage.delete(key);
    }

    @Test
    void borraPorPrefijoYConPrefijoVacioNoFalla() {
        storage.save(prefix + "a-thumb.png", PNG, "image/png");
        storage.save(prefix + "a-medium.png", PNG, "image/png");
        storage.save(prefix + "a-large.png", PNG, "image/png");
        assertThat(countObjects()).isEqualTo(3);

        storage.deleteByPrefix(prefix);
        assertThat(countObjects()).isZero();

        // Sin archivos bajo el prefijo: no hace nada y no falla
        storage.deleteByPrefix(prefix);
    }
}