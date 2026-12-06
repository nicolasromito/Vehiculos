package com.proyecto.vehiculos.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Implementación de StorageService sobre cualquier almacenamiento compatible con S3
 * (hoy Supabase Storage). Nada del SDK sale de esta clase.
 */
@Service
public class S3StorageService implements StorageService {

    private static final Pattern KEY_PATTERN = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9/_.-]*$");
    private static final int MAX_KEY_LENGTH = 512;
    private static final int DELETE_BATCH_SIZE = 1000;
    // Las claves llevan un UUID y nunca se reutilizan, por eso es seguro cachear un año
    private static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

    private final S3Client s3;
    private final String bucket;
    private final String publicBaseUrl;

    public S3StorageService(S3Client s3, StorageProperties props) {
        this.s3 = s3;
        this.bucket = props.bucket();
        this.publicBaseUrl = props.publicBaseUrl();
    }

    @Override
    public void save(String key, byte[] content, String contentType) {
        requireValidKey(key);
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("El contenido no puede estar vacío");
        }
        if (contentType == null || contentType.isBlank()) {
            throw new IllegalArgumentException("Falta el tipo de contenido");
        }
        try {
            s3.putObject(PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(key)
                            .contentType(contentType)
                            .cacheControl(CACHE_CONTROL)
                            .build(),
                    RequestBody.fromBytes(content));
        } catch (SdkException e) {
            throw new StorageException("No se pudo guardar el archivo", e);
        }
    }

    @Override
    public void delete(String key) {
        requireValidKey(key);
        try {
            s3.deleteObject(DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build());
        } catch (SdkException e) {
            throw new StorageException("No se pudo borrar el archivo", e);
        }
    }

    @Override
    public void deleteByPrefix(String prefix) {
        requireValidKey(prefix);
        if (!prefix.endsWith("/")) {
            // Protege contra borrar de más: "vehicles/1" también alcanzaría "vehicles/12/"
            throw new IllegalArgumentException("El prefijo debe terminar en '/'");
        }
        try {
            List<String> keys = listKeys(prefix);
            for (int i = 0; i < keys.size(); i += DELETE_BATCH_SIZE) {
                List<ObjectIdentifier> batch = keys
                        .subList(i, Math.min(i + DELETE_BATCH_SIZE, keys.size()))
                        .stream()
                        .map(k -> ObjectIdentifier.builder().key(k).build())
                        .toList();

                DeleteObjectsResponse response = s3.deleteObjects(DeleteObjectsRequest.builder()
                        .bucket(bucket)
                        .delete(Delete.builder().objects(batch).quiet(true).build())
                        .build());

                // deleteObjects no lanza excepción si falla algún archivo: lo informa en la respuesta
                if (response.hasErrors()) {
                    throw new StorageException(
                            "No se pudieron borrar " + response.errors().size() + " archivos");
                }
            }
        } catch (SdkException e) {
            throw new StorageException("No se pudieron borrar los archivos", e);
        }
    }

    @Override
    public String publicUrl(String key) {
        requireValidKey(key);
        return publicBaseUrl + "/" + key;
    }

    private List<String> listKeys(String prefix) {
        List<String> keys = new ArrayList<>();
        String token = null;
        do {
            ListObjectsV2Response page = s3.listObjectsV2(ListObjectsV2Request.builder()
                    .bucket(bucket)
                    .prefix(prefix)
                    .continuationToken(token)
                    .build());
            page.contents().forEach(o -> keys.add(o.key()));
            token = Boolean.TRUE.equals(page.isTruncated()) ? page.nextContinuationToken() : null;
        } while (token != null);
        return keys;
    }

    private static void requireValidKey(String key) {
        if (key == null
                || key.length() > MAX_KEY_LENGTH
                || !KEY_PATTERN.matcher(key).matches()
                || key.contains("..")
                || key.contains("//")) {
            throw new IllegalArgumentException("Clave de almacenamiento inválida");
        }
    }
}