package com.proyecto.vehiculos.vehicle;

import com.proyecto.vehiculos.audit.AuditAction;
import com.proyecto.vehiculos.audit.AuditService;
import com.proyecto.vehiculos.common.NotFoundException;
import com.proyecto.vehiculos.vehicle.dto.VehicleRequest;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.proyecto.vehiculos.storage.StorageCleanupService;
import org.mockito.InOrder;
import static org.mockito.Mockito.inOrder;
import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoMoreInteractions;
class VehicleServiceTest {

    private final VehicleRepository repositorio = mock(VehicleRepository.class);
    private final AuditService auditoria = mock(AuditService.class);
    private final StorageCleanupService limpieza = mock(StorageCleanupService.class);
    private final VehicleService servicio = new VehicleService(repositorio, auditoria, limpieza);
    private static VehicleRequest solicitud(String nombre) {
        return new VehicleRequest(nombre, 2022, 45000, FuelType.NAFTA, Transmission.MANUAL,
                new BigDecimal("18500000.00"), CurrencyCode.ARS, "https://ejemplo.com/a");
    }

    private static Vehicle vehiculoExistente() {
        return new Vehicle("Original", 2015, 90000, FuelType.DIESEL, Transmission.AUTOMATICA,
                new BigDecimal("1000.00"), CurrencyCode.USD, "https://ejemplo.com/original");
    }

    // ---------------------------------------------------------------- crear

    @Test
    void crearGuardaElVehiculoNoDisponibleYRegistraAuditoria() {
        when(repositorio.save(any(Vehicle.class))).thenAnswer(i -> i.getArgument(0));

        servicio.crear(solicitud("  Fiat Cronos  "));

        ArgumentCaptor<Vehicle> captor = ArgumentCaptor.forClass(Vehicle.class);
        verify(repositorio).save(captor.capture());
        Vehicle guardado = captor.getValue();
        assertFalse(guardado.isAvailable());
        assertEquals("Fiat Cronos", guardado.getName());
        assertEquals(2022, guardado.getYear());
        assertEquals(CurrencyCode.ARS, guardado.getCurrency());
        verify(auditoria).registrar(eq(AuditAction.VEHICLE_CREATED), eq("Vehicle"), any());
    }

    // ----------------------------------------------------------- actualizar

    @Test
    void actualizarCambiaLosDatosYRegistraAuditoria() {
        Vehicle existente = vehiculoExistente();
        when(repositorio.findById(5L)).thenReturn(Optional.of(existente));

        Vehicle resultado = servicio.actualizar(5L, solicitud("Nuevo nombre"));

        assertEquals("Nuevo nombre", resultado.getName());
        assertEquals(2022, resultado.getYear());
        assertEquals(45000, resultado.getMileage());
        assertEquals(FuelType.NAFTA, resultado.getFuelType());
        assertEquals(Transmission.MANUAL, resultado.getTransmission());
        assertEquals(CurrencyCode.ARS, resultado.getCurrency());
        verify(auditoria).registrar(AuditAction.VEHICLE_UPDATED, "Vehicle", 5L);
    }

    @Test
    void actualizarUnVehiculoInexistenteDaNotFoundYNoAudita() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> servicio.actualizar(99L, solicitud("X")));

        verifyNoInteractions(auditoria);
    }

    // --------------------------------------------------------- disponibilidad

    @Test
    void cambiarDisponibilidadActualizaElEstadoYAudita() {
        Vehicle existente = vehiculoExistente();
        existente.setAvailable(false);
        when(repositorio.findById(5L)).thenReturn(Optional.of(existente));

        Vehicle resultado = servicio.cambiarDisponibilidad(5L, true);

        assertTrue(resultado.isAvailable());
        verify(auditoria).registrar(AuditAction.VEHICLE_AVAILABILITY_CHANGED, "Vehicle", 5L);
    }

    // -------------------------------------------------------------- eliminar

    @Test
    void eliminarBorraElVehiculoYAudita() {
        Vehicle existente = vehiculoExistente();
        when(repositorio.findById(5L)).thenReturn(Optional.of(existente));

        servicio.eliminar(5L);

        verify(repositorio).delete(existente);
        verify(auditoria).registrar(AuditAction.VEHICLE_DELETED, "Vehicle", 5L);
    }

    @Test
    void eliminarProgramaElBorradoDeLaCarpetaDelVehiculoEnElAlmacenamiento() {
        when(repositorio.findById(5L)).thenReturn(Optional.of(vehiculoExistente()));

        servicio.eliminar(5L);

        verify(limpieza).schedulePrefixDeletion("vehicles/5/");
        verifyNoMoreInteractions(limpieza);
    }

    @Test
    void eliminarBorraLasFilasProgramaLaLimpiezaYRecienDespuesAudita() {
        Vehicle existente = vehiculoExistente();
        when(repositorio.findById(5L)).thenReturn(Optional.of(existente));

        servicio.eliminar(5L);

        InOrder orden = inOrder(repositorio, limpieza, auditoria);
        orden.verify(repositorio).delete(existente);
        orden.verify(limpieza).schedulePrefixDeletion("vehicles/5/");
        orden.verify(auditoria).registrar(AuditAction.VEHICLE_DELETED, "Vehicle", 5L);
    }

    @Test
    void eliminarUnVehiculoInexistenteDaNotFoundYNoProgramaNada() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> servicio.eliminar(99L));

        verify(repositorio, never()).delete(any());
        verifyNoInteractions(auditoria);
        verifyNoInteractions(limpieza);
    }

    // --------------------------------------------------------------- público

    @Test
    void obtenerPublicoDevuelveElVehiculoDisponible() {
        Vehicle existente = vehiculoExistente();
        when(repositorio.findByIdAndAvailableTrue(5L)).thenReturn(Optional.of(existente));

        assertEquals(existente, servicio.obtenerPublico(5L));
    }

    @Test
    void obtenerPublicoDaNotFoundSiNoEstaDisponible() {
        when(repositorio.findByIdAndAvailableTrue(5L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> servicio.obtenerPublico(5L));
    }

    // ------------------------------------------------------------ paginación

    private Pageable paginaPedidaAlListarPublicos(int pagina, int tamano) {
        when(repositorio.findByAvailableTrue(any(Pageable.class))).thenReturn(Page.empty());
        servicio.listarPublicos(pagina, tamano);
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repositorio).findByAvailableTrue(captor.capture());
        return captor.getValue();
    }

    @Test
    void limitaElTamanoDePaginaAlMaximo() {
        assertEquals(50, paginaPedidaAlListarPublicos(0, 1000).getPageSize());
    }

    @Test
    void elTamanoDePaginaMinimoEsUno() {
        assertEquals(1, paginaPedidaAlListarPublicos(0, 0).getPageSize());
    }

    @Test
    void unaPaginaNegativaSeCorrigeACero() {
        assertEquals(0, paginaPedidaAlListarPublicos(-5, 12).getPageNumber());
    }

    @Test
    void elOrdenEsSiempreLosMasRecientesPrimero() {
        Pageable pagina = paginaPedidaAlListarPublicos(0, 12);

        assertEquals("DESC", pagina.getSort().getOrderFor("createdAt").getDirection().name());
    }
}