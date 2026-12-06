package com.proyecto.vehiculos.image;

import com.proyecto.vehiculos.image.dto.ImageResponse;
import com.proyecto.vehiculos.image.dto.ImageVariantsResponse;
import com.proyecto.vehiculos.image.dto.PublicImageResponse;
import com.proyecto.vehiculos.storage.StorageService;
import org.springframework.stereotype.Component;

/** Convierte fotos en sus respuestas, armando las URLs públicas de cada variante. */
@Component
public class ImageMapper {

    private final StorageService storage;

    public ImageMapper(StorageService storage) {
        this.storage = storage;
    }

    public ImageResponse admin(VehicleImage imagen) {
        return new ImageResponse(
                imagen.getId(),
                imagen.getDisplayOrder(),
                imagen.isPrimary(),
                imagen.getWidth(),
                imagen.getHeight(),
                urls(imagen));
    }

    public PublicImageResponse publico(VehicleImage imagen) {
        return new PublicImageResponse(imagen.getWidth(), imagen.getHeight(), urls(imagen));
    }

    private ImageVariantsResponse urls(VehicleImage imagen) {
        return new ImageVariantsResponse(
                url(imagen, ImageVariant.LARGE),
                url(imagen, ImageVariant.MEDIUM),
                url(imagen, ImageVariant.THUMB));
    }

    private String url(VehicleImage imagen, ImageVariant variante) {
        return storage.publicUrl(ImageKeys.variantKey(imagen.getStorageKey(), variante));
    }
}