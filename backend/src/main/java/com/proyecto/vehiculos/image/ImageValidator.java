package com.proyecto.vehiculos.image;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;
import javax.imageio.stream.MemoryCacheImageInputStream;
/**
 * Valida una foto subida SIN decodificar sus píxeles:
 * formato real por los primeros bytes, tamaño del archivo y dimensiones del encabezado.
 *
 * Nunca usa el nombre ni el Content-Type que declara el cliente: solo recibe los bytes.
 */
@Component
public class ImageValidator {

    public static final int MAX_BYTES = 10 * 1024 * 1024;   // 10 MB por foto
    static final int MIN_SIDE = 200;                        // px, ancho y alto mínimos
    static final int MAX_SIDE = 10_000;                     // px por lado
    static final long MAX_PIXELS = 40_000_000L;             // 40 megapíxeles

    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC =
            {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    public ValidatedImage validate(byte[] content) {
        if (content == null || content.length == 0) {
            throw new InvalidImageException("El archivo está vacío");
        }
        if (content.length > MAX_BYTES) {
            throw new InvalidImageException("La foto supera el máximo de 10 MB");
        }

        ImageFormat format = detectFormat(content);
        int[] size = readDimensions(content, format);
        int width = size[0];
        int height = size[1];

        if (width < MIN_SIDE || height < MIN_SIDE) {
            throw new InvalidImageException(
                    "La imagen es demasiado pequeña (mínimo " + MIN_SIDE + " px de ancho y de alto)");
        }
        if (width > MAX_SIDE || height > MAX_SIDE || (long) width * height > MAX_PIXELS) {
            throw new InvalidImageException(
                    "La imagen es demasiado grande (máximo 10000 px por lado y 40 megapíxeles)");
        }
        return new ValidatedImage(format, width, height);
    }

    private static ImageFormat detectFormat(byte[] bytes) {
        if (startsWith(bytes, JPEG_MAGIC)) {
            return ImageFormat.JPEG;
        }
        if (startsWith(bytes, PNG_MAGIC)) {
            return ImageFormat.PNG;
        }
        if (isWebp(bytes)) {
            // Decisión de seguridad: no se acepta WebP de entrada para que el
            // decodificador nativo nunca procese un archivo ajeno.
            throw new InvalidImageException("El formato WebP no se admite. Subí la foto en JPEG o PNG");
        }
        throw new InvalidImageException("Formato no admitido. Subí la foto en JPEG o PNG");
    }

    /** Lee ancho y alto del encabezado, sin decodificar los píxeles. */
    private static int[] readDimensions(byte[] content, ImageFormat format) {
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(format.readerName());
            if (in == null || !readers.hasNext()) {
                throw new InvalidImageException("La imagen está dañada o no se puede leer");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                return new int[] {reader.getWidth(0), reader.getHeight(0)};
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof InvalidImageException invalid) {
                throw invalid;
            }
            throw new InvalidImageException("La imagen está dañada o no se puede leer", e);
        }
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    /** WebP es un contenedor RIFF: "RIFF" en los bytes 0-3 y "WEBP" en los 8-11. */
    private static boolean isWebp(byte[] bytes) {
        return bytes.length >= 12
                && "RIFF".equals(new String(bytes, 0, 4, StandardCharsets.US_ASCII))
                && "WEBP".equals(new String(bytes, 8, 4, StandardCharsets.US_ASCII));
    }
}