package com.proyecto.vehiculos.image;

import com.proyecto.vehiculos.audit.AuditAction;
import com.proyecto.vehiculos.audit.AuditService;
import com.proyecto.vehiculos.common.NotFoundException;
import com.proyecto.vehiculos.storage.StorageCleanupService;
import com.proyecto.vehiculos.storage.StorageService;
import com.proyecto.vehiculos.vehicle.CurrencyCode;
import com.proyecto.vehiculos.vehicle.FuelType;
import com.proyecto.vehiculos.vehicle.Transmission;
import com.proyecto.vehiculos.vehicle.Vehicle;
import com.proyecto.vehiculos.vehicle.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.Map;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.endsWith;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class VehicleImageServiceTest {

    private static final byte[] ARCHIVO = {1, 2, 3};
    private static final Pattern CARPETA = Pattern.compile("vehicles/5/[0-9a-f-]{36}");
    private static final Pattern CARPETA_CON_BARRA = Pattern.compile("vehicles/5/[0-9a-f-]{36}/");

    private final VehicleRepository vehiculos = mock(VehicleRepository.class);
    private final VehicleImageRepository imagenes = mock(VehicleImageRepository.class);
    private final ImageProcessor procesador = mock(ImageProcessor.class);
    private final StorageService almacenamiento = mock(StorageService.class);
    private final StorageCleanupService limpieza = mock(StorageCleanupService.class);
    private final AuditService auditoria = mock(AuditService.class);
    private final VehicleImageService servicio = new VehicleImageService(
            vehiculos, imagenes, procesador, almacenamiento, limpieza, auditoria,
            mock(PlatformTransactionManager.class));

    private final Vehicle vehiculo = new Vehicle("Fiat Cronos", 2022, 45000, FuelType.NAFTA,
            Transmission.MANUAL, new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");

    private static ProcessedImage procesada() {
        return new ProcessedImage(3000, 2000, List.of(
                new ProcessedVariant(ImageVariant.LARGE, new byte[]{1}, 1600, 1067),
                new ProcessedVariant(ImageVariant.MEDIUM, new byte[]{2}, 900, 600),
                new ProcessedVariant(ImageVariant.THUMB, new byte[]{3}, 400, 267)));
    }
        /** Crea una foto ya persistida del vehículo de prueba (el id se asigna por reflexión). */
    private VehicleImage foto(long id, int orden, boolean principal) {
        VehicleImage foto = new VehicleImage("vehicles/5/k" + id, orden, principal, 100, 100);
        ReflectionTestUtils.setField(foto, "id", id);
        vehiculo.addImage(foto);
        return foto;
    }
    @BeforeEach
    void preparar() {
        when(vehiculos.existsById(5L)).thenReturn(true);
        when(vehiculos.findByIdForUpdate(5L)).thenReturn(Optional.of(vehiculo));
        when(imagenes.countByVehicleId(5L)).thenReturn(0L);
        when(procesador.process(ARCHIVO)).thenReturn(procesada());
        when(imagenes.saveAndFlush(any(VehicleImage.class))).thenAnswer(i -> i.getArgument(0));
    }

    // ------------------------------------------------------------ camino feliz

    @Test
    void subeLasTresVariantesBajoLaMismaCarpetaGeneradaPorElServidor() {
        servicio.subir(5L, ARCHIVO);

        ArgumentCaptor<String> claves = ArgumentCaptor.forClass(String.class);
        verify(almacenamiento, times(3)).save(claves.capture(), any(byte[].class), eq("image/webp"));
        List<String> subidas = claves.getAllValues();
        String carpeta = subidas.get(0).substring(0, subidas.get(0).lastIndexOf('/'));

        assertTrue(CARPETA.matcher(carpeta).matches());
        assertEquals(List.of(carpeta + "/large.webp", carpeta + "/medium.webp", carpeta + "/thumb.webp"), subidas);
    }

    @Test
    void laPrimeraFotoQuedaPrincipalConOrdenUnoYLasMedidasDeLaOriginal() {
        servicio.subir(5L, ARCHIVO);

        ArgumentCaptor<VehicleImage> captor = ArgumentCaptor.forClass(VehicleImage.class);
        verify(imagenes).saveAndFlush(captor.capture());
        VehicleImage imagen = captor.getValue();

        assertTrue(CARPETA.matcher(imagen.getStorageKey()).matches());
        assertEquals(1, imagen.getDisplayOrder());
        assertTrue(imagen.isPrimary());
        assertEquals(3000, imagen.getWidth());
        assertEquals(2000, imagen.getHeight());
        verify(almacenamiento).save(eq(imagen.getStorageKey() + "/large.webp"), any(byte[].class), anyString());
    }

    @Test
    void laSegundaFotoVaAlFinalYNoEsPrincipal() {
        vehiculo.addImage(new VehicleImage("vehicles/5/existente", 3, true, 100, 100));

        servicio.subir(5L, ARCHIVO);

        ArgumentCaptor<VehicleImage> captor = ArgumentCaptor.forClass(VehicleImage.class);
        verify(imagenes).saveAndFlush(captor.capture());
        assertEquals(4, captor.getValue().getDisplayOrder());
        assertFalse(captor.getValue().isPrimary());
    }

    @Test
    void siElVehiculoNoTienePrincipalLaNuevaFotoLoEs() {
        vehiculo.addImage(new VehicleImage("vehicles/5/existente", 1, false, 100, 100));

        servicio.subir(5L, ARCHIVO);

        ArgumentCaptor<VehicleImage> captor = ArgumentCaptor.forClass(VehicleImage.class);
        verify(imagenes).saveAndFlush(captor.capture());
        assertTrue(captor.getValue().isPrimary());
    }

    @Test
    void auditaLaFotoAgregada() {
        servicio.subir(5L, ARCHIVO);

        verify(auditoria).registrar(eq(AuditAction.IMAGE_ADDED), eq("VehicleImage"), any());
    }

    // ------------------------------------------------------ rechazos tempranos

    @Test
    void unVehiculoInexistenteDaNotFoundYNoHaceNada() {
        when(vehiculos.existsById(99L)).thenReturn(false);

        assertThrows(NotFoundException.class, () -> servicio.subir(99L, ARCHIVO));

        verifyNoInteractions(procesador, almacenamiento, auditoria);
    }

    @Test
    void conCuarentaFotasSeRechazaAntesDeProcesar() {
        when(imagenes.countByVehicleId(5L)).thenReturn(40L);

        assertThrows(InvalidImageException.class, () -> servicio.subir(5L, ARCHIVO));

        verifyNoInteractions(procesador, almacenamiento, auditoria);
    }

    @Test
    void unaFotoInvalidaSePropagaSinSubirNiBorrarNada() {
        when(procesador.process(ARCHIVO)).thenThrow(new InvalidImageException("Formato no soportado"));

        InvalidImageException error = assertThrows(InvalidImageException.class, () -> servicio.subir(5L, ARCHIVO));

        assertEquals("Formato no soportado", error.getMessage());
        verifyNoInteractions(almacenamiento, auditoria, limpieza);
    }

    // ------------------------------------------------------------ compensación

    @Test
    void siElLimiteSeAlcanzaDentroDelLockSeBorraLoSubido() {
        for (int i = 1; i <= 40; i++) {
            vehiculo.addImage(new VehicleImage("vehicles/5/f" + i, i, i == 1, 100, 100));
        }
        when(imagenes.countByVehicleId(5L)).thenReturn(39L);   // otra subida se coló entre medio

        assertThrows(InvalidImageException.class, () -> servicio.subir(5L, ARCHIVO));

        ArgumentCaptor<String> prefijo = ArgumentCaptor.forClass(String.class);
        verify(almacenamiento).deleteByPrefix(prefijo.capture());
        assertTrue(CARPETA_CON_BARRA.matcher(prefijo.getValue()).matches());
        verify(imagenes, never()).saveAndFlush(any());
        verifyNoInteractions(auditoria);
    }

    @Test
    void siFallaLaSubidaDeUnaVarianteSeBorraLoSubidoYNoSeInserta() {
        doThrow(new RuntimeException("fallo de red"))
                .when(almacenamiento).save(endsWith("/medium.webp"), any(byte[].class), anyString());

        assertThrows(RuntimeException.class, () -> servicio.subir(5L, ARCHIVO));

        ArgumentCaptor<String> prefijo = ArgumentCaptor.forClass(String.class);
        verify(almacenamiento).deleteByPrefix(prefijo.capture());
        assertTrue(CARPETA_CON_BARRA.matcher(prefijo.getValue()).matches());
        verify(imagenes, never()).saveAndFlush(any());
        verifyNoInteractions(auditoria, limpieza);
    }

    @Test
    void siFallaLaInsercionSeBorraLoSubidoYSePropagaElErrorOriginal() {
        RuntimeException fallo = new RuntimeException("violación de restricción");
        when(imagenes.saveAndFlush(any(VehicleImage.class))).thenThrow(fallo);

        RuntimeException error = assertThrows(RuntimeException.class, () -> servicio.subir(5L, ARCHIVO));

        assertSame(fallo, error);
        verify(almacenamiento).deleteByPrefix(anyString());
        verifyNoInteractions(limpieza, auditoria);
    }

    @Test
    void siTambienFallaElBorradoSeProgramaLaLimpiezaYSePropagaElErrorOriginal() {
        RuntimeException fallo = new RuntimeException("violación de restricción");
        when(imagenes.saveAndFlush(any(VehicleImage.class))).thenThrow(fallo);
        doThrow(new RuntimeException("almacenamiento caído")).when(almacenamiento).deleteByPrefix(anyString());

        RuntimeException error = assertThrows(RuntimeException.class, () -> servicio.subir(5L, ARCHIVO));

        assertSame(fallo, error);
        ArgumentCaptor<String> prefijo = ArgumentCaptor.forClass(String.class);
        verify(almacenamiento).deleteByPrefix(prefijo.capture());
        verify(limpieza).schedulePrefixDeletion(prefijo.getValue());
    }
        // ---------------------------------------------------------------- eliminar

    @Test
    void eliminarQuitaLaFilaProgramaLaLimpiezaDeSuCarpetaYAudita() {
        foto(11, 1, true);
        foto(12, 2, false);

        servicio.eliminar(5L, 12L);

        assertEquals(1, vehiculo.getImages().size());
        verify(limpieza).schedulePrefixDeletion("vehicles/5/k12/");
        verify(auditoria).registrar(AuditAction.IMAGE_DELETED, "VehicleImage", 12L);
        verify(almacenamiento, never()).deleteByPrefix(anyString());   // el borrado real lo hace el job
    }

    @Test
    void borrarUnaFotoQueNoEsPrincipalNoCambiaLaPrincipal() {
        VehicleImage principal = foto(11, 1, true);
        foto(12, 2, false);

        servicio.eliminar(5L, 12L);

        assertTrue(principal.isPrimary());
    }

    @Test
    void borrarLaPrincipalPromueveLaSiguientePorOrdenDespuesDelFlush() {
        foto(11, 1, true);
        VehicleImage segunda = foto(12, 2, false);
        VehicleImage tercera = foto(13, 3, false);
        boolean[] marcadaAlFlushear = {true};
        doAnswer(i -> {
            marcadaAlFlushear[0] = segunda.isPrimary();
            return null;
        }).when(imagenes).flush();

        servicio.eliminar(5L, 11L);

        assertFalse(marcadaAlFlushear[0]);     // la nueva se marca DESPUÉS del flush
        assertTrue(segunda.isPrimary());
        assertFalse(tercera.isPrimary());
    }

    @Test
    void borrarLaUnicaFotoDejaElVehiculoSinFotos() {
        foto(11, 1, true);

        servicio.eliminar(5L, 11L);

        assertTrue(vehiculo.getImages().isEmpty());
    }

    @Test
    void eliminarUnaFotoDeOtroVehiculoDaNotFoundYNoProgramaNada() {
        foto(11, 1, true);

        assertThrows(NotFoundException.class, () -> servicio.eliminar(5L, 999L));

        assertEquals(1, vehiculo.getImages().size());
        verifyNoInteractions(limpieza, auditoria);
    }

    @Test
    void eliminarEnUnVehiculoInexistenteDaNotFound() {
        when(vehiculos.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> servicio.eliminar(99L, 11L));

        verifyNoInteractions(limpieza, auditoria);
    }

    // --------------------------------------------------------------- reordenar

    @Test
    void reordenarRenumeraDeUnoAEneSegunLaListaYAudita() {
        VehicleImage a = foto(11, 1, true);
        VehicleImage b = foto(12, 2, false);
        VehicleImage c = foto(13, 3, false);

        List<VehicleImage> resultado = servicio.reordenar(5L, List.of(13L, 11L, 12L));

        assertEquals(1, c.getDisplayOrder());
        assertEquals(2, a.getDisplayOrder());
        assertEquals(3, b.getDisplayOrder());
        assertEquals(List.of(c, a, b), resultado);
        verify(auditoria).registrar(AuditAction.IMAGE_REORDERED, "Vehicle", 5L);
    }

    @Test
    void reordenarDifiereLasRestriccionesAntesDelFlush() {
        foto(11, 1, true);
        foto(12, 2, false);

        servicio.reordenar(5L, List.of(12L, 11L));

        InOrder orden = inOrder(imagenes);
        orden.verify(imagenes).diferirRestricciones();
        orden.verify(imagenes).flush();
    }

    @Test
    void reordenarConUnaListaQueNoCoincideDaErrorYNoToscaNada() {
        VehicleImage a = foto(11, 1, true);
        VehicleImage b = foto(12, 2, false);

        List<List<Long>> invalidas = List.of(
                List.of(11L),                 // falta una
                List.of(11L, 11L),            // repetida
                List.of(11L, 12L, 13L),       // sobra una
                List.of(11L, 999L));          // una ajena
        for (List<Long> ids : invalidas) {
            assertThrows(InvalidImageException.class, () -> servicio.reordenar(5L, ids));
        }

        assertEquals(1, a.getDisplayOrder());
        assertEquals(2, b.getDisplayOrder());
        verify(imagenes, never()).flush();
        verifyNoInteractions(auditoria);
    }

    @Test
    void reordenarConListaNulaDaError() {
        foto(11, 1, true);

        assertThrows(InvalidImageException.class, () -> servicio.reordenar(5L, null));
    }

    // ----------------------------------------------------------- marcarPrincipal

    @Test
    void marcarPrincipalQuitaLaMarcaAnteriorHaceFlushYRecienDespuesMarcaLaNueva() {
        VehicleImage vieja = foto(11, 1, true);
        VehicleImage nueva = foto(12, 2, false);
        boolean[] estadoAlFlushear = new boolean[2];   // [vieja marcada, nueva marcada]
        doAnswer(i -> {
            estadoAlFlushear[0] = vieja.isPrimary();
            estadoAlFlushear[1] = nueva.isPrimary();
            return null;
        }).when(imagenes).flush();

        VehicleImage resultado = servicio.marcarPrincipal(5L, 12L);

        assertFalse(estadoAlFlushear[0]);
        assertFalse(estadoAlFlushear[1]);
        assertFalse(vieja.isPrimary());
        assertTrue(nueva.isPrimary());
        assertSame(nueva, resultado);
        verify(auditoria).registrar(AuditAction.IMAGE_PRIMARY_CHANGED, "VehicleImage", 12L);
    }

    @Test
    void marcarPrincipalLaQueYaEsPrincipalNoHaceNada() {
        VehicleImage principal = foto(11, 1, true);

        servicio.marcarPrincipal(5L, 11L);

        assertTrue(principal.isPrimary());
        verify(imagenes, never()).flush();
        verifyNoInteractions(auditoria);
    }

    @Test
    void marcarPrincipalUnaFotoAjenaDaNotFound() {
        foto(11, 1, true);

        assertThrows(NotFoundException.class, () -> servicio.marcarPrincipal(5L, 999L));

        verifyNoInteractions(auditoria);
    }
        // ---------------------------------------------------------------- consultas

    private static Vehicle vehiculoConId(long id) {
        Vehicle v = new Vehicle("V" + id, 2020, 1000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("1.00"), CurrencyCode.ARS, "https://ejemplo.com/x");
        ReflectionTestUtils.setField(v, "id", id);
        return v;
    }

    private static VehicleImage fotoDe(Vehicle v, long id, int orden, boolean principal) {
        VehicleImage f = new VehicleImage("vehicles/" + v.getId() + "/k" + id, orden, principal, 100, 100);
        ReflectionTestUtils.setField(f, "id", id);
        v.addImage(f);
        return f;
    }

    @Test
    void listarDevuelveLasFotosDelVehiculoEnOrden() {
        VehicleImage a = foto(11, 1, true);
        VehicleImage b = foto(12, 2, false);
        when(imagenes.findByVehicleIdOrderByDisplayOrderAsc(5L)).thenReturn(List.of(a, b));

        assertEquals(List.of(a, b), servicio.listar(5L));
    }

    @Test
    void listarPorVehiculoSinIdsNoConsultaLaBase() {
        assertTrue(servicio.listarPorVehiculo(List.of()).isEmpty());

        verify(imagenes, never()).findAllByVehicleIds(anyCollection());
    }

    @Test
    void listarPorVehiculoAgrupaLasFotosPorVehiculoRespetandoElOrden() {
        Vehicle cinco = vehiculoConId(5);
        Vehicle seis = vehiculoConId(6);
        VehicleImage a = fotoDe(cinco, 11, 1, true);
        VehicleImage b = fotoDe(cinco, 12, 2, false);
        VehicleImage c = fotoDe(seis, 21, 1, true);
        when(imagenes.findAllByVehicleIds(List.of(5L, 6L))).thenReturn(List.of(a, c, b));

        Map<Long, List<VehicleImage>> resultado = servicio.listarPorVehiculo(List.of(5L, 6L));

        assertEquals(List.of(a, b), resultado.get(5L));
        assertEquals(List.of(c), resultado.get(6L));
    }

    @Test
    void portadasSinIdsNoConsultaLaBase() {
        assertTrue(servicio.portadas(List.of()).isEmpty());

        verify(imagenes, never()).findPrimaryByVehicleIds(anyCollection());
    }

    @Test
    void portadasDevuelveUnaFotoPorVehiculo() {
        Vehicle cinco = vehiculoConId(5);
        Vehicle seis = vehiculoConId(6);
        VehicleImage a = fotoDe(cinco, 11, 1, true);
        VehicleImage c = fotoDe(seis, 21, 1, true);
        when(imagenes.findPrimaryByVehicleIds(List.of(5L, 6L))).thenReturn(List.of(a, c));

        Map<Long, VehicleImage> resultado = servicio.portadas(List.of(5L, 6L));

        assertEquals(a, resultado.get(5L));
        assertEquals(c, resultado.get(6L));
    }
}