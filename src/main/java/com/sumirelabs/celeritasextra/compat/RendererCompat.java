/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat;

/** Optional renderer detection without defining its classes during startup. */
public final class RendererCompat {

    private RendererCompat() {}

    private static final boolean ACTINIUM = hasClass("com/dhj/actinium/runtime/ActiniumRuntime.class");
    private static final boolean CELTIUM_ITEM_CACHE = hasClass("org/taumc/celeritas/mixin/core/RenderItemMixin.class");

    private static boolean hasClass(String path) {
        return RendererCompat.class.getClassLoader().getResource(path) != null;
    }

    public static boolean isActiniumPresent() {
        return ACTINIUM;
    }

    public static boolean hasActiniumOptionsApi() {
        return hasClass("dhj/embeddedt/embeddium/api/OptionGUIConstructionEvent.class")
            && hasClass("dhj/embeddedt/embeddium/api/options/control/ExternalButtonControl.class");
    }

    public static boolean hasNativeItemCache() {
        return ACTINIUM || CELTIUM_ITEM_CACHE;
    }

}
