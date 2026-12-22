/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat.nothirium;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import net.minecraft.client.gui.GuiButton;

import static org.junit.jupiter.api.Assertions.*;

/** Where the Extra Settings button goes on the vanilla video screen, which lists options from 32 to height - 32. */
class ExtraButtonPlacementTest {

    private static final int WIDTH = 422;
    private static final int HEIGHT = 238;
    private static final int LIST_TOP = 32;
    private static final int LIST_BOTTOM = HEIGHT - 32;
    private static final int SLOT_HEIGHT = 25;

    @Test
    void vanillaDoneRowGetsANewRowTakenFromTheList() {
        List<GuiButton> buttons = new ArrayList<>(List.of(done(WIDTH / 2 - 100, 200)));

        NothiriumOptionsAdapter.Placement placement = place(buttons);

        assertPlacement(WIDTH / 2 - 100, HEIGHT - 51, 200, HEIGHT - 56, placement);
        assertNull(placement.done);
        assertClear(buttons, placement);
    }

    @Test
    void aDoneRowCrowdedByOtherModsAlsoGetsANewRow() {
        // As one player's mods left it: a button to the left of Done, and two small ones after it.
        List<GuiButton> buttons = new ArrayList<>(List.of(
            new GuiButton(300, WIDTH / 2 - 155, HEIGHT - 27, 150, 20, "Density Culling..."),
            done(WIDTH / 2 + 5, 100),
            new GuiButton(301, WIDTH / 2 + 105, HEIGHT - 27, 20, 20, ""),
            new GuiButton(302, WIDTH / 2 + 125, HEIGHT - 27, 30, 20, "")));

        NothiriumOptionsAdapter.Placement placement = place(buttons);

        assertPlacement(WIDTH / 2 - 100, HEIGHT - 51, 200, HEIGHT - 56, placement);
        assertClear(buttons, placement);
    }

    @Test
    void aFreeDoneRowLeavesTheListAlone() {
        List<GuiButton> buttons = new ArrayList<>(List.of(done(WIDTH / 2 + 110, 90)));

        assertPlacement(WIDTH / 2 - 100, HEIGHT - 27, 200, LIST_BOTTOM, place(buttons));
    }

    @Test
    void anotherModsRowPushesTheButtonOneRowFurtherUp() {
        List<GuiButton> buttons = new ArrayList<>(List.of(done(WIDTH / 2 - 100, 200),
            new GuiButton(300, WIDTH / 2 - 100, HEIGHT - 51, 200, 20, "Other")));

        NothiriumOptionsAdapter.Placement placement = place(buttons);

        assertPlacement(WIDTH / 2 - 100, HEIGHT - 75, 200, HEIGHT - 80, placement);
        assertClear(buttons, placement);
    }

    @Test
    void hiddenButtonsDoNotTakeARow() {
        GuiButton hidden = new GuiButton(300, WIDTH / 2 - 100, HEIGHT - 51, 200, 20, "Hidden");
        hidden.visible = false;
        List<GuiButton> buttons = new ArrayList<>(List.of(done(WIDTH / 2 - 100, 200), hidden));

        assertPlacement(WIDTH / 2 - 100, HEIGHT - 51, 200, HEIGHT - 56, place(buttons));
    }

    @Test
    void withNoRoomForAnOptionAboveANewRowItSharesTheDoneButtonsPlace() {
        int height = 100;
        GuiButton done = new GuiButton(200, WIDTH / 2 - 100, height - 27, 200, 20, "Done");

        NothiriumOptionsAdapter.Placement placement = NothiriumOptionsAdapter.place(List.of(done), WIDTH, height,
            LIST_TOP, height - 32, SLOT_HEIGHT);

        assertPlacement(WIDTH / 2 + 2, height - 27, 98, height - 32, placement);
        assertSame(done, placement.done);
    }

    @Test
    void withNoRoomAndNoDoneButtonItStaysAway() {
        int height = 100;
        List<GuiButton> buttons = List.of(new GuiButton(300, WIDTH / 2 - 100, height - 27, 200, 20, "Other"));

        assertNull(NothiriumOptionsAdapter.place(buttons, WIDTH, height, LIST_TOP, height - 32, SLOT_HEIGHT));
    }

    private static GuiButton done(int x, int width) {
        return new GuiButton(200, x, HEIGHT - 27, width, 20, "Done");
    }

    private static NothiriumOptionsAdapter.Placement place(List<GuiButton> buttons) {
        return NothiriumOptionsAdapter.place(buttons, WIDTH, HEIGHT, LIST_TOP, LIST_BOTTOM, SLOT_HEIGHT);
    }

    private static void assertPlacement(int x, int y, int width, int listBottom,
        NothiriumOptionsAdapter.Placement placement) {
        assertNotNull(placement);
        assertEquals(List.of(x, y, width, listBottom),
            List.of(placement.x, placement.y, placement.width, placement.listBottom));
    }

    /** Below the shortened list, and clear of every other button. */
    private static void assertClear(List<GuiButton> buttons, NothiriumOptionsAdapter.Placement placement) {
        assertTrue(placement.y >= placement.listBottom);
        for (GuiButton button : buttons)
            assertFalse(placement.x < button.x + button.width && placement.x + placement.width > button.x
                && placement.y < button.y + button.height && placement.y + 20 > button.y, button.displayString);
    }

}
