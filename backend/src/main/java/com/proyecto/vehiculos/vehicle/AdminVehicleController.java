package com.proyecto.vehiculos.vehicle;

import com.proyecto.vehiculos.common.PageResponse;
import com.proyecto.vehiculos.vehicle.dto.AdminVehicleResponse;
import com.proyecto.vehiculos.vehicle.dto.AvailabilityRequest;
import com.proyecto.vehiculos.vehicle.dto.VehicleRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Operaciones administrativas sobre vehículos.
 * Protección en capas: la cadena de seguridad exige ROLE_ADMIN para /api/admin/** y,
 * además, cada operación lo vuelve a comprobar con @PreAuthorize.
 */
@RestController
@RequestMapping("/api/admin/vehicles")
@PreAuthorize("hasRole('ADMIN')")
public class AdminVehicleController {

    private final VehicleService vehicles;

    public AdminVehicleController(VehicleService vehicles) {
        this.vehicles = vehicles;
    }

    @GetMapping
    public PageResponse<AdminVehicleResponse> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return PageResponse.of(vehicles.listarTodos(page, size), AdminVehicleResponse::from);
    }

    @GetMapping("/{id}")
    public AdminVehicleResponse obtener(@PathVariable Long id) {
        return AdminVehicleResponse.from(vehicles.obtener(id));
    }

    @PostMapping
    public ResponseEntity<AdminVehicleResponse> crear(@Valid @RequestBody VehicleRequest datos) {
        Vehicle creado = vehicles.crear(datos);
        return ResponseEntity
                .created(URI.create("/api/admin/vehicles/" + creado.getId()))
                .body(AdminVehicleResponse.from(creado));
    }

    @PutMapping("/{id}")
    public AdminVehicleResponse actualizar(@PathVariable Long id, @Valid @RequestBody VehicleRequest datos) {
        return AdminVehicleResponse.from(vehicles.actualizar(id, datos));
    }

    @PatchMapping("/{id}/availability")
    public AdminVehicleResponse cambiarDisponibilidad(@PathVariable Long id,
                                                      @Valid @RequestBody AvailabilityRequest datos) {
        return AdminVehicleResponse.from(vehicles.cambiarDisponibilidad(id, datos.available()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        vehicles.eliminar(id);
    }
}