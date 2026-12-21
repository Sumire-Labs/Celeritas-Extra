/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import com.sumirelabs.celeritasextra.client.chest.ChestGeometry.Cell;
import com.sumirelabs.celeritasextra.client.chest.ChestGeometry.Part;
import com.sumirelabs.celeritasextra.client.chest.ChestGeometry.Quad;
import com.sumirelabs.celeritasextra.client.chest.ChestGeometry.Vertex;

import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelChest;
import net.minecraft.client.model.ModelLargeChest;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.util.EnumFacing;

class ChestGeometryTest {

    private static final float PIXEL = 1.0F / 16.0F;
    private static final float EPSILON = 1.0E-5F;
    private static final Function<ModelBox, TexturedQuad[]> BOX_QUADS = ChestGeometryTest::quadsOf;

    @Test
    void singleChestFillsTheBlockLikeTheRendererWithItsInnerSeamRemoved() {
        List<Quad> quads = ChestGeometry.build(new ModelChest(), EnumFacing.SOUTH, Part.SINGLE, BOX_QUADS);

        // Three boxes of six faces, less the lid's underside and the base's top.
        assertEquals(16, quads.size());
        float[] bounds = bounds(quads);
        assertBounds(bounds, 1 * PIXEL, 0.0F, 1 * PIXEL, 15 * PIXEL, 14 * PIXEL, 16 * PIXEL);
        assertEquals(surface(14, 5, 14) + surface(2, 4, 1) + surface(14, 10, 14) - 2 * 14 * 14,
            totalArea(quads) * 256.0F, 1.0E-2F, "the lid, latch and base, in square pixels");
        for (Quad quad : quads) {
            if (isHorizontal(quad))
                assertFalse(height(quad) > 9 * PIXEL - EPSILON && height(quad) < 10 * PIXEL + EPSILON,
                    "the closed chest hides its inner seam");
        }
    }

    @Test
    void everyLidAndBaseQuadFacesAwayFromTheChestCentre() {
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            EnumFacing.Axis row = facing.getAxis() == EnumFacing.Axis.Z ? EnumFacing.Axis.X : EnumFacing.Axis.Z;
            for (Part part : Part.values()) {
                // The middle of the whole chest; a double chest's middle is the boundary between its halves.
                float[] centre = {0.5F, 7 * PIXEL, 0.5F};
                if (part != Part.SINGLE)
                    centre[row.ordinal()] = part == Part.FIRST ? 1.0F : 0.0F;
                ModelChest model = part == Part.SINGLE ? new ModelChest() : new ModelLargeChest();
                int checked = 0;
                for (Quad quad : ChestGeometry.build(model, facing, part, BOX_QUADS)) {
                    // The latch is small; its back faces into the lid.
                    if (area(quad) <= 16 * PIXEL * PIXEL)
                        continue;
                    int axis = quad.face().getAxis().ordinal();
                    boolean outward = centroid(quad)[axis] > centre[axis];
                    assertEquals(quad.face().getAxisDirection() == EnumFacing.AxisDirection.POSITIVE, outward,
                        facing + " " + part + ": " + quad.face() + " faces out of the chest");
                    checked++;
                }
                assertTrue(checked >= 8, facing + " " + part + ": the lid and base faces were checked");
            }
        }
    }

    @Test
    void theLatchIsOnTheFrontAndCulledByABlockInFront() {
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            List<Quad> quads = ChestGeometry.build(new ModelChest(), facing, Part.SINGLE, BOX_QUADS);
            List<Quad> front = quads.stream().filter(quad -> quad.cullFace() == facing).toList();
            assertEquals(1, front.size(), facing + ": only the latch reaches the front of the block");
            assertEquals(facing, front.get(0).face());
            assertEquals(2 * PIXEL * 4 * PIXEL, area(front.get(0)), EPSILON, facing + ": the latch is 2 by 4 pixels");
            assertEquals(1, quads.stream().filter(quad -> quad.cullFace() == EnumFacing.DOWN).count(),
                facing + ": the bottom is culled by the block below");
        }
    }

    @Test
    void doubleChestHalvesSplitTheRendererGeometryAtTheBlockBoundary() {
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            EnumFacing.Axis axis = facing.getAxis() == EnumFacing.Axis.Z ? EnumFacing.Axis.X : EnumFacing.Axis.Z;
            List<Quad> first = ChestGeometry.build(new ModelLargeChest(), facing, Part.FIRST, BOX_QUADS);
            List<Quad> second = ChestGeometry.build(new ModelLargeChest(), facing, Part.SECOND, BOX_QUADS);

            float[] firstBounds = bounds(first);
            float[] secondBounds = bounds(second);
            int index = axis.ordinal();
            assertEquals(1 * PIXEL, firstBounds[index], EPSILON, facing + ": the first half starts one pixel in");
            assertEquals(1.0F, firstBounds[3 + index], EPSILON, facing + ": the first half reaches the boundary");
            assertEquals(0.0F, secondBounds[index], EPSILON, facing + ": the second half starts at the boundary");
            assertEquals(15 * PIXEL, secondBounds[3 + index], EPSILON, facing + ": the second half ends one pixel in");
            assertEquals(14 * PIXEL, firstBounds[4], EPSILON);
            assertEquals(14 * PIXEL, secondBounds[4], EPSILON);

            // Cutting keeps every surface: the halves add up to the lid, latch and base boxes, less the seam.
            assertEquals(surface(30, 5, 14) + surface(2, 4, 1) + surface(30, 10, 14) - 2 * 30 * 14,
                (totalArea(first) + totalArea(second)) * 256.0F, 1.0E-2F, facing + ": no surface is lost or added");
            for (Quad quad : first)
                assertTrue(area(quad) > EPSILON, facing + ": no empty quad in the first half");
            for (Quad quad : second)
                assertTrue(area(quad) > EPSILON, facing + ": no empty quad in the second half");
        }
    }

    @Test
    void cuttingInterpolatesTextureCoordinatesAlongTheCut() {
        Vertex[] quad = {
            new Vertex(0.5F, 0.0F, 0.0F, 0.0F, 0.0F),
            new Vertex(1.5F, 0.0F, 0.0F, 1.0F, 0.0F),
            new Vertex(1.5F, 1.0F, 0.0F, 1.0F, 1.0F),
            new Vertex(0.5F, 1.0F, 0.0F, 0.0F, 1.0F)};

        Vertex[] lower = ChestGeometry.clip(quad, EnumFacing.Axis.X, 0.0F, 1.0F);
        Vertex[] upper = ChestGeometry.clip(quad, EnumFacing.Axis.X, 1.0F, 2.0F);

        assertEquals(4, lower.length);
        assertEquals(4, upper.length);
        for (Vertex vertex : lower) {
            assertTrue(vertex.x() <= 1.0F + EPSILON);
            assertEquals(vertex.x() - 0.5F, vertex.u(), EPSILON, "u follows x across the cut");
        }
        for (Vertex vertex : upper) {
            assertTrue(vertex.x() >= 1.0F - EPSILON);
            assertEquals(vertex.x() - 0.5F, vertex.u(), EPSILON, "u follows x across the cut");
        }
        assertNull(ChestGeometry.clip(quad, EnumFacing.Axis.X, 2.0F, 3.0F), "nothing is left past the quad");
    }

    @Test
    void textureCoordinatesStayInsideTheChestTexture() {
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            for (Part part : Part.values()) {
                ModelChest model = part == Part.SINGLE ? new ModelChest() : new ModelLargeChest();
                for (Quad quad : ChestGeometry.build(model, facing, part, BOX_QUADS)) {
                    for (Vertex vertex : quad.vertices()) {
                        assertTrue(vertex.u() >= -EPSILON && vertex.u() <= 1.0F + EPSILON);
                        assertTrue(vertex.v() >= -EPSILON && vertex.v() <= 1.0F + EPSILON);
                    }
                }
            }
        }
    }

    @Test
    void theRendererRotationMatchesItsFacingTable() {
        assertEquals(180.0F, ChestGeometry.yaw(EnumFacing.NORTH));
        assertEquals(0.0F, ChestGeometry.yaw(EnumFacing.SOUTH));
        assertEquals(90.0F, ChestGeometry.yaw(EnumFacing.WEST));
        assertEquals(-90.0F, ChestGeometry.yaw(EnumFacing.EAST));
    }

    /** The surface of a box, in square pixels. */
    @Test
    void aRecordedVanillaPoseBuildsTheVanillaChest() {
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            List<Quad> posed = ChestGeometry.posed(new ModelChest(), ChestGeometry.vanillaPose(facing, false),
                BOX_QUADS);
            assertEquals(canonical(ChestGeometry.build(new ModelChest(), facing, Part.SINGLE, BOX_QUADS)),
                canonical(posed), facing.getName());
        }
    }

    @Test
    void cuttingARecordedDoubleChestGivesBothHalves() {
        for (EnumFacing facing : EnumFacing.HORIZONTALS) {
            List<Quad> whole = ChestGeometry.posed(new ModelLargeChest(), ChestGeometry.vanillaPose(facing, true),
                BOX_QUADS);
            Map<Cell, List<Quad>> cells = ChestGeometry.cut(whole);
            assertNotNull(cells, facing.getName());
            Cell second = facing.getAxis() == EnumFacing.Axis.Z ? new Cell(1, 0) : new Cell(0, 1);
            assertEquals(Set.of(Cell.OWN, second), cells.keySet(), facing.getName());
            assertEquals(canonical(ChestGeometry.build(new ModelLargeChest(), facing, Part.FIRST, BOX_QUADS)),
                canonical(cells.get(Cell.OWN)), facing.getName());
            assertEquals(canonical(ChestGeometry.build(new ModelLargeChest(), facing, Part.SECOND, BOX_QUADS)),
                canonical(cells.get(second)), facing.getName());
        }
    }

    @Test
    void aQuadOnABlockBoundaryBelongsToTheBlockBehindIt() {
        Quad east = quad(1.0F, 0.2F, 0.2F, 1.0F, 0.8F, 0.8F);
        Quad west = new Quad(reversed(east.vertices()), EnumFacing.WEST, null);

        Map<Cell, List<Quad>> eastCells = ChestGeometry.cut(List.of(east));
        Map<Cell, List<Quad>> westCells = ChestGeometry.cut(List.of(west));

        assertEquals(Set.of(Cell.OWN), eastCells.keySet());
        assertEquals(EnumFacing.EAST, eastCells.get(Cell.OWN).get(0).face());
        assertEquals(Set.of(new Cell(1, 0)), westCells.keySet());
        assertEquals(0.0F, westCells.get(new Cell(1, 0)).get(0).vertices()[0].x(), EPSILON,
            "moved into the space of the block beside");
    }

    @Test
    void cuttingRefusesQuadsAboveTheBlockOrInADiagonalBlock() {
        assertNull(ChestGeometry.cut(List.of(quad(0.5F, 0.2F, 0.2F, 0.5F, 1.5F, 0.8F))), "above the block");
        assertNull(ChestGeometry.cut(List.of(horizontal(0.5F, 0.5F, 1.5F, 1.5F))), "into the diagonal block");
        assertNotNull(ChestGeometry.cut(List.of(horizontal(0.5F, 0.2F, 1.5F, 0.8F))), "into the block beside");
    }

    /** A quad facing east, from corner (x, y0, z0) to corner (x1, y1, z1). */
    private static Quad quad(float x, float y0, float z0, float x1, float y1, float z1) {
        Vertex[] vertices = {new Vertex(x, y0, z0, 0, 0), new Vertex(x, y1, z0, 0, 1), new Vertex(x1, y1, z1, 1, 1),
            new Vertex(x1, y0, z1, 1, 0)};
        return new Quad(vertices, EnumFacing.EAST, null);
    }

    /** A quad facing up at half height, spanning x and z. */
    private static Quad horizontal(float x0, float z0, float x1, float z1) {
        Vertex[] vertices = {new Vertex(x0, 0.5F, z0, 0, 0), new Vertex(x0, 0.5F, z1, 0, 1),
            new Vertex(x1, 0.5F, z1, 1, 1), new Vertex(x1, 0.5F, z0, 1, 0)};
        return new Quad(vertices, EnumFacing.UP, null);
    }

    private static Vertex[] reversed(Vertex[] vertices) {
        Vertex[] reversed = new Vertex[vertices.length];
        for (int i = 0; i < vertices.length; i++)
            reversed[i] = vertices[vertices.length - 1 - i];
        return reversed;
    }

    /** The quads as sorted text, with corners in a fixed order, to compare quad sets built in different ways. */
    private static List<String> canonical(List<Quad> quads) {
        List<String> lines = new ArrayList<>();
        for (Quad quad : quads) {
            List<String> corners = new ArrayList<>();
            for (Vertex vertex : quad.vertices())
                corners.add(String.format(Locale.ROOT, "(%.4f %.4f %.4f %.4f %.4f)", vertex.x(), vertex.y(),
                    vertex.z(), vertex.u(), vertex.v()));
            Collections.sort(corners);
            lines.add(quad.face() + " " + quad.cullFace() + " " + String.join(" ", corners));
        }
        Collections.sort(lines);
        return lines;
    }

    private static float surface(int width, int height, int depth) {
        return 2.0F * (width * height + width * depth + height * depth);
    }

    private static TexturedQuad[] quadsOf(ModelBox box) {
        try {
            Field field = ModelBox.class.getDeclaredField("quadList");
            field.setAccessible(true);
            return (TexturedQuad[]) field.get(box);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static boolean isHorizontal(Quad quad) {
        float y = quad.vertices()[0].y();
        for (Vertex vertex : quad.vertices()) {
            if (Math.abs(vertex.y() - y) > EPSILON)
                return false;
        }
        return true;
    }

    private static float height(Quad quad) {
        return quad.vertices()[0].y();
    }

    private static float[] centroid(Quad quad) {
        float[] centroid = new float[3];
        for (Vertex vertex : quad.vertices()) {
            centroid[0] += vertex.x() / 4.0F;
            centroid[1] += vertex.y() / 4.0F;
            centroid[2] += vertex.z() / 4.0F;
        }
        return centroid;
    }

    private static float[] bounds(List<Quad> quads) {
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE,
            -Float.MAX_VALUE};
        for (Quad quad : quads) {
            for (Vertex vertex : quad.vertices()) {
                float[] position = {vertex.x(), vertex.y(), vertex.z()};
                for (int axis = 0; axis < 3; axis++) {
                    bounds[axis] = Math.min(bounds[axis], position[axis]);
                    bounds[3 + axis] = Math.max(bounds[3 + axis], position[axis]);
                }
            }
        }
        return bounds;
    }

    private static void assertBounds(float[] bounds, float... expected) {
        for (int i = 0; i < 6; i++)
            assertEquals(expected[i], bounds[i], EPSILON, "bound " + i);
    }

    private static float totalArea(List<Quad> quads) {
        float total = 0.0F;
        for (Quad quad : quads)
            total += area(quad);
        return total;
    }

    /** The area of a planar quad: half the length of its diagonals' cross product. */
    private static float area(Quad quad) {
        Vertex[] v = quad.vertices();
        float ax = v[2].x() - v[0].x();
        float ay = v[2].y() - v[0].y();
        float az = v[2].z() - v[0].z();
        float bx = v[3].x() - v[1].x();
        float by = v[3].y() - v[1].y();
        float bz = v[3].z() - v[1].z();
        float cx = ay * bz - az * by;
        float cy = az * bx - ax * bz;
        float cz = ax * by - ay * bx;
        return (float) Math.sqrt(cx * cx + cy * cy + cz * cz) / 2.0F;
    }

}
