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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/option/OptionRowFactory.java.
 * Celeritas controls: slider and cycling settings come from CeleritasOptions; no external-button rows (Celeritas has no such option type).
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame.option;

import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.Control;
import org.taumc.celeritas.api.options.control.TickBoxControl;
import org.taumc.celeritas.api.options.structure.Option;

import com.sumirelabs.celeritasextra.CeleritasExtraMod;
import com.sumirelabs.celeritasextra.client.gui.model.CeleritasOptions;
import com.sumirelabs.celeritasextra.client.gui.model.CyclingSpec;
import com.sumirelabs.celeritasextra.client.gui.model.SliderSpec;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.state.OptionStateStore;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiTheme;

final class OptionRowFactory {

    private final GuiTheme theme;
    private final OptionStateStore optionStateStore;

    OptionRowFactory(GuiTheme theme, OptionStateStore optionStateStore) {
        this.theme = theme;
        this.optionStateStore = optionStateStore;
    }

    OptionRow create(Option<?> option, LayoutBounds dim) {
        OptionRow element = this.createOptionRow(option, dim);
        this.registerOptionBounds(element, dim);
        return element;
    }

    void registerOptionBounds(OptionRow element, LayoutBounds dim) {
        OptionIdentifier<?> id = CeleritasOptions.id(element.getOption());
        if (id != null) {
            this.optionStateStore.optionLayoutState(id)
                .setBounds(dim);
        }
    }

    void registerParentBounds(PageLayout layout, LayoutBounds parentDim) {
        for (PageLayout.Row row : layout.rows()) {
            if (row instanceof PageLayout.OptionRow optionRow) {
                OptionIdentifier<?> id = CeleritasOptions.id(optionRow.option());
                if (id != null) {
                    this.optionStateStore.optionLayoutState(id)
                        .setParentBounds(parentDim);
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private OptionRow createOptionRow(Option<?> option, LayoutBounds dim) {
        Control<?> control = option.getControl();

        if (control instanceof TickBoxControl) {
            return new BooleanOptionRow(dim, this.theme, this.optionStateStore, (Option<Boolean>) option);
        }

        SliderSpec slider = CeleritasOptions.slider(control);
        if (slider != null) {
            return new IntegerSliderOptionRow(dim, this.theme, this.optionStateStore, (Option<Integer>) option, slider);
        }

        CyclingSpec<Object> cycling = CeleritasOptions.cycling((Control<Object>) control);
        if (cycling != null) {
            return new EnumOptionRow<>(dim, this.theme, this.optionStateStore, (Option<Object>) option, cycling);
        }

        return this.createCeleritasFallbackRow(option, dim);
    }

    private OptionRow createCeleritasFallbackRow(Option<?> option, LayoutBounds dim) {
        if (option.getControl() == null) {
            return new UnsupportedOptionRow(dim, this.theme, this.optionStateStore, option);
        }

        try {
            return new CeleritasControlElementOptionRow(dim, option);
        } catch (RuntimeException e) {
            CeleritasExtraMod.LOGGER.warn("Could not create Celeritas fallback row for option type {}; rendering it as unsupported", option.getClass().getName(), e);
            return new UnsupportedOptionRow(dim, this.theme, this.optionStateStore, option);
        }
    }

}
