package com.proyecto.vehiculos.image;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Orientación EXIF de las fotos (valores 1 a 8).
 *
 * Los celulares guardan la foto "acostada" y anotan en el EXIF cómo girarla.
 * Como al re-codificar se descarta el EXIF, hay que aplicar la orientación antes.
 *
 * El archivo viene del usuario: toda lectura verifica límites y, ante cualquier
 * anomalía, se asume orientación normal (1) en vez de fallar.
 */
public final class ImageOrientation {

    public static final int NORMAL = 1;

    private static final int TAG_ORIENTATION = 0x0112;
    private static final int TYPE_SHORT = 3;

    private ImageOrientation() {
    }

    /** Lee la orientación EXIF de un JPEG. Devuelve 1 si no hay o si algo no cuadra. */
    public static int readExifOrientation(byte[] jpeg) {
        try {
            return parse(jpeg);
        } catch (RuntimeException e) {
            // Cualquier lectura fuera de rango o dato raro: se ignora el EXIF
            return NORMAL;
        }
    }

    private static int parse(byte[] b) {
        if (b == null || b.length < 4 || (b[0] & 0xFF) != 0xFF || (b[1] & 0xFF) != 0xD8) {
            return NORMAL;
        }
        int pos = 2;
        while (pos + 4 <= b.length) {
            if ((b[pos] & 0xFF) != 0xFF) {
                return NORMAL;
            }
            int marker = b[pos + 1] & 0xFF;
            if (marker == 0xFF) {            // byte de relleno
                pos++;
                continue;
            }
            if (marker == 0xD9 || marker == 0xDA) {   // fin de imagen o inicio de datos: el EXIF va antes
                return NORMAL;
            }
            if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {   // marcadores sin longitud
                pos += 2;
                continue;
            }
            int length = ((b[pos + 2] & 0xFF) << 8) | (b[pos + 3] & 0xFF);
            if (length < 2 || pos + 2 + length > b.length) {
                return NORMAL;
            }
            if (marker == 0xE1 && length >= 2 + 6 + 8 && hasExifHeader(b, pos + 4)) {
                return readTiffOrientation(b, pos + 4 + 6, length - 2 - 6);
            }
            pos += 2 + length;
        }
        return NORMAL;
    }

    /** El segmento EXIF empieza con "Exif" seguido de dos bytes en cero. */
    private static boolean hasExifHeader(byte[] b, int start) {
        return b[start] == 'E' && b[start + 1] == 'x' && b[start + 2] == 'i'
                && b[start + 3] == 'f' && b[start + 4] == 0 && b[start + 5] == 0;
    }

    private static int readTiffOrientation(byte[] b, int start, int len) {
        ByteBuffer t = ByteBuffer.wrap(b, start, len).slice();
        if (t.get(0) == 'I' && t.get(1) == 'I') {
            t.order(ByteOrder.LITTLE_ENDIAN);
        } else if (t.get(0) == 'M' && t.get(1) == 'M') {
            t.order(ByteOrder.BIG_ENDIAN);
        } else {
            return NORMAL;
        }
        if ((t.getShort(2) & 0xFFFF) != 42) {
            return NORMAL;
        }
        long ifdOffset = t.getInt(4) & 0xFFFFFFFFL;
        if (ifdOffset > len - 2L) {
            return NORMAL;
        }
        int ifd = (int) ifdOffset;
        int count = t.getShort(ifd) & 0xFFFF;
        for (int i = 0; i < count; i++) {
            int entry = ifd + 2 + i * 12;
            if (entry + 12 > len) {
                return NORMAL;
            }
            if ((t.getShort(entry) & 0xFFFF) == TAG_ORIENTATION) {
                int type = t.getShort(entry + 2) & 0xFFFF;
                long n = t.getInt(entry + 4) & 0xFFFFFFFFL;
                if (type != TYPE_SHORT || n != 1) {
                    return NORMAL;
                }
                int value = t.getShort(entry + 8) & 0xFFFF;
                return (value >= 1 && value <= 8) ? value : NORMAL;
            }
        }
        return NORMAL;
    }

    /**
     * Devuelve la imagen girada/espejada según la orientación EXIF.
     * Con orientación 1 (o un valor inválido) devuelve la misma imagen sin copiarla.
     */
    public static BufferedImage apply(BufferedImage src, int orientation) {
        int w = src.getWidth();
        int h = src.getHeight();
        // AffineTransform(m00, m10, m01, m11, m02, m12): x' = m00*x + m01*y + m02 ; y' = m10*x + m11*y + m12
        AffineTransform t;
        switch (orientation) {
            case 2 -> t = new AffineTransform(-1, 0, 0, 1, w, 0);    // espejo horizontal
            case 3 -> t = new AffineTransform(-1, 0, 0, -1, w, h);   // giro de 180°
            case 4 -> t = new AffineTransform(1, 0, 0, -1, 0, h);    // espejo vertical
            case 5 -> t = new AffineTransform(0, 1, 1, 0, 0, 0);     // transpuesta
            case 6 -> t = new AffineTransform(0, 1, -1, 0, h, 0);    // 90° en sentido horario
            case 7 -> t = new AffineTransform(0, -1, -1, 0, h, w);   // transversa
            case 8 -> t = new AffineTransform(0, -1, 1, 0, 0, w);    // 90° en sentido antihorario
            default -> {
                return src;
            }
        }
        boolean swapSides = orientation >= 5;
        int type = src.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage dst = new BufferedImage(swapSides ? h : w, swapSides ? w : h, type);
        Graphics2D g = dst.createGraphics();
        try {
            // Vecino más cercano: con giros de 90° y espejos el resultado es exacto, sin suavizado
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(src, t, null);
        } finally {
            g.dispose();
        }
        return dst;
    }
}