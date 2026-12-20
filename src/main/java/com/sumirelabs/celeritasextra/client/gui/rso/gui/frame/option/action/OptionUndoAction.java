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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/action/OptionUndoAction.java.
 * Celeritas Option: undo is Option.reset(); hasChanged() already compares values, so no equivalent-change normalisation.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option.action;

import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;

public final class OptionUndoAction {

    static final String ICON = "celeritasextra:textures/gui/undo_to_unmodified.png";

    private OptionUndoAction() {}

    public static boolean isVisible(Option<?> option) {
        return RsoConfig.config().isUndoButtonOverlay()
            && (RsoConfig.config().isAlwaysShowActionButtons() || canUndo(option));
    }

    public static boolean isActive(Option<?> option) {
        return RsoConfig.config().isUndoButtonOverlay()
            && canUndo(option);
    }

    public static boolean canUndo(Option<?> option) {
        return option.isAvailable()
            && option.hasChanged();
    }

    public static void undoChanges(Option<?> option) {
        option.reset();
    }

}
