/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client;

import java.lang.reflect.Field;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sumirelabs.celeritasextra.client.gui.CeleritasExtraGameOptions;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;

import static org.junit.jupiter.api.Assertions.*;

/** The new GUI must follow the mod's own settings instead of RSO's defaults. */
class NewGuiSettingsTest {

    private Field configField;
    private Object previousConfig;

    @BeforeEach
    void installOptions() throws Exception {
        configField = CeleritasExtraClientMod.class.getDeclaredField("CONFIG");
        configField.setAccessible(true);
        previousConfig = configField.get(null);
        configField.set(null, new CeleritasExtraGameOptions());
        CeleritasExtraClientMod.connectNewGuiSettings();
    }

    @AfterEach
    void restoreDefaults() throws Exception {
        configField.set(null, previousConfig);
        RsoConfig.setTabHeaderCollapseMode(() -> RsoConfig.TabHeaderCollapseMode.ALL_EXPANDED);
        RsoConfig.setActionButtonOverlays(() -> true, () -> true);
    }

    @Test
    void resetAndUndoButtonsFollowTheirOwnSetting() {
        var settings = CeleritasExtraClientMod.options().extraSettings;
        assertTrue(RsoConfig.config().isResetButtonOverlay());
        assertTrue(RsoConfig.config().isUndoButtonOverlay());

        settings.showResetButton = false;
        assertFalse(RsoConfig.config().isResetButtonOverlay());
        assertTrue(RsoConfig.config().isUndoButtonOverlay());

        settings.showResetButton = true;
        settings.showUndoButton = false;
        assertTrue(RsoConfig.config().isResetButtonOverlay());
        assertFalse(RsoConfig.config().isUndoButtonOverlay());
    }

    @Test
    void tabGroupsFollowTheirSetting() {
        var settings = CeleritasExtraClientMod.options().extraSettings;
        for (var collapse : CeleritasExtraGameOptions.TabGroupCollapse.values()) {
            settings.tabGroupCollapse = collapse;
            assertEquals(collapse.mode(), RsoConfig.config().getTabHeaderCollapseMode());
        }
    }

}
