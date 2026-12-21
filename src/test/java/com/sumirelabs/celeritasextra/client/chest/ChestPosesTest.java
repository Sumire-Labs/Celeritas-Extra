/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.minecraft.util.EnumFacing;

class ChestPosesTest {

    @Test
    void theRecordedPoseIsTheRendererTransformsUnderTheCamera() {
        // A camera turned and moved, as the world's model-view matrix is.
        double[] camera = multiply(rotationY(Math.toRadians(37.0)), rotationX(Math.toRadians(-21.0)));
        camera[3] = 0.3;
        camera[7] = -1.62;
        camera[11] = 0.45;
        double x = -183.25;
        double y = 12.0;
        double z = 77.5;
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            for (boolean large : new boolean[] {false, true}) {
                float[] pose = ChestGeometry.vanillaPose(facing, large);
                double[] atModel = multiply(multiply(camera, translation(x, y, z)), affine(pose));

                float[] recorded = ChestPoses.relative(columns(camera), columns(atModel), x, y, z);

                assertNotNull(recorded);
                assertArrayEquals(pose, recorded, 1.0E-6F, facing.getName() + (large ? " double" : ""));
                assertTrue(ChestPoses.isGridAligned(recorded));
                assertTrue(ChestPoses.same(pose, recorded));
            }
        }
    }

    @Test
    void floatNoiseInTheMatricesIsRoundedAway() {
        double[] camera = rotationY(Math.toRadians(10.0));
        float[] pose = ChestGeometry.vanillaPose(EnumFacing.WEST, false);
        float[] atModel = columns(multiply(multiply(camera, translation(5.0, 6.0, 7.0)), affine(pose)));
        for (int i = 0; i < atModel.length; i++)
            atModel[i] += (i % 2 == 0 ? 1 : -1) * 2.0E-6F;

        float[] recorded = ChestPoses.relative(columns(camera), atModel, 5.0, 6.0, 7.0);

        assertArrayEquals(pose, recorded, 0.0F);
    }

    @Test
    void onlyQuarterTurnsAndScalesStayOnTheBlockGrid() {
        assertTrue(ChestPoses.isGridAligned(pose(affine(new float[] {1, 0, 0, 0, 0, -1, 0, 1, 0, 0, -1, 1}))));
        assertTrue(ChestPoses.isGridAligned(pose(multiply(scale(1.0, 0.99, 1.0), rotationY(Math.PI / 2.0)))),
            "a slightly squashed chest");
        assertFalse(ChestPoses.isGridAligned(pose(rotationY(Math.toRadians(45.0)))), "turned half way");
        assertFalse(ChestPoses.isGridAligned(pose(scale(1.0, 0.0, 1.0))), "flattened");
        assertFalse(ChestPoses.isGridAligned(pose(scale(8.0, 8.0, 8.0))), "far too large");
    }

    @Test
    void aStartMatrixWithoutInverseOrAProjectedModelGivesNoPose() {
        double[] flat = scale(1.0, 0.0, 1.0);
        assertNull(ChestPoses.relative(columns(flat), columns(identity()), 0.0, 0.0, 0.0));
        double[] projected = identity();
        projected[14] = -1.0;
        assertNull(ChestPoses.relative(columns(identity()), columns(projected), 0.0, 0.0, 0.0));
    }

    @Test
    void posesApartByMoreThanTheToleranceDiffer() {
        float[] pose = ChestGeometry.vanillaPose(EnumFacing.NORTH, false);
        float[] near = pose.clone();
        near[3] += 1.0E-4F;
        float[] far = pose.clone();
        far[3] += 1.0F / 16.0F;
        assertTrue(ChestPoses.same(pose, near));
        assertFalse(ChestPoses.same(pose, far));
    }

    private static double[] identity() {
        double[] m = new double[16];
        m[0] = m[5] = m[10] = m[15] = 1.0;
        return m;
    }

    private static double[] translation(double x, double y, double z) {
        double[] m = identity();
        m[3] = x;
        m[7] = y;
        m[11] = z;
        return m;
    }

    private static double[] scale(double x, double y, double z) {
        double[] m = identity();
        m[0] = x;
        m[5] = y;
        m[10] = z;
        return m;
    }

    private static double[] rotationY(double angle) {
        double[] m = identity();
        m[0] = Math.cos(angle);
        m[2] = Math.sin(angle);
        m[8] = -Math.sin(angle);
        m[10] = Math.cos(angle);
        return m;
    }

    private static double[] rotationX(double angle) {
        double[] m = identity();
        m[5] = Math.cos(angle);
        m[6] = -Math.sin(angle);
        m[9] = Math.sin(angle);
        m[10] = Math.cos(angle);
        return m;
    }

    /** A pose, 3 by 4 in rows, as a 4 by 4 matrix in rows. */
    private static double[] affine(float[] pose) {
        double[] m = identity();
        for (int i = 0; i < 12; i++)
            m[i] = pose[i];
        return m;
    }

    private static float[] pose(double[] rows) {
        float[] pose = new float[12];
        for (int i = 0; i < 12; i++)
            pose[i] = (float) rows[i];
        return pose;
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

    /** Rows to OpenGL's column order, in floats as OpenGL hands them back. */
    private static float[] columns(double[] rows) {
        float[] columns = new float[16];
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++)
                columns[column * 4 + row] = (float) rows[row * 4 + column];
        }
        return columns;
    }

}
