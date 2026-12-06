package com.proyecto.vehiculos.storage;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuración del almacenamiento de archivos (API compatible con S3).
 * Se lee de app.storage.* y se valida al arrancar: si falta algo, la app no inicia.
 */
@Validated
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(

        @NotBlank
        @Pattern(regexp = "^https?://\\S+$", message = "debe ser una URL http(s) sin espacios")
        String endpoint,

        @NotBlank
        String region,

        @NotBlank
        @Pattern(regexp = "^[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]$",
                message = "nombre de bucket inválido (minúsculas, números, punto y guion)")
        String bucket,

        @NotBlank
        String accessKeyId,

        @NotBlank
        String secretAccessKey,

        @NotBlank
        @Pattern(regexp = "^https?://\\S*[^/\\s]$",
                message = "debe ser una URL http(s) sin espacios y sin barra final")
        String publicBaseUrl
) {

    /** Evita que las credenciales aparezcan en logs si alguien imprime el objeto. */
    @Override
    public String toString() {
        return "StorageProperties[endpoint=" + endpoint
                + ", region=" + region
                + ", bucket=" + bucket
                + ", publicBaseUrl=" + publicBaseUrl
                + ", accessKeyId=***, secretAccessKey=***]";
    }
}