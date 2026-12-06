package com.proyecto.vehiculos.image;

/**
 * Única fuente de verdad del nombre de cada variante en el almacenamiento:
 * "{claveBase}/{variante}.webp", por ejemplo "vehicles/12/3f9c.../thumb.webp".
 * Lo usan tanto la subida (guardar) como las respuestas (armar la URL pública).
 */
public final class ImageKeys {

    private static final String EXTENSION = ".webp";

    private ImageKeys() {
    }

    public static String variantKey(String baseKey, ImageVariant variant) {
        return baseKey + "/" + variant.suffix() + EXTENSION;
    }
}