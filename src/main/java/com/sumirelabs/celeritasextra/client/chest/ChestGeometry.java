/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import javax.annotation.Nullable;

import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelChest;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.model.PositionTextureVertex;
import net.minecraft.client.model.TexturedQuad;
import net.minecraft.util.EnumFacing;

/**
 * The closed chest as its block entity renderer draws it, as quads in block space.
 * <p>
 * The quads come from the renderer's own model, posed with the renderer's transforms, so they match the
 * animated chest exactly. A double chest is cut at the block boundary, so each half is lit and culled as
 * its own block. A modded chest renderer's transforms are recorded rather than known, and come in as a matrix.
 */
public final class ChestGeometry {

    /** Which block of a chest the quads are for. */
    public enum Part {
        /** A single chest. */
        SINGLE,
        /** The half of a double chest at the lower X or Z, which the renderer draws the whole chest from. */
        FIRST,
        /** The half of a double chest at the higher X or Z. */
        SECOND
    }

    /** A block beside the chest's own, as an offset along X and Z. */
    public record Cell(int dx, int dz) {

        public static final Cell OWN = new Cell(0, 0);

    }

    /** A corner, with texture coordinates in [0, 1] of the chest texture. */
    public record Vertex(float x, float y, float z, float u, float v) {}

    /**
     * A quad facing {@code face}. {@code cullFace} is set when the quad lies on that side of the block, where
     * a neighbour can hide it.
     */
    public record Quad(Vertex[] vertices, EnumFacing face, @Nullable EnumFacing cullFace) {}

    private static final float PIXEL = 1.0F / 16.0F;
    private static final float EPSILON = 1.0E-4F;

    private ChestGeometry() {}

    /**
     * Builds the quads of a closed vanilla chest.
     *
     * @param model    a single chest model for {@link Part#SINGLE}, otherwise a double one
     * @param facing   the horizontal direction the chest faces
     * @param part     the block to build
     * @param boxQuads the quads of a model box
     */
    public static List<Quad> build(ModelChest model, EnumFacing facing, Part part,
        Function<ModelBox, TexturedQuad[]> boxQuads) {
        List<Quad> quads = posed(model, vanillaPose(facing, part != Part.SINGLE), boxQuads);
        if (part == Part.SINGLE)
            return quads;

        // A double chest runs across the direction it faces, from the first half towards the second.
        EnumFacing.Axis axis = facing.getAxis() == EnumFacing.Axis.Z ? EnumFacing.Axis.X : EnumFacing.Axis.Z;
        float start = part == Part.FIRST ? 0.0F : 1.0F;
        List<Quad> half = new ArrayList<>(quads.size());
        for (Quad quad : quads) {
            Vertex[] clipped = clip(quad.vertices(), axis, start, start + 1.0F);
            if (clipped != null)
                half.add(quad(shift(clipped, axis, -start)));
        }
        return half;
    }

    /**
     * The transforms the vanilla chest renderer applies at the block's origin before it draws the model, as a
     * 3 by 4 matrix in rows.
     *
     * @param large whether the renderer draws a double chest from this block
     */
    static float[] vanillaPose(EnumFacing facing, boolean large) {
        if (facing.getAxis() == EnumFacing.Axis.Y)
            throw new IllegalArgumentException("A chest faces a horizontal direction, not " + facing);
        Pose pose = new Pose().translate(0.0F, 1.0F, 1.0F).scale(1.0F, -1.0F, -1.0F).translate(0.5F, 0.5F, 0.5F);
        if (large) {
            if (facing == EnumFacing.NORTH)
                pose.translate(1.0F, 0.0F, 0.0F);
            else if (facing == EnumFacing.EAST)
                pose.translate(0.0F, 0.0F, -1.0F);
        }
        return pose.rotate(yaw(facing), 0.0F, 1.0F, 0.0F).translate(-0.5F, -0.5F, -0.5F).matrix();
    }

    /**
     * Builds the quads of a closed chest model drawn with the transforms in {@code pose}, a 3 by 4 matrix in rows
     * from the model's space, in blocks, to the space of the block the renderer draws at.
     */
    public static List<Quad> posed(ModelChest model, float[] pose, Function<ModelBox, TexturedQuad[]> boxQuads) {
        if (pose.length != 12)
            throw new IllegalArgumentException("A pose has 12 entries, not " + pose.length);
        Pose root = new Pose(pose.clone());
        List<Quad> quads = new ArrayList<>();
        addPart(quads, model.chestLid, root, Seam.LID, boxQuads);
        addPart(quads, model.chestKnob, root, Seam.NONE, boxQuads);
        addPart(quads, model.chestBelow, root, Seam.BASE, boxQuads);
        return quads;
    }

    /**
     * Cuts quads in the space of a chest's own block into the blocks they fall in: the chest's own and the four
     * beside it along X and Z, each in that block's space.
     *
     * @return the quads of each block, or null when a quad reaches above or below the block or into a block
     *         diagonally beside it
     */
    @Nullable
    public static Map<Cell, List<Quad>> cut(List<Quad> quads) {
        Map<Cell, List<Quad>> cells = new LinkedHashMap<>();
        try {
            for (Quad quad : quads) {
                float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
                float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
                for (Vertex vertex : quad.vertices()) {
                    float[] position = {vertex.x(), vertex.y(), vertex.z()};
                    for (int axis = 0; axis < 3; axis++) {
                        min[axis] = Math.min(min[axis], position[axis]);
                        max[axis] = Math.max(max[axis], position[axis]);
                    }
                }
                if (min[1] < -EPSILON || max[1] > 1.0F + EPSILON)
                    return null;
                int[] xs = cellRange(min[0], max[0], quad.face(), EnumFacing.Axis.X);
                int[] zs = cellRange(min[2], max[2], quad.face(), EnumFacing.Axis.Z);
                for (int dx = xs[0]; dx <= xs[1]; dx++) {
                    for (int dz = zs[0]; dz <= zs[1]; dz++) {
                        Vertex[] piece = clip(quad.vertices(), EnumFacing.Axis.X, dx, dx + 1.0F);
                        if (piece != null)
                            piece = clip(piece, EnumFacing.Axis.Z, dz, dz + 1.0F);
                        if (piece == null)
                            continue;
                        if (Math.abs(dx) + Math.abs(dz) > 1)
                            return null;
                        piece = shift(shift(piece, EnumFacing.Axis.X, -dx), EnumFacing.Axis.Z, -dz);
                        cells.computeIfAbsent(new Cell(dx, dz), cell -> new ArrayList<>()).add(quad(piece));
                    }
                }
            }
        } catch (IllegalStateException e) {
            // A quad that is not aligned with the block grid can clip into more than four corners.
            return null;
        }
        return cells;
    }

    /** The blocks a quad spans on an axis. A quad lying on a block boundary belongs to the block behind it. */
    private static int[] cellRange(float min, float max, EnumFacing face, EnumFacing.Axis axis) {
        if (max - min > EPSILON)
            return new int[] {(int) Math.floor(min + EPSILON), (int) Math.ceil(max - EPSILON) - 1};
        float boundary = Math.round(min);
        int cell;
        if (Math.abs(min - boundary) <= EPSILON && face.getAxis() == axis)
            cell = (int) boundary - (face.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? 1 : 0);
        else
            cell = (int) Math.floor(min);
        return new int[] {cell, cell};
    }

    /** The renderer's rotation, in degrees, for a chest facing {@code facing}. */
    static float yaw(EnumFacing facing) {
        return switch (facing) {
            case NORTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };
    }

    /**
     * The face where the lid and the base meet, which a closed chest hides. The model's Y axis points down, so the
     * lid's underside is its box's greatest Y and the base's top its box's least.
     */
    private enum Seam {

        NONE,
        LID,
        BASE;

        float height(TexturedQuad[] quads) {
            float height = this == LID ? -Float.MAX_VALUE : Float.MAX_VALUE;
            for (TexturedQuad quad : quads) {
                for (PositionTextureVertex corner : quad.vertexPositions) {
                    float y = (float) corner.vector3D.y;
                    height = this == LID ? Math.max(height, y) : Math.min(height, y);
                }
            }
            return height;
        }

    }

    private static void addPart(List<Quad> out, ModelRenderer part, Pose parent, Seam seam,
        Function<ModelBox, TexturedQuad[]> boxQuads) {
        if (part.isHidden || !part.showModel)
            return;
        // ModelRenderer#render: the offset, the rotation point, then rotations about Z, Y and X.
        Pose pose = parent.copy().translate(part.offsetX, part.offsetY, part.offsetZ)
            .translate(part.rotationPointX * PIXEL, part.rotationPointY * PIXEL, part.rotationPointZ * PIXEL);
        if (part.rotateAngleZ != 0.0F)
            pose.rotate((float) Math.toDegrees(part.rotateAngleZ), 0.0F, 0.0F, 1.0F);
        if (part.rotateAngleY != 0.0F)
            pose.rotate((float) Math.toDegrees(part.rotateAngleY), 0.0F, 1.0F, 0.0F);
        if (part.rotateAngleX != 0.0F)
            pose.rotate((float) Math.toDegrees(part.rotateAngleX), 1.0F, 0.0F, 0.0F);
        for (ModelBox box : part.cubeList) {
            TexturedQuad[] sources = boxQuads.apply(box);
            float seamHeight = seam == Seam.NONE ? Float.NaN : seam.height(sources);
            for (TexturedQuad source : sources) {
                if (seam != Seam.NONE && isAtHeight(source, seamHeight))
                    continue;
                Vertex[] vertices = new Vertex[4];
                for (int i = 0; i < 4; i++) {
                    PositionTextureVertex corner = source.vertexPositions[i];
                    float[] position = pose.apply((float) corner.vector3D.x * PIXEL,
                        (float) corner.vector3D.y * PIXEL, (float) corner.vector3D.z * PIXEL);
                    vertices[i] = new Vertex(position[0], position[1], position[2], corner.texturePositionX,
                        corner.texturePositionY);
                }
                out.add(quad(vertices));
            }
        }
        if (part.childModels != null) {
            for (ModelRenderer child : part.childModels)
                addPart(out, child, pose, Seam.NONE, boxQuads);
        }
    }

    /** Whether every corner of the model quad is at {@code height} on the model's Y axis. */
    private static boolean isAtHeight(TexturedQuad quad, float height) {
        for (PositionTextureVertex corner : quad.vertexPositions) {
            if (Math.abs((float) corner.vector3D.y - height) > EPSILON)
                return false;
        }
        return true;
    }

    private static Quad quad(Vertex[] vertices) {
        // The diagonals' cross product points out of the front of a counter-clockwise quad.
        float ax = vertices[2].x() - vertices[0].x();
        float ay = vertices[2].y() - vertices[0].y();
        float az = vertices[2].z() - vertices[0].z();
        float bx = vertices[3].x() - vertices[1].x();
        float by = vertices[3].y() - vertices[1].y();
        float bz = vertices[3].z() - vertices[1].z();
        EnumFacing face = EnumFacing.getFacingFromVector(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx);
        return new Quad(vertices, face, onBlockSide(vertices, face) ? face : null);
    }

    private static boolean onBlockSide(Vertex[] vertices, EnumFacing face) {
        float side = face.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? 1.0F : 0.0F;
        for (Vertex vertex : vertices) {
            if (Math.abs(coordinate(vertex, face.getAxis()) - side) > EPSILON)
                return false;
        }
        return true;
    }

    /** The part of the quad between {@code min} and {@code max} on the axis, or null when nothing is left. */
    @Nullable
    static Vertex[] clip(Vertex[] quad, EnumFacing.Axis axis, float min, float max) {
        List<Vertex> polygon = List.of(quad);
        polygon = clip(polygon, axis, min, true);
        polygon = clip(polygon, axis, max, false);
        List<Vertex> corners = new ArrayList<>(polygon.size());
        for (Vertex vertex : polygon) {
            if (corners.isEmpty() || !same(corners.get(corners.size() - 1), vertex))
                corners.add(vertex);
        }
        while (corners.size() > 1 && same(corners.get(0), corners.get(corners.size() - 1)))
            corners.remove(corners.size() - 1);
        if (corners.size() < 3)
            return null;
        if (corners.size() == 3)
            corners.add(corners.get(2));
        // Planes along the axis cut a rectangle into at most four corners.
        if (corners.size() > 4)
            throw new IllegalStateException("A chest quad clipped into " + corners.size() + " corners");
        return corners.toArray(new Vertex[0]);
    }

    private static List<Vertex> clip(List<Vertex> polygon, EnumFacing.Axis axis, float bound, boolean keepAbove) {
        List<Vertex> out = new ArrayList<>(polygon.size() + 1);
        for (int i = 0; i < polygon.size(); i++) {
            Vertex current = polygon.get(i);
            Vertex next = polygon.get((i + 1) % polygon.size());
            float c = coordinate(current, axis) - bound;
            float n = coordinate(next, axis) - bound;
            if (!keepAbove) {
                c = -c;
                n = -n;
            }
            boolean currentInside = c >= -EPSILON;
            if (currentInside)
                out.add(current);
            if (currentInside != n >= -EPSILON)
                out.add(onPlane(current, next, c / (c - n), axis, bound));
        }
        return out;
    }

    private static Vertex onPlane(Vertex from, Vertex to, float t, EnumFacing.Axis axis, float bound) {
        float x = axis == EnumFacing.Axis.X ? bound : from.x() + (to.x() - from.x()) * t;
        float y = axis == EnumFacing.Axis.Y ? bound : from.y() + (to.y() - from.y()) * t;
        float z = axis == EnumFacing.Axis.Z ? bound : from.z() + (to.z() - from.z()) * t;
        return new Vertex(x, y, z, from.u() + (to.u() - from.u()) * t, from.v() + (to.v() - from.v()) * t);
    }

    private static Vertex[] shift(Vertex[] vertices, EnumFacing.Axis axis, float offset) {
        Vertex[] shifted = new Vertex[vertices.length];
        for (int i = 0; i < vertices.length; i++) {
            Vertex vertex = vertices[i];
            shifted[i] = new Vertex(vertex.x() + (axis == EnumFacing.Axis.X ? offset : 0.0F),
                vertex.y() + (axis == EnumFacing.Axis.Y ? offset : 0.0F),
                vertex.z() + (axis == EnumFacing.Axis.Z ? offset : 0.0F), vertex.u(), vertex.v());
        }
        return shifted;
    }

    private static boolean same(Vertex a, Vertex b) {
        return Math.abs(a.x() - b.x()) <= EPSILON && Math.abs(a.y() - b.y()) <= EPSILON
            && Math.abs(a.z() - b.z()) <= EPSILON;
    }

    static float coordinate(Vertex vertex, EnumFacing.Axis axis) {
        return switch (axis) {
            case X -> vertex.x();
            case Y -> vertex.y();
            case Z -> vertex.z();
        };
    }

    /** An affine transform composed like OpenGL's matrix stack: each operation applies before the previous. */
    private static final class Pose {

        private final float[] m;

        Pose() {
            this(new float[] {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0});
        }

        private Pose(float[] m) {
            this.m = m;
        }

        Pose copy() {
            return new Pose(m.clone());
        }

        float[] matrix() {
            return m.clone();
        }

        Pose translate(float x, float y, float z) {
            for (int row = 0; row < 3; row++)
                m[row * 4 + 3] += m[row * 4] * x + m[row * 4 + 1] * y + m[row * 4 + 2] * z;
            return this;
        }

        Pose scale(float x, float y, float z) {
            for (int row = 0; row < 3; row++) {
                m[row * 4] *= x;
                m[row * 4 + 1] *= y;
                m[row * 4 + 2] *= z;
            }
            return this;
        }

        /** Rotates about a unit axis, counter-clockwise when looking down the axis. */
        Pose rotate(float degrees, float x, float y, float z) {
            double radians = Math.toRadians(degrees);
            float c = exact(Math.cos(radians));
            float s = exact(Math.sin(radians));
            float t = 1.0F - c;
            float[] r = {
                t * x * x + c, t * x * y - s * z, t * x * z + s * y,
                t * x * y + s * z, t * y * y + c, t * y * z - s * x,
                t * x * z - s * y, t * y * z + s * x, t * z * z + c};
            for (int row = 0; row < 3; row++) {
                float a = m[row * 4];
                float b = m[row * 4 + 1];
                float d = m[row * 4 + 2];
                for (int column = 0; column < 3; column++)
                    m[row * 4 + column] = a * r[column] + b * r[3 + column] + d * r[6 + column];
            }
            return this;
        }

        float[] apply(float x, float y, float z) {
            return new float[] {
                m[0] * x + m[1] * y + m[2] * z + m[3],
                m[4] * x + m[5] * y + m[6] * z + m[7],
                m[8] * x + m[9] * y + m[10] * z + m[11]};
        }

        /** Quarter turns give exact zeros and ones, so the posed chest stays on the pixel grid. */
        private static float exact(double value) {
            double rounded = Math.rint(value);
            return (float) (Math.abs(value - rounded) < 1.0E-9 ? rounded : value);
        }

    }

}
