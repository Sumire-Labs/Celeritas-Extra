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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/frame/BasicFrame.java.
 * 1.12.2 GuiScreen and the GuiEventListener focus layer.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.frame;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.apache.commons.lang3.Validate;

import com.sumirelabs.celeritasextra.client.gui.input.GuiEventListener;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;

import net.minecraft.client.gui.GuiScreen;

public class BasicFrame extends AbstractFrame {

    protected List<Supplier<GuiEventListener>> functions;

    public BasicFrame(LayoutBounds dim, GuiScreen screen, boolean renderOutline, List<Supplier<GuiEventListener>> functions) {
        super(dim, screen, renderOutline, null);
        this.functions = functions;
        this.buildFrame();
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public void buildFrame() {
        this.children.clear();
        this.optionRows.clear();
        this.functions.forEach(function -> this.children.add(function.get()));
        super.buildFrame();
    }

    @Override
    public void updateFrameDim(LayoutBounds dim) {
        this.setDim(dim);
        this.buildFrame();
    }

    public static class Builder {

        private final List<Supplier<GuiEventListener>> functions = new ArrayList<>();
        private LayoutBounds dim;
        private boolean renderOutline;
        private GuiScreen screen;

        public Builder withDimension(LayoutBounds dim) {
            this.dim = dim;
            return this;
        }

        public Builder withRenderOutline(boolean renderOutline) {
            this.renderOutline = renderOutline;
            return this;
        }

        public Builder withScreen(GuiScreen screen) {
            this.screen = screen;
            return this;
        }

        public Builder addChild(Supplier<GuiEventListener> function) {
            this.functions.add(function);
            return this;
        }

        public BasicFrame build() {
            Validate.notNull(this.dim, "Dimension must be specified");
            Validate.notNull(this.screen, "Screen must be specified");

            return new BasicFrame(this.dim, this.screen, this.renderOutline, this.functions);
        }

    }

}
