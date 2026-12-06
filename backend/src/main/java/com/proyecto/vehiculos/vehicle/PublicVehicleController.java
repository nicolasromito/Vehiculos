package com.proyecto.vehiculos.vehicle;

import com.proyecto.vehiculos.common.PageResponse;
import com.proyecto.vehiculos.image.ImageMapper;
import com.proyecto.vehiculos.image.VehicleImage;
import com.proyecto.vehiculos.image.VehicleImageService;
import com.proyecto.vehiculos.image.dto.PublicImageResponse;
import com.proyecto.vehiculos.vehicle.dto.PublicVehicleDetailResponse;
import com.proyecto.vehiculos.vehicle.dto.PublicVehicleResponse;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/public/vehicles")
public class PublicVehicleController {

    private final VehicleService vehicles;
    private final VehicleImageService images;
    private final ImageMapper imageMapper;

    public PublicVehicleController(VehicleService vehicles, VehicleImageService images, ImageMapper imageMapper) {
        this.vehicles = vehicles;
        this.images = images;
        this.imageMapper = imageMapper;
    }

    @GetMapping
    public PageResponse<PublicVehicleResponse> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        Page<Vehicle> pagina = vehicles.listarPublicos(page, size);
        // Una sola consulta con las portadas de toda la página (en vez de una por vehículo).
        Map<Long, VehicleImage> portadas = images.portadas(
                pagina.getContent().stream().map(Vehicle::getId).toList());
        return PageResponse.of(pagina, vehiculo -> {
            VehicleImage portada = portadas.get(vehiculo.getId());
            return PublicVehicleResponse.from(vehiculo, portada == null ? null : imageMapper.publico(portada));
        });
    }

    @GetMapping("/{id}")
    public PublicVehicleDetailResponse obtener(@PathVariable Long id) {
        // Primero el vehículo: si no existe o no está disponible, da 404 sin consultar fotos.
        Vehicle vehiculo = vehicles.obtenerPublico(id);
        List<PublicImageResponse> fotos = images.listar(id).stream()
                .map(imageMapper::publico)
                .toList();
        return PublicVehicleDetailResponse.from(vehiculo, fotos);
    }
}