package com.promise.backend.photo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.coobird.thumbnailator.Thumbnails;

public final class PhotoProcessor {
    static final int MAX_EDGE = 2048;
    static final double JPEG_QUALITY = 0.85;

    private static final long MAX_PIXELS = 60_000_000;
    private static final Set<String> SUPPORTED_FORMATS = Set.of("jpeg", "png", "webp");

    public static class UnsupportedPhotoException extends RuntimeException {
        UnsupportedPhotoException(String message) {
            super(message);
        }
    }

    private PhotoProcessor() {}

    public static byte[] toDisplayJpeg(byte[] upload) {
        try {
            int longEdge = checkAndGetLongEdge(upload);
            ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
            Thumbnails.of(new ByteArrayInputStream(upload))
                    .scale(Math.min(1.0, (double) MAX_EDGE / longEdge)) // never enlarge
                    .addFilter(PhotoProcessor::onWhite)
                    .outputFormat("jpg")
                    .outputQuality(JPEG_QUALITY)
                    .toOutputStream(jpeg);
            return jpeg.toByteArray();
        } catch (IOException e) {
            throw new UnsupportedPhotoException(
                    "I couldn't read that photo, it may be damaged. Please try another one.");
        }
    }

    private static int checkAndGetLongEdge(byte[] upload) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            ImageReader reader = readers.hasNext() ? readers.next() : null;
            if (reader == null
                    || !SUPPORTED_FORMATS.contains(reader.getFormatName().toLowerCase(Locale.ROOT))) {
                throw new UnsupportedPhotoException("Please share a JPEG, PNG or WebP photo.");
            }
            try {
                reader.setInput(input);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > MAX_PIXELS) {
                    throw new UnsupportedPhotoException("That photo is too large, please keep it under 60 megapixels.");
                }
                return Math.max(width, height);
            } finally {
                reader.dispose();
            }
        }
    }

    private static BufferedImage onWhite(BufferedImage image) {
        BufferedImage flat = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = flat.createGraphics();
        graphics.drawImage(image, 0, 0, Color.WHITE, null);
        graphics.dispose();
        return flat;
    }
}
