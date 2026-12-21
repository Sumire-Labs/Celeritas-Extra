/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.chest;

import java.util.Objects;

import javax.annotation.Nullable;

import net.minecraft.client.model.ModelChest;
import net.minecraft.client.model.ModelLargeChest;
import net.minecraft.util.ResourceLocation;

/** What a block entity renderer drew once, as far as chest meshing cares. */
final class ChestObservation {

    enum Kind {
        /** One chest model with one texture and nothing else. */
        CHEST,
        /** Nothing at all, like the second half of a double chest. */
        EMPTY,
        /** Something the terrain cannot show; {@link #problem()} says what. */
        REJECTED
    }

    private static final ChestObservation EMPTY = new ChestObservation(Kind.EMPTY, null, null, null, null, false);

    private final Kind kind;
    @Nullable private final String problem;
    @Nullable private final ModelChest model;
    @Nullable private final ResourceLocation texture;
    @Nullable private final float[] pose;
    private final boolean closed;

    private ChestObservation(Kind kind, @Nullable String problem, @Nullable ModelChest model,
        @Nullable ResourceLocation texture, @Nullable float[] pose, boolean closed) {
        this.kind = kind;
        this.problem = problem;
        this.model = model;
        this.texture = texture;
        this.pose = pose;
        this.closed = closed;
    }

    /**
     * @param model  the renderer's model, a vanilla chest model
     * @param pose   the model's pose in the block's space; see {@link ChestPoses}
     * @param closed whether the lid was shut
     */
    static ChestObservation chest(ModelChest model, ResourceLocation texture, float[] pose, boolean closed) {
        return new ChestObservation(Kind.CHEST, null, model, texture, pose.clone(), closed);
    }

    static ChestObservation empty() {
        return EMPTY;
    }

    static ChestObservation rejected(String problem) {
        return new ChestObservation(Kind.REJECTED, problem, null, null, null, false);
    }

    Kind kind() {
        return kind;
    }

    @Nullable
    String problem() {
        return problem;
    }

    ModelChest model() {
        return Objects.requireNonNull(model, "Only a chest observation has a model");
    }

    ResourceLocation texture() {
        return Objects.requireNonNull(texture, "Only a chest observation has a texture");
    }

    boolean large() {
        return model instanceof ModelLargeChest;
    }

    float[] pose() {
        return Objects.requireNonNull(pose, "Only a chest observation has a pose").clone();
    }

    boolean closed() {
        return closed;
    }

    /** Whether the renderer drew the same thing both times, so the chest has not changed. */
    boolean sameAs(@Nullable ChestObservation other) {
        if (other == null || kind != other.kind)
            return false;
        if (kind != Kind.CHEST)
            return Objects.equals(problem, other.problem);
        return model == other.model && closed == other.closed && Objects.equals(texture, other.texture)
            && ChestPoses.same(pose, other.pose);
    }

    @Override
    public String toString() {
        return switch (kind) {
            case CHEST -> "chest " + texture + (large() ? " (double)" : "") + (closed ? "" : " (open)");
            case EMPTY -> "nothing";
            case REJECTED -> "rejected: " + problem;
        };
    }

}
