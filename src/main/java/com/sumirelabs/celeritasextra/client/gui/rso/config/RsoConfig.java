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
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), ReeseSodiumOptionsConfig.
 * Settings are fixed to the upstream defaults: no config file, Sodium config page or setters. The exceptions are the tab
 * header collapse mode and the reset and undo button overlays, which Celeritas Extra's own settings choose through
 * setTabHeaderCollapseMode and setActionButtonOverlays.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.config;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** RSO's own settings, read through the upstream accessor names and fixed to their defaults except where noted. */
public final class RsoConfig {

    static final int DEFAULT_TOOLTIP_DELAY_MS = 500;
    static final int DEFAULT_SEARCH_RESULT_LIMIT = 15;
    static final TabHeaderCollapseMode DEFAULT_TAB_HEADER_COLLAPSE_MODE = TabHeaderCollapseMode.ALL_EXPANDED;
    static final DisabledOptionVisibility DEFAULT_DISABLED_OPTION_VISIBILITY = DisabledOptionVisibility.SHOWN;
    static final FocusBorderMode DEFAULT_FOCUS_BORDER_MODE = FocusBorderMode.KEYBOARD;

    private static final ConfigData CONFIG = new ConfigData();
    private static Supplier<TabHeaderCollapseMode> tabHeaderCollapseMode = () -> DEFAULT_TAB_HEADER_COLLAPSE_MODE;
    private static BooleanSupplier resetButtonOverlay = () -> true;
    private static BooleanSupplier undoButtonOverlay = () -> true;

    private RsoConfig() {}

    public static ConfigData config() {
        return CONFIG;
    }

    /** Reads the tab header collapse mode from {@code mode} from now on, instead of RSO's default. */
    public static void setTabHeaderCollapseMode(Supplier<TabHeaderCollapseMode> mode) {
        tabHeaderCollapseMode = mode;
    }

    /** Reads whether option rows show their reset and undo buttons from now on, instead of RSO's default of both. */
    public static void setActionButtonOverlays(BooleanSupplier reset, BooleanSupplier undo) {
        resetButtonOverlay = reset;
        undoButtonOverlay = undo;
    }

    public static final class ConfigData {

        private final boolean enabled = true;
        private final boolean tabHeaderIcons = true;
        private final boolean tabHeaderVersionLabels = true;
        private final boolean tabHeaders = true;
        private final boolean collapseSinglePageGroups = true;
        private final boolean collapsibleGroups = true;
        private final int tooltipDelayMs = DEFAULT_TOOLTIP_DELAY_MS;
        private final boolean tooltipOptionIds = false;
        private final boolean colorThemes = true;
        private final boolean themedHeadersAndLabels = true;
        private final boolean themedTooltipBorders = true;
        private final boolean reducedMotion = false;
        private final boolean reverseCyclingControls = true;
        private final boolean shiftScrollSliderAdjustments = true;
        private final int searchResultLimit = DEFAULT_SEARCH_RESULT_LIMIT;
        private final boolean hideNonMatchingOptions = true;
        private final Boolean hideNonMatchingTabs = null;
        private final DisabledOptionVisibility disabledOptionVisibility = DEFAULT_DISABLED_OPTION_VISIBILITY;
        private final FocusBorderMode focusBorderMode = DEFAULT_FOCUS_BORDER_MODE;
        private final boolean controllerGuides = true;
        private final boolean alwaysShowActionButtons = false;

        private ConfigData() {}

        public boolean isEnabled() {
            return this.enabled;
        }

        public boolean isTabHeaderIcons() {
            return this.tabHeaderIcons;
        }

        public boolean isTabHeaderVersionLabels() {
            return this.tabHeaderVersionLabels;
        }

        public TabHeaderCollapseMode getTabHeaderCollapseMode() {
            return tabHeaderCollapseMode.get();
        }

        public boolean isTabHeaders() {
            return this.tabHeaders;
        }

        public boolean isCollapseSinglePageGroups() {
            return this.collapseSinglePageGroups;
        }

        public boolean isCollapsibleGroups() {
            return this.collapsibleGroups;
        }

        public int getTooltipDelayMs() {
            return this.tooltipDelayMs;
        }

        public boolean isTooltipOptionIds() {
            return this.tooltipOptionIds;
        }

        public boolean isColorThemes() {
            return this.colorThemes;
        }

        public boolean isThemedHeadersAndLabels() {
            return this.themedHeadersAndLabels;
        }

        public boolean isThemedTooltipBorders() {
            return this.themedTooltipBorders;
        }

        public boolean isReducedMotion() {
            return this.reducedMotion;
        }

        public boolean isReverseCyclingControls() {
            return this.reverseCyclingControls;
        }

        public boolean isShiftScrollSliderAdjustments() {
            return this.shiftScrollSliderAdjustments;
        }

        public int getSearchResultLimit() {
            return this.searchResultLimit;
        }

        public boolean isHideNonMatchingOptions() {
            return this.hideNonMatchingOptions;
        }

        public boolean isHideNonMatchingTabs() {
            return this.hideNonMatchingTabs == null ? this.hideNonMatchingOptions : this.hideNonMatchingTabs;
        }

        public DisabledOptionVisibility getDisabledOptionVisibility() {
            return this.disabledOptionVisibility;
        }

        public FocusBorderMode getFocusBorderMode() {
            return this.focusBorderMode;
        }

        public boolean isControllerGuides() {
            return this.controllerGuides;
        }

        public boolean isResetButtonOverlay() {
            return resetButtonOverlay.getAsBoolean();
        }

        public boolean isUndoButtonOverlay() {
            return undoButtonOverlay.getAsBoolean();
        }

        public boolean isAlwaysShowActionButtons() {
            return this.alwaysShowActionButtons;
        }

    }

    public enum TabHeaderCollapseMode {
        SELECTED_GROUP,
        ALL_EXPANDED,
        MANUAL
    }

    public enum DisabledOptionVisibility {
        SHOWN,
        HIDDEN
    }

    public enum FocusBorderMode {
        KEYBOARD,
        ALWAYS,
        NEVER
    }

}
