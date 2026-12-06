package com.proyecto.vehiculos.image;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.springframework.stereotype.Component;

/**
 * Única clase que conoce el formato de salida (WebP).
 * Si hubiera que cambiar a JPEG, se modifica solo este archivo.
 */
@Component
public class ImageEncoder {

    /** Codifica la imagen en WebP con pérdida. quality va de 0.0 a 1.0. */
    public byte[] toWebp(BufferedImage image, float quality) {
        if (quality < 0f || quality > 1f) {
            throw new IllegalArgumentException("La calidad debe estar entre 0 y 1");
        }
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByMIMEType("image/webp");
        if (!writers.hasNext()) {
            throw new ImageProcessingException("No hay un codificador WebP disponible");
        }
        ImageWriter writer = writers.next();
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            // Stream en memoria: nunca se escribe a archivos temporales
            try (ImageOutputStream ios = new MemoryCacheImageOutputStream(out)) {
                writer.setOutput(ios);
                writer.write(null, new IIOImage(image, null, null), lossyParam(writer, quality));
            } // al cerrar, se vuelcan los bytes pendientes en "out"
            return out.toByteArray();
        } catch (IOException | RuntimeException e) {
            throw new ImageProcessingException("No se pudo codificar la imagen", e);
        } finally {
            writer.dispose();
        }
    }

    private static ImageWriteParam lossyParam(ImageWriter writer, float quality) {
        ImageWriteParam param = writer.getDefaultWriteParam();
        if (param.canWriteCompressed()) {
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            String[] types = param.getCompressionTypes();
            if (types != null) {
                for (String type : types) {
                    if ("lossy".equalsIgnoreCase(type)) {
                        param.setCompressionType(type);
                        break;
                    }
                }
            }
            param.setCompressionQuality(quality);
        }
        return param;
    }
}