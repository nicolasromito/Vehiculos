package com.proyecto.vehiculos.image;

/**
 * Tamaños en que se guarda cada foto. El lado mayor nunca supera maxSide.
 * IMPORTANTE: el orden va de mayor a menor, porque ImageProcessor genera
 * cada variante a partir de la anterior.
 */
public enum ImageVariant {
    LARGE("large", 1600),
    MEDIUM("medium", 900),
    THUMB("thumb", 400);

    private final String suffix;
    private final int maxSide;

    ImageVariant(String suffix, int maxSide) {
        this.suffix = suffix;
        this.maxSide = maxSide;
    }

    /** Sufijo para armar la clave de almacenamiento, por ejemplo "large". */
    public String suffix() {
        return suffix;
    }

    public int maxSide() {
        return maxSide;
    }
}