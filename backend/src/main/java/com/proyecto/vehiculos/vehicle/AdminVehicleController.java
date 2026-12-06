package com.proyecto.vehiculos.vehicle;

import com.proyecto.vehiculos.common.PageResponse;
import com.proyecto.vehiculos.image.ImageMapper;
import com.proyecto.vehiculos.image.VehicleImage;
import com.proyecto.vehiculos.image.VehicleImageService;
import com.proyecto.vehiculos.image.dto.ImageResponse;
import com.proyecto.vehiculos.vehicle.dto.AdminVehicleResponse;
import com.proyecto.vehiculos.vehicle.dto.AvailabilityRequest;
import com.proyecto.vehiculos.vehicle.dto.VehicleRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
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
import java.util.List;
import java.util.Map;

/**
 * Operaciones administrativas sobre vehículos.
 * Protección en capas: la cadena de seguridad exige ROLE_ADMIN para /api/admin/** y,
 * además, cada operación lo vuelve a comprobar con @PreAuthorize.
 * Toda respuesta incluye las fotos del vehículo, para que el panel siempre reciba el estado completo.
 */
@RestController
@RequestMapping("/api/admin/vehicles")
@PreAuthorize("hasRole('ADMIN')")
public class AdminVehicleController {

    private final VehicleService vehicles;
    private final VehicleImageService images;
    private final ImageMapper imageMapper;

    public AdminVehicleController(VehicleService vehicles, VehicleImageService images, ImageMapper imageMapper) {
        this.vehicles = vehicles;
        this.images = images;
        this.imageMapper = imageMapper;
    }

    @GetMapping
    public PageResponse<AdminVehicleResponse> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        Page<Vehicle> pagina = vehicles.listarTodos(page, size);
        // Una sola consulta con las fotos de toda la página (en vez de una por vehículo).
        Map<Long, List<VehicleImage>> fotos = images.listarPorVehiculo(
                pagina.getContent().stream().map(Vehicle::getId).toList());
        return PageResponse.of(pagina, vehiculo ->
                AdminVehicleResponse.from(vehiculo, aRespuestas(fotos.getOrDefault(vehiculo.getId(), List.of()))));
    }

    @GetMapping("/{id}")
    public AdminVehicleResponse obtener(@PathVariable Long id) {
        return conFotos(vehicles.obtener(id));
    }

    @PostMapping
    public ResponseEntity<AdminVehicleResponse> crear(@Valid @RequestBody VehicleRequest datos) {
        Vehicle creado = vehicles.crear(datos);
        return ResponseEntity
                .created(URI.create("/api/admin/vehicles/" + creado.getId()))
                .body(AdminVehicleResponse.from(creado, List.of()));   // recién creado: no tiene fotos
    }

    @PutMapping("/{id}")
    public AdminVehicleResponse actualizar(@PathVariable Long id, @Valid @RequestBody VehicleRequest datos) {
        return conFotos(vehicles.actualizar(id, datos));
    }

    @PatchMapping("/{id}/availability")
    public AdminVehicleResponse cambiarDisponibilidad(@PathVariable Long id,
                                                      @Valid @RequestBody AvailabilityRequest datos) {
        return conFotos(vehicles.cambiarDisponibilidad(id, datos.available()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        vehicles.eliminar(id);
    }

    // ---------------------------------------------------------------- Interno

    private AdminVehicleResponse conFotos(Vehicle vehiculo) {
        return AdminVehicleResponse.from(vehiculo, aRespuestas(images.listar(vehiculo.getId())));
    }

    private List<ImageResponse> aRespuestas(List<VehicleImage> fotos) {
        return fotos.stream().map(imageMapper::admin).toList();
    }
}