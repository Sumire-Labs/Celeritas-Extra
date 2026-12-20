/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat.window;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WindowCompatTest {

    /** Stands in for Cleanroom's SDL window, whose state methods are looked up by name. */
    public static final class FakeWindow {

        private final boolean minimized;

        public FakeWindow(boolean minimized) {
            this.minimized = minimized;
        }

        public boolean minimized() {
            return minimized;
        }

        public Boolean hidden() {
            return !minimized;
        }

        public int flags() {
            return 0;
        }

        public boolean flag(int bit) {
            return bit != 0;
        }

    }

    @Test
    void predicatesCallPrimitiveAndBoxedStateMethods() throws ReflectiveOperationException {
        var minimized = WindowCompat.predicate(FakeWindow.class.getMethod("minimized"));
        var hidden = WindowCompat.predicate(FakeWindow.class.getMethod("hidden"));
        assertNotNull(minimized);
        assertNotNull(hidden);
        assertTrue(WindowCompat.call(minimized, new FakeWindow(true)));
        assertFalse(WindowCompat.call(minimized, new FakeWindow(false)));
        assertFalse(WindowCompat.call(hidden, new FakeWindow(true)));
        assertTrue(WindowCompat.call(hidden, new FakeWindow(false)));
    }

    @Test
    void unsuitableMethodsAreReportedAsUnavailable() throws ReflectiveOperationException {
        assertNull(WindowCompat.predicate(null));
        assertNull(WindowCompat.predicate(FakeWindow.class.getMethod("flags")));
        assertNull(WindowCompat.predicate(FakeWindow.class.getMethod("flag", int.class)));
    }

    @Test
    void aWrongTargetFailsLoudly() throws ReflectiveOperationException {
        var minimized = WindowCompat.predicate(FakeWindow.class.getMethod("minimized"));
        assertThrows(ClassCastException.class, () -> WindowCompat.call(minimized, "not a window"));
    }

}
