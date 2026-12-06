package com.proyecto.vehiculos.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageValidatorTest {

    private final ImageValidator validator = new ImageValidator();

    private static byte[] encode(int width, int height, int type, String format) throws IOException {
        BufferedImage img = new BufferedImage(width, height, type);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertThat(ImageIO.write(img, format, out)).isTrue();
        return out.toByteArray();
    }

    private static byte[] rgb(int width, int height, String format) throws IOException {
        return encode(width, height, BufferedImage.TYPE_INT_RGB, format);
    }

    // ---------- fotos válidas ----------

    @Test
    void aceptaJpegValido() throws IOException {
        ValidatedImage result = validator.validate(rgb(300, 220, "jpg"));

        assertThat(result.format()).isEqualTo(ImageFormat.JPEG);
        assertThat(result.width()).isEqualTo(300);
        assertThat(result.height()).isEqualTo(220);
    }

    @Test
    void aceptaPngValido() throws IOException {
        ValidatedImage result = validator.validate(rgb(400, 250, "png"));

        assertThat(result.format()).isEqualTo(ImageFormat.PNG);
        assertThat(result.width()).isEqualTo(400);
        assertThat(result.height()).isEqualTo(250);
    }

    // ---------- archivo y formato ----------

    @Test
    void rechazaVacioONulo() {
        assertThatThrownBy(() -> validator.validate(null))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("vacío");
        assertThatThrownBy(() -> validator.validate(new byte[0]))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("vacío");
    }

    @Test
    void rechazaArchivoMasGrandeQueElMaximo() {
        byte[] enorme = new byte[ImageValidator.MAX_BYTES + 1];

        assertThatThrownBy(() -> validator.validate(enorme))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("10 MB");
    }

    @Test
    void rechazaUnArchivoQueNoEsImagen() {
        byte[] texto = "esto no es una foto".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> validator.validate(texto))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("Formato no admitido");
    }

    @Test
    void rechazaWebpDeEntrada() {
        byte[] webp = new byte[32];
        System.arraycopy("RIFF".getBytes(StandardCharsets.US_ASCII), 0, webp, 0, 4);
        System.arraycopy("WEBP".getBytes(StandardCharsets.US_ASCII), 0, webp, 8, 4);

        assertThatThrownBy(() -> validator.validate(webp))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("WebP");
    }

    @Test
    void rechazaEncabezadoJpegConContenidoBasura() {
        byte[] falso = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10};

        assertThatThrownBy(() -> validator.validate(falso))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("dañada");
    }

    @Test
    void rechazaPngTruncado() throws IOException {
        byte[] valido = rgb(300, 220, "png");
        byte[] truncado = Arrays.copyOf(valido, 20);

        assertThatThrownBy(() -> validator.validate(truncado))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("dañada");
    }

    // ---------- dimensiones ----------

    @Test
    void rechazaImagenMuyChica() throws IOException {
        assertThatThrownBy(() -> validator.validate(rgb(100, 100, "png")))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("demasiado pequeña");
        // Basta con que un solo lado sea chico
        assertThatThrownBy(() -> validator.validate(rgb(1000, 199, "png")))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("demasiado pequeña");
    }

    @Test
    void rechazaLadoMayorAlMaximo() throws IOException {
        // Imagen binaria (1 bit por píxel): pesa poco aunque sea muy ancha
        byte[] ancha = encode(10_001, 200, BufferedImage.TYPE_BYTE_BINARY, "png");

        assertThatThrownBy(() -> validator.validate(ancha))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("demasiado grande");
    }

    @Test
    void rechazaMasDe40Megapixeles() throws IOException {
        // 6000 x 7000 = 42 MP: cada lado cabe, pero el total no
        byte[] muchosPixeles = encode(6_000, 7_000, BufferedImage.TYPE_BYTE_BINARY, "png");

        assertThatThrownBy(() -> validator.validate(muchosPixeles))
                .isInstanceOf(InvalidImageException.class).hasMessageContaining("demasiado grande");
    }
}