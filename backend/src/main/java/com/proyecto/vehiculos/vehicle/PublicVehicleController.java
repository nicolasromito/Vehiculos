package com.proyecto.vehiculos.vehicle;

import com.proyecto.vehiculos.common.PageResponse;
import com.proyecto.vehiculos.vehicle.dto.PublicVehicleResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/vehicles")
public class PublicVehicleController {

    private final VehicleService vehicles;

    public PublicVehicleController(VehicleService vehicles) {
        this.vehicles = vehicles;
    }

    @GetMapping
    public PageResponse<PublicVehicleResponse> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return PageResponse.of(vehicles.listarPublicos(page, size), PublicVehicleResponse::from);
    }

    @GetMapping("/{id}")
    public PublicVehicleResponse obtener(@PathVariable Long id) {
        return PublicVehicleResponse.from(vehicles.obtenerPublico(id));
    }
}