package com.proyecto.vehiculos.vehicle;

import com.proyecto.vehiculos.audit.AuditAction;
import com.proyecto.vehiculos.audit.AuditService;
import com.proyecto.vehiculos.common.NotFoundException;
import com.proyecto.vehiculos.storage.StorageCleanupService;
import com.proyecto.vehiculos.vehicle.dto.VehicleRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VehicleService {

    private static final String ENTIDAD = "Vehicle";
    private static final int TAMANO_MAXIMO = 50;

    // El orden es fijo: los más recientes primero. No se acepta desde afuera.
    private static final Sort ORDEN = Sort.by(Sort.Direction.DESC, "createdAt")
            .and(Sort.by(Sort.Direction.DESC, "id"));

    private final VehicleRepository vehicles;
    private final AuditService audit;
    private final StorageCleanupService storageCleanup;

    public VehicleService(VehicleRepository vehicles,
                          AuditService audit,
                          StorageCleanupService storageCleanup) {
        this.vehicles = vehicles;
        this.audit = audit;
        this.storageCleanup = storageCleanup;
    }

    // ---------------------------------------------------------------- Público

    @Transactional(readOnly = true)
    public Page<Vehicle> listarPublicos(int pagina, int tamano) {
        return vehicles.findByAvailableTrue(paginar(pagina, tamano));
    }

    @Transactional(readOnly = true)
    public Vehicle obtenerPublico(Long id) {
        return vehicles.findByIdAndAvailableTrue(id)
                .orElseThrow(() -> new NotFoundException("Vehículo público " + id));
    }

    // --------------------------------------------------------- Administración

    @Transactional(readOnly = true)
    public Page<Vehicle> listarTodos(int pagina, int tamano) {
        return vehicles.findAll(paginar(pagina, tamano));
    }

    @Transactional(readOnly = true)
    public Vehicle obtener(Long id) {
        return buscar(id);
    }

    /** Crea el vehículo como NO disponible: se publica recién cuando el administrador lo decide. */
    @Transactional
    public Vehicle crear(VehicleRequest datos) {
        Vehicle vehiculo = new Vehicle(
                datos.name().trim(),
                datos.year(),
                datos.mileage(),
                datos.fuelType(),
                datos.transmission(),
                datos.price(),
                datos.currency(),
                datos.publicationUrl());
        vehiculo.setAvailable(false);

        Vehicle guardado = vehicles.save(vehiculo);
        audit.registrar(AuditAction.VEHICLE_CREATED, ENTIDAD, guardado.getId());
        return guardado;
    }

    @Transactional
    public Vehicle actualizar(Long id, VehicleRequest datos) {
        Vehicle vehiculo = buscar(id);
        vehiculo.setName(datos.name().trim());
        vehiculo.setYear(datos.year());
        vehiculo.setMileage(datos.mileage());
        vehiculo.setFuelType(datos.fuelType());
        vehiculo.setTransmission(datos.transmission());
        vehiculo.setPrice(datos.price());
        vehiculo.setCurrency(datos.currency());
        vehiculo.setPublicationUrl(datos.publicationUrl());

        audit.registrar(AuditAction.VEHICLE_UPDATED, ENTIDAD, id);
        return vehiculo;
    }

    @Transactional
    public Vehicle cambiarDisponibilidad(Long id, boolean disponible) {
        Vehicle vehiculo = buscar(id);
        vehiculo.setAvailable(disponible);

        audit.registrar(AuditAction.VEHICLE_AVAILABILITY_CHANGED, ENTIDAD, id);
        return vehiculo;
    }

    /**
     * Elimina el vehículo. Sus filas de fotos se borran en cascada.
     * Los archivos del almacenamiento NO se borran acá: se programa el borrado de la carpeta
     * "vehicles/{id}/" en la misma transacción, y el job de limpieza lo cumple con reintentos.
     * Así, o se confirma todo (filas + tarea) o no se confirma nada.
     */
    @Transactional
    public void eliminar(Long id) {
        Vehicle vehiculo = buscar(id);
        vehicles.delete(vehiculo);
        storageCleanup.schedulePrefixDeletion("vehicles/" + id + "/");

        audit.registrar(AuditAction.VEHICLE_DELETED, ENTIDAD, id);
    }

    // ---------------------------------------------------------------- Interno

    private Vehicle buscar(Long id) {
        return vehicles.findById(id)
                .orElseThrow(() -> new NotFoundException("Vehículo " + id));
    }

    private static Pageable paginar(int pagina, int tamano) {
        int paginaSegura = Math.max(pagina, 0);
        int tamanoSeguro = Math.min(Math.max(tamano, 1), TAMANO_MAXIMO);
        return PageRequest.of(paginaSegura, tamanoSeguro, ORDEN);
    }
}