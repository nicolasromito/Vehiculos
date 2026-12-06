package com.proyecto.vehiculos.storage;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StoragePropertiesTest {

    private static Validator validator;

    @BeforeAll
    static void init() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private static StorageProperties valid() {
        return new StorageProperties(
                "https://abc.storage.supabase.co/storage/v1/s3",
                "sa-east-1",
                "vehiculos",
                "clave-de-prueba",
                "secreto-de-prueba",
                "https://abc.supabase.co/storage/v1/object/public/vehiculos");
    }

    @Test
    void configuracionValidaNoTieneErrores() {
        assertThat(validator.validate(valid())).isEmpty();
    }

    @Test
    void camposVaciosSeRechazan() {
        StorageProperties vacia = new StorageProperties("", "", "", "", "", "");

        Set<ConstraintViolation<StorageProperties>> errores = validator.validate(vacia);

        assertThat(errores)
                .extracting(e -> e.getPropertyPath().toString())
                .contains("endpoint", "region", "bucket",
                        "accessKeyId", "secretAccessKey", "publicBaseUrl");
    }

    @Test
    void urlPublicaConBarraFinalSeRechaza() {
        StorageProperties conBarra = new StorageProperties(
                "https://abc.storage.supabase.co/storage/v1/s3",
                "sa-east-1",
                "vehiculos",
                "clave-de-prueba",
                "secreto-de-prueba",
                "https://abc.supabase.co/storage/v1/object/public/vehiculos/");

        assertThat(validator.validate(conBarra))
                .extracting(e -> e.getPropertyPath().toString())
                .containsExactly("publicBaseUrl");
    }

    @Test
    void urlConEsquemaPeligrosoSeRechaza() {
        StorageProperties peligrosa = new StorageProperties(
                "javascript:alert(1)",
                "sa-east-1",
                "vehiculos",
                "clave-de-prueba",
                "secreto-de-prueba",
                "data:text/html,hola");

        assertThat(validator.validate(peligrosa))
                .extracting(e -> e.getPropertyPath().toString())
                .contains("endpoint", "publicBaseUrl");
    }

    @Test
    void toStringNoExponeCredenciales() {
        String texto = valid().toString();

        assertThat(texto)
                .doesNotContain("clave-de-prueba")
                .doesNotContain("secreto-de-prueba");
    }
}