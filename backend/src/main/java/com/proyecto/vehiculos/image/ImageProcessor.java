package com.proyecto.vehiculos.image;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Component;

/**
 * Convierte una foto subida en sus variantes WebP.
 *
 * validar -> decodificar -> aplanar a RGB -> orientar -> reducir -> codificar.
 *
 * Como las variantes salen de píxeles re-codificados, no arrastran EXIF (ubicación
 * GPS incluida) ni contenido oculto del archivo original.
 */
@Component
public class ImageProcessor {

    static final float WEBP_QUALITY = 0.80f;
    private static final String DAMAGED =
            "La imagen está dañada o usa un formato interno no soportado";

    private final ImageValidator validator;
    private final ImageEncoder encoder;

    public ImageProcessor(ImageValidator validator, ImageEncoder encoder) {
        this.validator = validator;
        this.encoder = encoder;
    }

    /**
     * @throws InvalidImageException    si la foto no es aceptable (mensaje apto para el usuario)
     * @throws ImageProcessingException si falla algo interno al codificar
     */
    public ProcessedImage process(byte[] content) {
        ValidatedImage info = validator.validate(content);

        BufferedImage rgb = toRgb(decode(content, info));
        int orientation = info.format() == ImageFormat.JPEG
                ? ImageOrientation.readExifOrientation(content)
                : ImageOrientation.NORMAL;
        BufferedImage oriented = ImageOrientation.apply(rgb, orientation);

        List<ProcessedVariant> variants = new ArrayList<>();
        BufferedImage source = oriented;
        for (ImageVariant variant : ImageVariant.values()) {   // de mayor a menor
            BufferedImage scaled = resizeToFit(source, variant.maxSide());
            byte[] webp = encoder.toWebp(scaled, WEBP_QUALITY);
            variants.add(new ProcessedVariant(variant, webp, scaled.getWidth(), scaled.getHeight()));
            source = scaled;   // la siguiente variante sale de esta, más chica
        }
        return new ProcessedImage(oriented.getWidth(), oriented.getHeight(), List.copyOf(variants));
    }

    private static BufferedImage decode(byte[] content, ValidatedImage info) {
        // Sin try-with-resources: ImageIO.read puede cerrar el stream por su cuenta
        MemoryCacheImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(content));
        try {
            BufferedImage image = ImageIO.read(in);
            // Si lo decodificado no coincide con lo que declaraba el encabezado, algo no cuadra
            if (image == null
                    || image.getWidth() != info.width()
                    || image.getHeight() != info.height()) {
                throw new InvalidImageException(DAMAGED);
            }
            return image;
        } catch (IOException | RuntimeException e) {
            if (e instanceof InvalidImageException invalid) {
                throw invalid;
            }
            throw new InvalidImageException(DAMAGED, e);
        } finally {
            closeQuietly(in);
        }
    }

    /** Cierra el stream sin fallar si ya estaba cerrado. Es memoria pura: no libera recursos externos. */
    private static void closeQuietly(ImageInputStream in) {
        try {
            in.close();
        } catch (IOException ignored) {
            // ya cerrado por ImageIO
        }
    }

    /** Pasa a RGB sin transparencia: lo transparente se pinta sobre blanco. */
    private static BufferedImage toRgb(BufferedImage src) {
        if (src.getType() == BufferedImage.TYPE_INT_RGB) {
            return src;
        }
        BufferedImage rgb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(src, 0, 0, null);
        } finally {
            g.dispose();
        }
        return rgb;
    }

    /**
     * Reduce la imagen para que su lado mayor no supere maxSide. Nunca la agranda:
     * si ya cabe, devuelve la misma. Reduce a la mitad por pasos mientras falte más
     * del doble, porque un solo salto grande deja bordes dentados.
     */
    static BufferedImage resizeToFit(BufferedImage src, int maxSide) {
        int w = src.getWidth();
        int h = src.getHeight();
        int longSide = Math.max(w, h);
        if (longSide <= maxSide) {
            return src;
        }
        double scale = (double) maxSide / longSide;
        int targetW = Math.max(1, (int) Math.round(w * scale));
        int targetH = Math.max(1, (int) Math.round(h * scale));

        BufferedImage current = src;
        while (current.getWidth() / 2 >= targetW && current.getHeight() / 2 >= targetH) {
            current = scale(current, current.getWidth() / 2, current.getHeight() / 2);
        }
        return scale(current, targetW, targetH);
    }

    private static BufferedImage scale(BufferedImage src, int width, int height) {
        BufferedImage dst = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = dst.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(src, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return dst;
    }
}