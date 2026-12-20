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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/action/OptionResetAction.java.
 * Celeritas Option: defaults come from Celeritas Extra's OptionDefaults, as Celeritas options carry none.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.action;

import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.OptionDefaults;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;

public final class OptionResetAction {

    static final String ICON = "celeritasextra:textures/gui/reset_to_default.png";

    private OptionResetAction() {}

    public static boolean isVisible(Option<?> option) {
        return RsoConfig.config().isResetButtonOverlay()
            && (RsoConfig.config().isAlwaysShowActionButtons() || canReset(option));
    }

    public static boolean isActive(Option<?> option) {
        return RsoConfig.config().isResetButtonOverlay()
            && canReset(option);
    }

    public static boolean canReset(Option<?> option) {
        // OptionDefaults also requires the option to be available and its default to be known.
        return OptionDefaults.canReset(option);
    }

    public static void resetToDefault(Option<?> option) {
        OptionDefaults.reset(option);
    }

}
