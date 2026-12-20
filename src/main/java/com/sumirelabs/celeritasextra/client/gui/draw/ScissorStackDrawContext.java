/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.draw;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;

/**
 * Makes scissor regions nest. Celeritas's 1.12.2 context sets the GL scissor directly, so an inner region would
 * replace the outer one and its {@code disableScissor} would switch clipping off entirely. Here each region is
 * clipped to the one around it and closing it restores the outer region, as modern {@code GuiGraphics} does.
 */
public final class ScissorStackDrawContext implements DrawContext, TintedBlit.Target {

    private final DrawContext delegate;
    private final Deque<int[]> regions = new ArrayDeque<>();

    public ScissorStackDrawContext(DrawContext delegate) {
        this.delegate = delegate;
    }

    @Override
    public void enableScissor(int x1, int y1, int x2, int y2) {
        int[] region = {x1, y1, x2, y2};
        int[] outer = this.regions.peek();
        if (outer != null) {
            region[0] = Math.max(x1, outer[0]);
            region[1] = Math.max(y1, outer[1]);
            region[2] = Math.max(region[0], Math.min(x2, outer[2]));
            region[3] = Math.max(region[1], Math.min(y2, outer[3]));
        }
        this.regions.push(region);
        this.delegate.enableScissor(region[0], region[1], region[2], region[3]);
    }

    @Override
    public void disableScissor() {
        this.regions.poll();
        int[] outer = this.regions.peek();
        if (outer == null) {
            this.delegate.disableScissor();
        } else {
            this.delegate.enableScissor(outer[0], outer[1], outer[2], outer[3]);
        }
    }

    @Override
    public void fill(int x1, int y1, int x2, int y2, int color) {
        this.delegate.fill(x1, y1, x2, y2, color);
    }

    @Override
    public int drawString(TextComponent str, int x, int y, int color, boolean shadow) {
        return this.delegate.drawString(str, x, y, color, shadow);
    }

    @Override
    public void blitWholeImage(String icon, int x, int y, int width, int height) {
        this.delegate.blitWholeImage(icon, x, y, width, height);
    }

    @Override
    public void blitTinted(String icon, int x, int y, int width, int height, int argb) {
        TintedBlit.blit(this.delegate, icon, x, y, width, height, argb);
    }

    @Override
    public void pushMatrix() {
        this.delegate.pushMatrix();
    }

    @Override
    public void translate(double x, double y, double z) {
        this.delegate.translate(x, y, z);
    }

    @Override
    public void popMatrix() {
        this.delegate.popMatrix();
    }

    @Override
    public @Nullable String getModLogoPath(String modId) {
        return this.delegate.getModLogoPath(modId);
    }

    @Override
    public TextComponent getFriendlyModName(String modId) {
        return this.delegate.getFriendlyModName(modId);
    }

    @Override
    public int getStringWidth(TextComponent component) {
        return this.delegate.getStringWidth(component);
    }

    @Override
    public String substrByWidth(String str, int maxWidth, boolean reverse) {
        return this.delegate.substrByWidth(str, maxWidth, reverse);
    }

    @Override
    public List<TextComponent> split(TextComponent component, int maxWidth) {
        return this.delegate.split(component, maxWidth);
    }

    @Override
    public String extractString(TextComponent component) {
        return this.delegate.extractString(component);
    }

    @Override
    public int lineHeight() {
        return this.delegate.lineHeight();
    }

}
