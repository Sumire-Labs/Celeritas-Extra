/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import javax.annotation.Nullable;

/**
 * Arithmetic for chest poses recorded from OpenGL's model-view matrix. A pose is a 3 by 4 matrix in rows that
 * takes the chest model's space, in blocks, to the space of the block it is drawn at.
 */
final class ChestPoses {

    /**
     * Recorded entries are rounded to this grid, a fraction of a pixel, which holds every transform made from
     * whole pixels and quarter turns. It removes the float noise of the camera's matrix.
     */
    private static final double GRID = 4096.0;
    /** Poses closer than this, entry by entry, are the same pose. */
    private static final float SAME = 1.0E-3F;
    /** Entries smaller than this are zero when testing a rotation for quarter turns. */
    private static final float ZERO = 1.0E-4F;

    private ChestPoses() {}

    /**
     * The pose of a model drawn when the model-view matrix was {@code atModel}, for a block entity whose renderer
     * started with {@code atStart} and was given the block's camera-relative position. Matrices are OpenGL's: 16
     * entries in columns.
     *
     * @return the pose, or null when the start matrix has no inverse or the result is not an affine transform
     */
    @Nullable
    static float[] relative(float[] atStart, float[] atModel, double x, double y, double z) {
        double[] inverse = invert(rows(atStart));
        if (inverse == null)
            return null;
        double[] local = multiply(inverse, rows(atModel));
        if (Math.abs(local[12]) > ZERO || Math.abs(local[13]) > ZERO || Math.abs(local[14]) > ZERO
            || Math.abs(local[15] - 1.0) > ZERO)
            return null;
        // The renderer moves to the block's camera-relative position first; take that away.
        local[3] -= x;
        local[7] -= y;
        local[11] -= z;
        float[] pose = new float[12];
        for (int i = 0; i < 12; i++)
            pose[i] = (float) (Math.rint(local[i] * GRID) / GRID);
        return pose;
    }

    /** Whether the pose only scales, mirrors and turns by quarter turns, so the chest stays on the block grid. */
    static boolean isGridAligned(float[] pose) {
        for (int column = 0; column < 3; column++) {
            int found = 0;
            for (int row = 0; row < 3; row++) {
                float entry = Math.abs(pose[row * 4 + column]);
                if (entry > ZERO) {
                    if (entry < 0.25F || entry > 4.0F)
                        return false;
                    found++;
                }
            }
            if (found != 1)
                return false;
        }
        for (int row = 0; row < 3; row++) {
            int found = 0;
            for (int column = 0; column < 3; column++) {
                if (Math.abs(pose[row * 4 + column]) > ZERO)
                    found++;
            }
            if (found != 1)
                return false;
        }
        return true;
    }

    static boolean same(float[] a, float[] b) {
        for (int i = 0; i < 12; i++) {
            if (Math.abs(a[i] - b[i]) > SAME)
                return false;
        }
        return true;
    }

    /** OpenGL's column order to rows. */
    private static double[] rows(float[] columns) {
        double[] rows = new double[16];
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++)
                rows[row * 4 + column] = columns[column * 4 + row];
        }
        return rows;
    }

    private static double[] multiply(double[] a, double[] b) {
        double[] product = new double[16];
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++) {
                double sum = 0.0;
                for (int k = 0; k < 4; k++)
                    sum += a[row * 4 + k] * b[k * 4 + column];
                product[row * 4 + column] = sum;
            }
        }
        return product;
    }

    /** The inverse of a 4 by 4 matrix in rows, by Gauss-Jordan elimination, or null when it has none. */
    @Nullable
    static double[] invert(double[] matrix) {
        double[] a = matrix.clone();
        double[] inverse = new double[16];
        for (int i = 0; i < 4; i++)
            inverse[i * 4 + i] = 1.0;
        for (int column = 0; column < 4; column++) {
            int pivot = column;
            for (int row = column + 1; row < 4; row++) {
                if (Math.abs(a[row * 4 + column]) > Math.abs(a[pivot * 4 + column]))
                    pivot = row;
            }
            if (Math.abs(a[pivot * 4 + column]) < 1.0E-12)
                return null;
            swapRows(a, column, pivot);
            swapRows(inverse, column, pivot);
            double scale = a[column * 4 + column];
            for (int k = 0; k < 4; k++) {
                a[column * 4 + k] /= scale;
                inverse[column * 4 + k] /= scale;
            }
            for (int row = 0; row < 4; row++) {
                if (row == column)
                    continue;
                double factor = a[row * 4 + column];
                if (factor == 0.0)
                    continue;
                for (int k = 0; k < 4; k++) {
                    a[row * 4 + k] -= factor * a[column * 4 + k];
                    inverse[row * 4 + k] -= factor * inverse[column * 4 + k];
                }
            }
        }
        return inverse;
    }

    private static void swapRows(double[] matrix, int a, int b) {
        if (a == b)
            return;
        for (int k = 0; k < 4; k++) {
            double held = matrix[a * 4 + k];
            matrix[a * 4 + k] = matrix[b * 4 + k];
            matrix[b * 4 + k] = held;
        }
    }

}
