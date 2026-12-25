package com.promise.backend.photo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class PhotoProcessorTest {
    private static final String TINY_WEBP =
            "UklGRjoAAABXRUJQVlA4IC4AAACwAQCdASoIAAQAAUAmJaACdLoABDAAAP7x3I/4DdfFtMv/vYL/3YL/3YL/WwAA";

    @Test
    void shrinksLargePhotosKeepingTheirShape() throws IOException {
        BufferedImage result = process(encode(new BufferedImage(4096, 3072, BufferedImage.TYPE_INT_RGB), "jpg"));
        assertEquals(2048, result.getWidth());
        assertEquals(1536, result.getHeight());
    }

    @Test
    void neverEnlargesSmallPhotos() throws IOException {
        BufferedImage result = process(encode(new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB), "jpg"));
        assertEquals(300, result.getWidth());
        assertEquals(200, result.getHeight());
    }

    @Test
    void turnsPhonePhotosUprightAndDropsMetadata() throws IOException {
        byte[] sideways = withRotatedExif(encode(new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB), "jpg"));
        byte[] output = PhotoProcessor.toDisplayJpeg(sideways);
        BufferedImage result = ImageIO.read(new ByteArrayInputStream(output));
        assertEquals(200, result.getWidth());
        assertEquals(400, result.getHeight());
        assertTrue(contains(sideways, "Exif"));
        assertFalse(contains(output, "Exif"));
    }

    @Test
    void putsTransparentPicturesOnWhite() throws IOException {
        BufferedImage result = process(encode(new BufferedImage(50, 50, BufferedImage.TYPE_INT_ARGB), "png"));
        assertEquals(Color.WHITE, new Color(result.getRGB(25, 25)));
    }

    @Test
    void readsWebp() throws IOException {
        BufferedImage result = process(Base64.getDecoder().decode(TINY_WEBP));
        assertEquals(8, result.getWidth());
        assertEquals(4, result.getHeight());
    }

    @Test
    void rejectsOtherFiles() throws IOException {
        byte[] gif = encode(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "gif");
        assertThrows(PhotoProcessor.UnsupportedPhotoException.class, () -> PhotoProcessor.toDisplayJpeg(gif));
        assertThrows(
                PhotoProcessor.UnsupportedPhotoException.class,
                () -> PhotoProcessor.toDisplayJpeg("not a photo".getBytes(StandardCharsets.UTF_8)));
    }

    private static BufferedImage process(byte[] upload) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(PhotoProcessor.toDisplayJpeg(upload)));
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, format, out));
        return out.toByteArray();
    }

    private static byte[] withRotatedExif(byte[] jpeg) throws IOException {
        byte[] exif = {
            (byte) 0xFF,
            (byte) 0xE1,
            0,
            34,
            'E',
            'x',
            'i',
            'f',
            0,
            0,
            'M',
            'M',
            0,
            42,
            0,
            0,
            0,
            8,
            0,
            1,
            0x01,
            0x12,
            0,
            3,
            0,
            0,
            0,
            1,
            0,
            6,
            0,
            0,
            0,
            0,
            0,
            0
        };
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2);
        out.write(exif);
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }

    private static boolean contains(byte[] bytes, String text) {
        return new String(bytes, StandardCharsets.ISO_8859_1).contains(text);
    }
}
