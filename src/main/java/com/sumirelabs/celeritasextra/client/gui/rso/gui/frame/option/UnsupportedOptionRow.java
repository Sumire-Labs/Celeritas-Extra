/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2021 FlashyReese
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 *
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/UnsupportedOptionRow.java.
 * Celeritas Option and Celeritas Extra's log4j logger.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.CeleritasExtraMod;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;

/**
 * Fallback row for option types this addon doesn't recognize (e.g. a custom control added by another mod).
 * Renders just the option's name with no interactive control, rather than throwing and taking down the whole
 * video options screen -- one unrecognized option type shouldn't be able to crash every other mod's settings page.
 */
final class UnsupportedOptionRow extends AbstractOptionRow {

    private static final Set<Class<?>> WARNED_TYPES = Collections.newSetFromMap(new ConcurrentHashMap<>());

    UnsupportedOptionRow(LayoutBounds dim, GuiTheme theme, OptionStateStore optionStateStore, Option<?> option) {
        super(dim, theme, optionStateStore, option);
        if (WARNED_TYPES.add(option.getClass())) {
            CeleritasExtraMod.LOGGER.warn("No option row registered for option type {}; rendering it as unsupported instead of crashing the options screen", option.getClass().getName());
        }
    }

    @Override
    protected int controlContentWidth() {
        return 0;
    }

    @Override
    protected void renderControl(DrawContext context, int mouseX, int mouseY) {
    }

    @Override
    protected boolean activateControl(InteractionContext context) {
        return false;
    }

}
