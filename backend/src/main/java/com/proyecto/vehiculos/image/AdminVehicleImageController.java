package com.proyecto.vehiculos.image;

import com.proyecto.vehiculos.image.dto.ImageResponse;
import com.proyecto.vehiculos.image.dto.ReorderRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * Fotos de un vehículo (administración). Una foto por petición: la carga múltiple del panel
 * manda una petición por archivo, así cada una tiene su propio resultado.
 * Protección en capas, igual que AdminVehicleController: la cadena de seguridad exige ROLE_ADMIN
 * para /api/admin/** y cada operación lo vuelve a comprobar con @PreAuthorize.
 */
@RestController
@RequestMapping("/api/admin/vehicles/{vehicleId}/images")
@PreAuthorize("hasRole('ADMIN')")
public class AdminVehicleImageController {

    private final VehicleImageService images;
    private final ImageMapper mapper;

    public AdminVehicleImageController(VehicleImageService images, ImageMapper mapper) {
        this.images = images;
        this.mapper = mapper;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImageResponse subir(@PathVariable Long vehicleId,
                               @RequestParam("file") MultipartFile archivo) {
        if (archivo.isEmpty()) {
            throw new InvalidImageException("No se recibió ninguna foto");
        }
        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException e) {
            throw new InvalidImageException("No se pudo leer el archivo recibido", e);
        }
        // Solo se usan los bytes: el nombre y el tipo MIME que declara el cliente no se confían.
        return mapper.admin(images.subir(vehicleId, contenido));
    }

    @DeleteMapping("/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long vehicleId, @PathVariable Long imageId) {
        images.eliminar(vehicleId, imageId);
    }

    @PutMapping("/order")
    public List<ImageResponse> reordenar(@PathVariable Long vehicleId,
                                         @Valid @RequestBody ReorderRequest datos) {
        return images.reordenar(vehicleId, datos.imageIds()).stream()
                .map(mapper::admin)
                .toList();
    }

    @PatchMapping("/{imageId}/primary")
    public ImageResponse marcarPrincipal(@PathVariable Long vehicleId, @PathVariable Long imageId) {
        return mapper.admin(images.marcarPrincipal(vehicleId, imageId));
    }
}