/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.mixin.chest_meshing;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.sumirelabs.celeritasextra.client.chest.ChestRecorder;

import net.minecraft.client.model.ModelChest;

/** Notes where a recorded block entity renderer draws the chest model, and that the drawing in it is the chest. */
@Mixin(ModelChest.class)
public class MixinModelChest {

    @Inject(method = "renderAll", at = @At("HEAD"))
    private void celeritasExtra$recordChestStart(CallbackInfo ci) {
        ChestRecorder.onModelStart((ModelChest) (Object) this);
    }

    @Inject(method = "renderAll", at = @At("RETURN"))
    private void celeritasExtra$recordChestEnd(CallbackInfo ci) {
        ChestRecorder.onModelEnd();
    }

}
