/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.render.cloud;

import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import javax.imageio.ImageIO;

/**
 * Turns the tRNS color key of a grayscale or truecolor PNG into a real alpha channel.
 * <p>
 * The Minecraft 1.21.6 cloud texture is a 1-bit grayscale PNG whose empty cells are transparent only through
 * its tRNS chunk. Java 8's ImageIO ignores that chunk for non-palette images (JDK-6788458, fixed in Java 11),
 * so on Forge every empty cell would load as an opaque black cloud.
 */
final class PngColorKey {

    private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final int GRAYSCALE = 0;
    private static final int TRUECOLOR = 2;

    private PngColorKey() {}

    /**
     * Returns an RGBA PNG with the color key applied, or the input itself when there is nothing to apply or
     * the running ImageIO already applies it.
     */
    static byte[] withExplicitAlpha(byte[] png) throws IOException {
        int[] key = colorKey(png);
        if (key == null) {
            return png;
        }
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        if (image == null) {
            throw new IOException("Unreadable PNG");
        }
        Raster raster = image.getRaster();
        if (image.getColorModel().hasAlpha() || raster.getNumBands() != key.length) {
            return png;
        }
        BufferedImage result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int[] sample = new int[key.length];
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                raster.getPixel(x, y, sample);
                result.setRGB(x, y, Arrays.equals(sample, key) ? 0 : image.getRGB(x, y) | 0xFF000000);
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(png.length * 4);
        ImageIO.write(result, "png", out);
        return out.toByteArray();
    }

    /** Returns the tRNS samples of a grayscale or truecolor PNG, or {@code null} when it has none. */
    private static int[] colorKey(byte[] png) {
        if (png.length < 33 || !Arrays.equals(Arrays.copyOf(png, SIGNATURE.length), SIGNATURE)) {
            return null;
        }
        int colorType = png[25] & 0xFF;
        int bands = colorType == GRAYSCALE ? 1 : colorType == TRUECOLOR ? 3 : 0;
        if (bands == 0) {
            return null;
        }
        ByteBuffer buffer = ByteBuffer.wrap(png);
        int offset = SIGNATURE.length;
        while (offset + 8 <= png.length) {
            int length = buffer.getInt(offset);
            String type = new String(png, offset + 4, 4, StandardCharsets.US_ASCII);
            int data = offset + 8;
            // tRNS must come before the image data.
            if (length < 0 || data + length > png.length || type.equals("IDAT") || type.equals("IEND")) {
                return null;
            }
            if (type.equals("tRNS")) {
                if (length != bands * 2) {
                    return null;
                }
                int[] key = new int[bands];
                for (int i = 0; i < bands; i++) {
                    key[i] = buffer.getShort(data + i * 2) & 0xFFFF;
                }
                return key;
            }
            offset = data + length + 4;
        }
        return null;
    }

}
