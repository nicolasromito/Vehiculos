package com.proyecto.vehiculos.image;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ImageOrientationTest {

    private static final int[] COLORS = {0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0x00FFFF, 0xFF00FF};
    private static final String LETTERS = "ABCDEF";

    /** JPEG mínimo: solo SOI + segmento EXIF con la orientación indicada + EOI. */
    private static byte[] jpegWithOrientation(int orientation, boolean littleEndian) {
        ByteBuffer tiff = ByteBuffer.allocate(8 + 2 + 12 + 4);
        tiff.order(littleEndian ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        byte endianMark = (byte) (littleEndian ? 'I' : 'M');
        tiff.put(endianMark).put(endianMark);
        tiff.putShort((short) 42);
        tiff.putInt(8);                      // desplazamiento del primer directorio
        tiff.putShort((short) 1);            // una sola entrada
        tiff.putShort((short) 0x0112);       // etiqueta de orientación
        tiff.putShort((short) 3);            // tipo SHORT
        tiff.putInt(1);                      // cantidad de valores
        tiff.putShort((short) orientation);  // valor
        tiff.putShort((short) 0);            // relleno del campo de 4 bytes
        tiff.putInt(0);                      // sin siguiente directorio
        byte[] tiffBytes = tiff.array();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0xFF);
        out.write(0xD8);
        out.write(0xFF);
        out.write(0xE1);
        int length = 2 + 6 + tiffBytes.length;
        out.write(length >> 8);
        out.write(length & 0xFF);
        out.writeBytes("Exif\0\0".getBytes(StandardCharsets.US_ASCII));
        out.writeBytes(tiffBytes);
        out.write(0xFF);
        out.write(0xD9);
        return out.toByteArray();
    }

    // ---------- lectura de la orientación ----------

    @Test
    void leeOrientacionEnLittleEndian() {
        assertThat(ImageOrientation.readExifOrientation(jpegWithOrientation(6, true))).isEqualTo(6);
    }

    @Test
    void leeOrientacionEnBigEndian() {
        assertThat(ImageOrientation.readExifOrientation(jpegWithOrientation(3, false))).isEqualTo(3);
    }

    @Test
    void leeLosOchoValoresValidos() {
        for (int o = 1; o <= 8; o++) {
            assertThat(ImageOrientation.readExifOrientation(jpegWithOrientation(o, true))).isEqualTo(o);
        }
    }

    @Test
    void valorFueraDeRangoSeTomaComoNormal() {
        assertThat(ImageOrientation.readExifOrientation(jpegWithOrientation(9, true))).isEqualTo(1);
        assertThat(ImageOrientation.readExifOrientation(jpegWithOrientation(0, true))).isEqualTo(1);
    }

    @Test
    void jpegSinExifEsNormal() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(50, 50, BufferedImage.TYPE_INT_RGB), "jpg", out);

        assertThat(ImageOrientation.readExifOrientation(out.toByteArray())).isEqualTo(1);
    }

    @Test
    void entradasRarasNuncaFallanYDanNormal() {
        assertThat(ImageOrientation.readExifOrientation(null)).isEqualTo(1);
        assertThat(ImageOrientation.readExifOrientation(new byte[0])).isEqualTo(1);
        assertThat(ImageOrientation.readExifOrientation("no soy un jpeg".getBytes(StandardCharsets.UTF_8)))
                .isEqualTo(1);
        // PNG: no se lee EXIF
        assertThat(ImageOrientation.readExifOrientation(
                new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A})).isEqualTo(1);
    }

    @Test
    void exifTruncadoDaNormal() {
        byte[] valido = jpegWithOrientation(6, true);

        assertThat(ImageOrientation.readExifOrientation(Arrays.copyOf(valido, 20))).isEqualTo(1);
    }

    @Test
    void longitudDeSegmentoMentirosaDaNormal() {
        byte[] mentiroso = jpegWithOrientation(6, true);
        mentiroso[4] = (byte) 0xFF;   // longitud del segmento = 0xFFFF, mucho más que el archivo
        mentiroso[5] = (byte) 0xFF;

        assertThat(ImageOrientation.readExifOrientation(mentiroso)).isEqualTo(1);
    }

    @Test
    void desplazamientoDeDirectorioFueraDeRangoDaNormal() {
        byte[] malo = jpegWithOrientation(6, true);
        // Bytes 4-7 del TIFF (después de 'II' y 42): desplazamiento = 0x7FFFFFFF
        int tiffStart = 2 + 2 + 2 + 6;
        malo[tiffStart + 4] = (byte) 0xFF;
        malo[tiffStart + 5] = (byte) 0xFF;
        malo[tiffStart + 6] = (byte) 0xFF;
        malo[tiffStart + 7] = (byte) 0x7F;

        assertThat(ImageOrientation.readExifOrientation(malo)).isEqualTo(1);
    }

    // ---------- aplicación de la orientación ----------

    /** Imagen de 3 x 2:  A B C / D E F, cada letra con un color distinto. */
    private static BufferedImage original() {
        BufferedImage img = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 6; i++) {
            img.setRGB(i % 3, i / 3, COLORS[i]);
        }
        return img;
    }

    private static String[] rows(BufferedImage img) {
        String[] rows = new String[img.getHeight()];
        for (int y = 0; y < img.getHeight(); y++) {
            StringBuilder sb = new StringBuilder();
            for (int x = 0; x < img.getWidth(); x++) {
                int rgb = img.getRGB(x, y) & 0xFFFFFF;
                for (int i = 0; i < COLORS.length; i++) {
                    if (COLORS[i] == rgb) {
                        sb.append(LETTERS.charAt(i));
                    }
                }
            }
            rows[y] = sb.toString();
        }
        return rows;
    }

    @ParameterizedTest
    @CsvSource({
            "1, ABC|DEF",
            "2, CBA|FED",
            "3, FED|CBA",
            "4, DEF|ABC",
            "5, AD|BE|CF",
            "6, DA|EB|FC",
            "7, FC|EB|DA",
            "8, CF|BE|AD"
    })
    void aplicaCadaOrientacionCorrectamente(int orientation, String expected) {
        BufferedImage result = ImageOrientation.apply(original(), orientation);

        assertThat(rows(result)).containsExactly(expected.split("\\|"));
    }

    @Test
    void orientacionNormalOInvalidaDevuelveLaMismaImagen() {
        BufferedImage img = original();

        assertThat(ImageOrientation.apply(img, 1)).isSameAs(img);
        assertThat(ImageOrientation.apply(img, 0)).isSameAs(img);
        assertThat(ImageOrientation.apply(img, 9)).isSameAs(img);
    }

    @Test
    void conservaTransparenciaEnImagenesConAlfa() {
        BufferedImage img = new BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB);

        BufferedImage result = ImageOrientation.apply(img, 6);

        assertThat(result.getColorModel().hasAlpha()).isTrue();
        assertThat(result.getWidth()).isEqualTo(2);
        assertThat(result.getHeight()).isEqualTo(4);
    }
}