package com.proyecto.vehiculos.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageProcessorTest {

    private final ImageProcessor processor = new ImageProcessor(new ImageValidator(), new ImageEncoder());

    private static ProcessedVariant variant(ProcessedImage result, ImageVariant which) {
        return result.variants().stream()
                .filter(v -> v.variant() == which)
                .findFirst()
                .orElseThrow();
    }

    private static BufferedImage decode(byte[] webp) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(webp));
    }

    @Test
    void generaTresVariantesConLosTamanosEsperados() throws IOException {
        ProcessedImage result = processor.process(TestImages.jpeg(2400, 1600));

        assertThat(result.width()).isEqualTo(2400);
        assertThat(result.height()).isEqualTo(1600);
        assertThat(result.variants()).hasSize(3);

        ProcessedVariant large = variant(result, ImageVariant.LARGE);
        ProcessedVariant medium = variant(result, ImageVariant.MEDIUM);
        ProcessedVariant thumb = variant(result, ImageVariant.THUMB);
        assertThat(large.width()).isEqualTo(1600);
        assertThat(large.height()).isEqualTo(1067);
        assertThat(medium.width()).isEqualTo(900);
        assertThat(medium.height()).isEqualTo(600);
        assertThat(thumb.width()).isEqualTo(400);
        assertThat(thumb.height()).isEqualTo(267);

        // Cada variante es un WebP real y sus dimensiones coinciden con lo informado
        for (ProcessedVariant v : result.variants()) {
            assertThat(new String(v.data(), 8, 4, StandardCharsets.US_ASCII)).isEqualTo("WEBP");
            BufferedImage img = decode(v.data());
            assertThat(img.getWidth()).isEqualTo(v.width());
            assertThat(img.getHeight()).isEqualTo(v.height());
        }
    }

    @Test
    void nuncaAgrandaUnaFotoChica() throws IOException {
        ProcessedImage result = processor.process(TestImages.png(500, 300));

        assertThat(variant(result, ImageVariant.LARGE).width()).isEqualTo(500);
        assertThat(variant(result, ImageVariant.LARGE).height()).isEqualTo(300);
        assertThat(variant(result, ImageVariant.MEDIUM).width()).isEqualTo(500);
        assertThat(variant(result, ImageVariant.THUMB).width()).isEqualTo(400);
        assertThat(variant(result, ImageVariant.THUMB).height()).isEqualTo(240);
    }

    @Test
    void aplicaLaOrientacionExif() throws IOException {
        // 600 x 400 con orientación 6 (girar 90°): debe quedar vertical, 400 x 600
        byte[] jpeg = TestImages.withExifOrientation(TestImages.jpeg(600, 400), 6);

        ProcessedImage result = processor.process(jpeg);

        assertThat(result.width()).isEqualTo(400);
        assertThat(result.height()).isEqualTo(600);
        assertThat(variant(result, ImageVariant.LARGE).width()).isEqualTo(400);
        assertThat(variant(result, ImageVariant.LARGE).height()).isEqualTo(600);
    }

    @Test
    void aplanaLaTransparenciaSobreBlanco() throws IOException {
        // PNG 100 % transparente
        byte[] png = TestImages.encode(new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB), "png");

        ProcessedImage result = processor.process(png);

        BufferedImage img = decode(variant(result, ImageVariant.LARGE).data());
        int rgb = img.getRGB(200, 150);
        assertThat((rgb >> 16) & 0xFF).isGreaterThan(240);
        assertThat((rgb >> 8) & 0xFF).isGreaterThan(240);
        assertThat(rgb & 0xFF).isGreaterThan(240);
    }

    @Test
    void lasVariantesNoConservanMetadatos() throws IOException {
        byte[] conExif = TestImages.withExifOrientation(TestImages.jpeg(600, 400), 6);

        ProcessedImage result = processor.process(conExif);

        for (ProcessedVariant v : result.variants()) {
            String texto = new String(v.data(), StandardCharsets.ISO_8859_1);
            assertThat(texto).doesNotContain("Exif").doesNotContain("EXIF");
        }
    }

    @Test
    void rechazaUnArchivoQueNoEsImagen() {
        byte[] texto = "no soy una foto".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> processor.process(texto)).isInstanceOf(InvalidImageException.class);
    }

    @Test
    void rechazaUnPngCortadoAMitad() throws IOException {
        byte[] completo = TestImages.encode(TestImages.noise(300, 300, 7L), "png");
        byte[] cortado = Arrays.copyOf(completo, completo.length / 2);

        assertThatThrownBy(() -> processor.process(cortado))
                .isInstanceOf(InvalidImageException.class)
                .hasMessageContaining("dañada");
    }
}