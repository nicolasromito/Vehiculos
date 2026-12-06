package com.proyecto.vehiculos.image;

/** Formatos de entrada aceptados. Ambos los decodifica el JDK en Java puro. */
public enum ImageFormat {
    JPEG("jpeg"),
    PNG("png");

    private final String readerName;

    ImageFormat(String readerName) {
        this.readerName = readerName;
    }

    /** Nombre con el que ImageIO identifica a su lector de este formato. */
    public String readerName() {
        return readerName;
    }
}