package com.proyecto.vehiculos.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Error;
import software.amazon.awssdk.services.s3.model.S3Object;

@ExtendWith(MockitoExtension.class)
class S3StorageServiceTest {

    private static final String BASE_URL = "https://abc.supabase.co/storage/v1/object/public/vehiculos";

    @Mock
    private S3Client s3;

    private S3StorageService service;

    @BeforeEach
    void setUp() {
        StorageProperties props = new StorageProperties(
                "https://abc.storage.supabase.co/storage/v1/s3",
                "sa-east-1",
                "vehiculos",
                "clave-de-prueba",
                "secreto-de-prueba",
                BASE_URL);
        service = new S3StorageService(s3, props);
    }

    private static S3Object obj(String key) {
        return S3Object.builder().key(key).build();
    }

    // ---------- save ----------

    @Test
    void saveEnviaBucketClaveTipoYCache() {
        service.save("vehicles/12/abc-large.webp", new byte[] {1, 2, 3}, "image/webp");

        ArgumentCaptor<PutObjectRequest> captor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3).putObject(captor.capture(), any(RequestBody.class));
        PutObjectRequest req = captor.getValue();
        assertThat(req.bucket()).isEqualTo("vehiculos");
        assertThat(req.key()).isEqualTo("vehicles/12/abc-large.webp");
        assertThat(req.contentType()).isEqualTo("image/webp");
        assertThat(req.cacheControl()).contains("immutable");
    }

    @Test
    void saveEnvuelveElErrorDelSdkSinExponerDetalles() {
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(SdkClientException.create("detalle interno del endpoint"));

        assertThatThrownBy(() -> service.save("vehicles/1/a.webp", new byte[] {1}, "image/webp"))
                .isInstanceOf(StorageException.class)
                .hasMessageNotContaining("endpoint")
                .hasCauseInstanceOf(SdkClientException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"../secreto.webp", "/absoluta.webp", "vehicles/../x.webp",
            "a b.webp", "vehicles//x.webp", "a\\b.webp"})
    void saveRechazaClavesInvalidas(String key) {
        assertThatThrownBy(() -> service.save(key, new byte[] {1}, "image/webp"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(s3);
    }

    @Test
    void saveRechazaContenidoVacioYTipoFaltante() {
        assertThatThrownBy(() -> service.save("vehicles/1/a.webp", new byte[0], "image/webp"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.save("vehicles/1/a.webp", new byte[] {1}, " "))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(s3);
    }

    // ---------- delete ----------

    @Test
    void deleteBorraLaClaveIndicada() {
        service.delete("vehicles/12/abc-large.webp");

        ArgumentCaptor<DeleteObjectRequest> captor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3).deleteObject(captor.capture());
        assertThat(captor.getValue().bucket()).isEqualTo("vehiculos");
        assertThat(captor.getValue().key()).isEqualTo("vehicles/12/abc-large.webp");
    }

    @Test
    void deleteRechazaClaveInvalida() {
        assertThatThrownBy(() -> service.delete("../x"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(s3);
    }

    // ---------- deleteByPrefix ----------

    @Test
    void deleteByPrefixBorraTodoLoListado() {
        when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(
                ListObjectsV2Response.builder()
                        .contents(obj("vehicles/12/a.webp"), obj("vehicles/12/b.webp"))
                        .isTruncated(false)
                        .build());
        when(s3.deleteObjects(any(DeleteObjectsRequest.class)))
                .thenReturn(DeleteObjectsResponse.builder().build());

        service.deleteByPrefix("vehicles/12/");

        ArgumentCaptor<DeleteObjectsRequest> captor = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3).deleteObjects(captor.capture());
        List<String> keys = captor.getValue().delete().objects().stream()
                .map(ObjectIdentifier::key).toList();
        assertThat(keys).containsExactly("vehicles/12/a.webp", "vehicles/12/b.webp");
    }

    @Test
    void deleteByPrefixRecorreTodasLasPaginas() {
        when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(
                ListObjectsV2Response.builder()
                        .contents(obj("vehicles/12/a.webp"))
                        .isTruncated(true)
                        .nextContinuationToken("t1")
                        .build(),
                ListObjectsV2Response.builder()
                        .contents(obj("vehicles/12/b.webp"))
                        .isTruncated(false)
                        .build());
        when(s3.deleteObjects(any(DeleteObjectsRequest.class)))
                .thenReturn(DeleteObjectsResponse.builder().build());

        service.deleteByPrefix("vehicles/12/");

        verify(s3, times(2)).listObjectsV2(any(ListObjectsV2Request.class));
        ArgumentCaptor<DeleteObjectsRequest> captor = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3).deleteObjects(captor.capture());
        assertThat(captor.getValue().delete().objects()).hasSize(2);
    }

    @Test
    void deleteByPrefixSinArchivosNoBorraNada() {
        when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(
                ListObjectsV2Response.builder().isTruncated(false).build());

        service.deleteByPrefix("vehicles/99/");

        verify(s3, never()).deleteObjects(any(DeleteObjectsRequest.class));
    }

    @Test
    void deleteByPrefixFallaSiElProveedorInformaErroresParciales() {
        when(s3.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(
                ListObjectsV2Response.builder()
                        .contents(obj("vehicles/12/a.webp"))
                        .isTruncated(false)
                        .build());
        when(s3.deleteObjects(any(DeleteObjectsRequest.class))).thenReturn(
                DeleteObjectsResponse.builder()
                        .errors(S3Error.builder().key("vehicles/12/a.webp").code("AccessDenied").build())
                        .build());

        assertThatThrownBy(() -> service.deleteByPrefix("vehicles/12/"))
                .isInstanceOf(StorageException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"vehicles/12", "../", "/"})
    void deleteByPrefixRechazaPrefijosPeligrosos(String prefix) {
        assertThatThrownBy(() -> service.deleteByPrefix(prefix))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(s3);
    }

    // ---------- publicUrl ----------

    @Test
    void publicUrlConcatenaBaseYClave() {
        assertThat(service.publicUrl("vehicles/12/abc-large.webp"))
                .isEqualTo(BASE_URL + "/vehicles/12/abc-large.webp");
    }

    @Test
    void publicUrlRechazaClaveInvalida() {
        assertThatThrownBy(() -> service.publicUrl("../x"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}