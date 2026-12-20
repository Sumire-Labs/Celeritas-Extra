/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ScreenShotHelper;

/** Screenshot capture, pixel diffs, side-by-side images, and contact sheets. */
final class Shots {

    /** A pixel counts as changed when one channel moves by more than this. */
    private static final int THRESHOLD = 24;

    static final class Diff {

        static final Diff NONE = new Diff(0, 0);

        /** Fraction of changed pixels in the compared area. */
        final double changed;
        /** Largest changed fraction among the 3x3 cells of the compared area. */
        final double maxCell;

        Diff(double changed, double maxCell) {
            this.changed = changed;
            this.maxCell = maxCell;
        }

    }

    private Shots() {}

    /** Reads the last finished frame. Call it between frames, from a client tick. */
    static BufferedImage capture() {
        Minecraft mc = Minecraft.getMinecraft();
        return ScreenShotHelper.createScreenshot(mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }

    static Diff diff(BufferedImage a, BufferedImage b) {
        return diff(a, b, 0, 0, 1, 1);
    }

    /** Compares the region given as fractions of the image size. */
    static Diff diff(BufferedImage a, BufferedImage b, double fx0, double fy0, double fx1, double fy1) {
        if (a == null || b == null) {
            return Diff.NONE;
        }
        int width = Math.min(a.getWidth(), b.getWidth());
        int height = Math.min(a.getHeight(), b.getHeight());
        int x0 = (int) (width * fx0), x1 = (int) (width * fx1);
        int y0 = (int) (height * fy0), y1 = (int) (height * fy1);
        int[] cellChanged = new int[9];
        int[] cellTotal = new int[9];
        long changed = 0;
        for (int y = y0; y < y1; y++) {
            int row = Math.min(2, (y - y0) * 3 / Math.max(1, y1 - y0));
            for (int x = x0; x < x1; x++) {
                int p = a.getRGB(x, y);
                int q = b.getRGB(x, y);
                int delta = Math.max(Math.abs(((p >> 16) & 0xFF) - ((q >> 16) & 0xFF)),
                    Math.max(Math.abs(((p >> 8) & 0xFF) - ((q >> 8) & 0xFF)), Math.abs((p & 0xFF) - (q & 0xFF))));
                int cell = row * 3 + Math.min(2, (x - x0) * 3 / Math.max(1, x1 - x0));
                cellTotal[cell]++;
                if (delta > THRESHOLD) {
                    changed++;
                    cellChanged[cell]++;
                }
            }
        }
        double maxCell = 0;
        for (int i = 0; i < 9; i++) {
            if (cellTotal[i] > 0) {
                maxCell = Math.max(maxCell, cellChanged[i] / (double) cellTotal[i]);
            }
        }
        long total = (long) Math.max(1, x1 - x0) * Math.max(1, y1 - y0);
        return new Diff(changed / (double) total, maxCell);
    }

    /** Average color of a region as 0xRRGGBB. */
    static int average(BufferedImage image, double fx0, double fy0, double fx1, double fy1) {
        int x0 = (int) (image.getWidth() * fx0), x1 = (int) (image.getWidth() * fx1);
        int y0 = (int) (image.getHeight() * fy0), y1 = (int) (image.getHeight() * fy1);
        long r = 0, g = 0, b = 0, n = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int p = image.getRGB(x, y);
                r += (p >> 16) & 0xFF;
                g += (p >> 8) & 0xFF;
                b += p & 0xFF;
                n++;
            }
        }
        n = Math.max(1, n);
        return (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }

    /** Before and after at half size, with a caption. */
    static BufferedImage pair(BufferedImage before, BufferedImage after, String caption) {
        int width = before.getWidth() / 2;
        int height = before.getHeight() / 2;
        BufferedImage out = new BufferedImage(width * 2 + 4, height + 18, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(new Color(40, 40, 40));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.drawImage(before, 0, 18, width, height, null);
        g.drawImage(after, width + 4, 18, width, height, null);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        g.drawString(caption, 4, 13);
        g.dispose();
        return out;
    }

    static void write(BufferedImage image, File file) {
        try {
            ImageIO.write(image, "png", file);
        } catch (IOException exception) {
            SmokeTestMod.LOGGER.warn("Could not write {}", file, exception);
        }
    }

    /** Collects side-by-side images into numbered sheets of {@code COLUMNS x ROWS}. */
    static final class Sheets {

        private static final int COLUMNS = 3;
        private static final int ROWS = 6;
        private static final int CELL_WIDTH = 576;
        private static final int CELL_HEIGHT = 186;

        private final File directory;
        private BufferedImage sheet;
        private int filled;
        private int number;

        Sheets(File directory) {
            this.directory = directory;
        }

        void add(BufferedImage pair) {
            if (sheet == null) {
                sheet = new BufferedImage(CELL_WIDTH * COLUMNS, CELL_HEIGHT * ROWS, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = sheet.createGraphics();
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
                g.dispose();
            }
            int x = filled % COLUMNS * CELL_WIDTH;
            int y = filled / COLUMNS * CELL_HEIGHT;
            Graphics2D g = sheet.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            double scale = Math.min((CELL_WIDTH - 6) / (double) pair.getWidth(),
                (CELL_HEIGHT - 6) / (double) pair.getHeight());
            g.drawImage(pair, x + 3, y + 3, (int) (pair.getWidth() * scale), (int) (pair.getHeight() * scale), null);
            g.dispose();
            if (++filled == COLUMNS * ROWS) {
                flush();
            }
        }

        void flush() {
            if (sheet != null && filled > 0) {
                write(sheet, new File(directory, String.format("sheet-%02d.png", ++number)));
            }
            sheet = null;
            filled = 0;
        }

    }

}
