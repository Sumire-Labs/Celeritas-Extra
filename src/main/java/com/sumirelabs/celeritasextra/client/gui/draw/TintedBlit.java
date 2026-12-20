/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.draw;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;

import net.minecraft.client.renderer.GlStateManager;

/**
 * Draws a whole texture multiplied by an ARGB colour with alpha blending. Celeritas's {@link DrawContext} has no
 * tinted blit, so this sets the GL colour around {@code blitWholeImage} and restores it afterwards. Contexts that
 * implement {@link Target} draw the tinted image themselves, which keeps GL out of tests.
 */
public final class TintedBlit {

    private TintedBlit() {}

    public static void blit(DrawContext context, String icon, int x, int y, int width, int height, int argb) {
        if (context instanceof Target target) {
            target.blitTinted(icon, x, y, width, height, argb);
            return;
        }

        GlStateManager.color((argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F, (argb >>> 24) / 255.0F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        context.blitWholeImage(icon, x, y, width, height);
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** A context that can draw tinted images on its own. */
    public interface Target {

        void blitTinted(String icon, int x, int y, int width, int height, int argb);

    }

}
