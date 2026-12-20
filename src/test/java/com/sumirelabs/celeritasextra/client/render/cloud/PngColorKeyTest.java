/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.render.cloud;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PngColorKeyTest {

    @Test
    void appliesTheGrayscaleColorKeyOfTheModernCloudTextureFormat() throws IOException {
        // Same layout as the 1.21.6 clouds.png: 1-bit grayscale, black made transparent by tRNS.
        // Pixels: black (empty cell), white (cloud).
        byte[] png = grayscalePng(1, new byte[]{0, 0b0100_0000}, new byte[]{0, 0});

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(PngColorKey.withExplicitAlpha(png)));

        assertEquals(0, image.getRGB(0, 0) >>> 24, "The color-keyed pixel must be transparent");
        assertEquals(0xFFFFFFFF, image.getRGB(1, 0), "Other pixels must stay opaque");
    }

    @Test
    void appliesAnEightBitGrayscaleColorKey() throws IOException {
        byte[] png = grayscalePng(8, new byte[]{0, (byte) 0x80, (byte) 0xFF}, new byte[]{0, (byte) 0x80});

        BufferedImage image = ImageIO.read(new ByteArrayInputStream(PngColorKey.withExplicitAlpha(png)));

        assertEquals(0, image.getRGB(0, 0) >>> 24);
        assertEquals(0xFFFFFFFF, image.getRGB(1, 0));
    }

    @Test
    void leavesPngsWithoutAColorKeyAndOtherDataUnchanged() throws IOException {
        byte[] png = grayscalePng(1, new byte[]{0, 0b0100_0000}, null);
        byte[] notPng = {2};

        assertSame(png, PngColorKey.withExplicitAlpha(png));
        assertSame(notPng, PngColorKey.withExplicitAlpha(notPng));
    }

    /** Builds a 2x1 grayscale PNG from one filtered scanline, with an optional tRNS chunk. */
    private static byte[] grayscalePng(int bitDepth, byte[] scanline, byte[] transparency) throws IOException {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        png.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        DataOutputStream headerData = new DataOutputStream(header);
        headerData.writeInt(2);
        headerData.writeInt(1);
        headerData.writeByte(bitDepth);
        headerData.writeByte(0);
        headerData.writeByte(0);
        headerData.writeByte(0);
        headerData.writeByte(0);
        chunk(png, "IHDR", header.toByteArray());
        if (transparency != null) {
            chunk(png, "tRNS", transparency);
        }
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(compressed)) {
            deflater.write(scanline);
        }
        chunk(png, "IDAT", compressed.toByteArray());
        chunk(png, "IEND", new byte[0]);
        return png.toByteArray();
    }

    private static void chunk(ByteArrayOutputStream png, String type, byte[] data) throws IOException {
        DataOutputStream out = new DataOutputStream(png);
        byte[] typeBytes = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        out.writeInt(data.length);
        out.write(typeBytes);
        out.write(data);
        out.writeInt((int) crc.getValue());
    }

}
