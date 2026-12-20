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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/state/OptionStateStore.java.
 * Minecraft Identifier is replaced with Celeritas OptionIdentifier. collapsedOptionGroups holds headings toggled away from their default, since Celeritas Extra sections may start collapsed.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.state;

import java.util.List;
import java.util.Set;

import org.taumc.celeritas.api.options.OptionIdentifier;

public interface OptionStateStore {

    OptionUiState optionUiState(OptionIdentifier<?> id);

    OptionLayoutState optionLayoutState(OptionIdentifier<?> id);

    boolean searchActive();

    List<SearchResultEntry> searchResults();

    /**
     * Group headings the user toggled. A heading is collapsed when it starts expanded and is in this set, or
     * starts collapsed and is not.
     */
    Set<OptionIdentifier<?>> collapsedOptionGroups();

}
