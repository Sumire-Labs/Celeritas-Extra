/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.render.block_entity;

import java.util.Collections;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;
import com.sumirelabs.celeritasextra.client.SignTextCache;
import com.sumirelabs.celeritasextra.client.SignTextVisibility;
import com.sumirelabs.celeritasextra.compat.ShaderPassCompat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.inventory.GuiEditSign;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.tileentity.TileEntitySignRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;

/**
 * Sign text culling skips the text of signs seen from behind, including the per-frame preparation. Visible signs
 * reuse the split, formatted string and width of each line until the line or the font changes.
 */
@Mixin(TileEntitySignRenderer.class)
public class MixinTileEntitySignRenderer {

    @Unique private boolean celeritasExtra$hideText;
    @Unique private TileEntitySign celeritasExtra$sign;
    @Unique private SignTextCache celeritasExtra$lines;

    @WrapMethod(method = "render(Lnet/minecraft/tileentity/TileEntitySign;DDDFIF)V")
    private void celeritasExtra$scopeVisibility(TileEntitySign sign, double x, double y, double z,
        float partialTicks, int destroyStage, float alpha, Operation<Void> original) {
        boolean previousHide = celeritasExtra$hideText;
        TileEntitySign previousSign = celeritasExtra$sign;
        SignTextCache previousLines = celeritasExtra$lines;
        celeritasExtra$hideText = destroyStage < 0 && celeritasExtra$shouldHide(sign);
        celeritasExtra$sign = sign;
        // The line being edited is decorated and changes on every key press.
        celeritasExtra$lines = destroyStage < 0 && !celeritasExtra$hideText && sign.lineBeingEdited < 0
            && sign instanceof SignTextCache.Holder holder ? holder.celeritasExtra$signTextCache() : null;
        try {
            original.call(sign, x, y, z, partialTicks, destroyStage, alpha);
        } finally {
            celeritasExtra$hideText = previousHide;
            celeritasExtra$sign = previousSign;
            celeritasExtra$lines = previousLines;
        }
    }

    @Unique
    private static boolean celeritasExtra$shouldHide(TileEntitySign sign) {
        if (!CeleritasExtraClientMod.options().renderSettings.signTextCulling || !sign.hasWorld()
            || sign.lineBeingEdited >= 0 || ShaderPassCompat.isShadowPass())
            return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen instanceof GuiEditSign || mc.getRenderViewEntity() == null)
            return false;
        boolean standing = sign.getBlockType() == Blocks.STANDING_SIGN;
        if (!standing && sign.getBlockType() != Blocks.WALL_SIGN)
            return false;
        Vec3d camera = ActiveRenderInfo.projectViewFromEntity(mc.getRenderViewEntity(), mc.getRenderPartialTicks());
        return SignTextVisibility.hidden(camera.x, camera.z, sign.getPos().getX() + 0.5,
            sign.getPos().getZ() + 0.5, sign.getBlockMetadata(), standing);
    }

    /** A hidden line becomes empty before any text work; a visible line reuses its earlier split. */
    @WrapOperation(method = "render(Lnet/minecraft/tileentity/TileEntitySign;DDDFIF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiUtilRenderComponents;splitText(Lnet/minecraft/util/text/ITextComponent;ILnet/minecraft/client/gui/FontRenderer;ZZ)Ljava/util/List;"))
    private List<ITextComponent> celeritasExtra$splitLine(ITextComponent text, int width, FontRenderer font,
        boolean trimSpace, boolean forceColor, Operation<List<ITextComponent>> original) {
        if (celeritasExtra$hideText)
            return Collections.emptyList();
        var lines = celeritasExtra$lines;
        if (lines == null)
            return original.call(text, width, font, trimSpace, forceColor);
        lines.validate(font, font.getUnicodeFlag());
        int line = SignTextCache.lineOf(celeritasExtra$sign.signText, text);
        var cached = lines.split(line, text);
        if (cached != null)
            return cached;
        var split = original.call(text, width, font, trimSpace, forceColor);
        lines.putSplit(line, text, split);
        return split;
    }

    @WrapOperation(method = "render(Lnet/minecraft/tileentity/TileEntitySign;DDDFIF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/text/ITextComponent;getFormattedText()Ljava/lang/String;"))
    private String celeritasExtra$formattedLine(ITextComponent component, Operation<String> original) {
        var lines = celeritasExtra$lines;
        int line = lines == null ? -1 : lines.lineOfFirst(component);
        if (line < 0)
            return original.call(component);
        String text = lines.formatted(line);
        if (text == null) {
            text = original.call(component);
            lines.putFormatted(line, text);
        }
        return text;
    }

    @WrapOperation(method = "render(Lnet/minecraft/tileentity/TileEntitySign;DDDFIF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;getStringWidth(Ljava/lang/String;)I"))
    private int celeritasExtra$lineWidth(FontRenderer font, String text, Operation<Integer> original) {
        var lines = celeritasExtra$lines;
        int line = lines == null ? -1 : lines.lineOfFormatted(text);
        if (line < 0)
            return original.call(font, text);
        int width = lines.width(line);
        if (width < 0) {
            width = original.call(font, text);
            lines.putWidth(line, width);
        }
        return width;
    }

    @WrapOperation(method = "render(Lnet/minecraft/tileentity/TileEntitySign;DDDFIF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;drawString(Ljava/lang/String;III)I"))
    private int celeritasExtra$visibleText(FontRenderer font, String text, int x, int y, int color,
        Operation<Integer> original) {
        return celeritasExtra$hideText ? 0 : original.call(font, text, x, y, color);
    }

}
