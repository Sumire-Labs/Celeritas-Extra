/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.compat.window;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.IntBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.Display;

import com.sumirelabs.celeritasextra.mixin.options_search.GuiTextFieldAccess;

import net.minecraft.client.gui.GuiTextField;
import net.minecraftforge.common.config.ConfigManager;

/**
 * Window and IME operations for Forge and Cleanroom.
 * <p>
 * The Mod is compiled against Forge's LWJGL 2 API, which Cleanroom also provides. Cleanroom's SDL window,
 * borderless preference and IME hooks are looked up reflectively, so the same jar runs on plain Forge, where
 * those features are reported as unavailable.
 */
public final class WindowCompat {

    private WindowCompat() {}

    /** True when the loader can replace exclusive fullscreen with a borderless window. */
    public static boolean supportsBorderless() {
        return Borderless.PREFERENCE != null && Borderless.SYNC != null;
    }

    public static boolean isBorderless() {
        return supportsBorderless() && Display.isCreated() && Display.isFullscreen()
            && Boolean.TRUE.equals(read(Borderless.PREFERENCE));
    }

    /** Persists the loader's borderless preference; does nothing where borderless is unavailable. */
    public static void saveBorderlessPreference(boolean borderless) {
        Field field = Borderless.PREFERENCE;
        if (!supportsBorderless())
            return;
        try {
            field.setBoolean(null, borderless);
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException("Cannot update the loader's borderless preference", failure);
        }
        invoke(Borderless.SYNC, null, field.getDeclaringClass());
    }

    /** Queried once per frame while a background FPS limit is set. */
    public static boolean isVisible() {
        if (Sdl.WINDOW_STATE) {
            Object window = Sdl.window();
            if (window != null)
                return !call(Sdl.MINIMIZED, window) && !call(Sdl.HIDDEN, window);
        }
        return Display.isCreated() && Display.isVisible();
    }

    /** True when adaptive VSync (swap interval -1) is available. Only Cleanroom's SDL backend reports it. */
    public static boolean supportsAdaptiveVsync() {
        if (Sdl.GET_INTERVAL == null || Sdl.SET_INTERVAL == null || !Display.isCreated())
            return false;
        // Preserve the current context's interval: inspecting options must not change VSync.
        IntBuffer previous = BufferUtils.createIntBuffer(1);
        if (!Boolean.TRUE.equals(invoke(Sdl.GET_INTERVAL, null, previous)))
            return false;
        if (!Boolean.TRUE.equals(invoke(Sdl.SET_INTERVAL, null, -1)))
            return false;
        if (!Boolean.TRUE.equals(invoke(Sdl.SET_INTERVAL, null, previous.get(0))))
            throw new IllegalStateException("SDL could not restore the swap interval after probing adaptive VSync");
        return true;
    }

    public static boolean tryAdaptiveVsync() {
        return Sdl.SET_INTERVAL != null && Boolean.TRUE.equals(invoke(Sdl.SET_INTERVAL, null, -1));
    }

    /** True while an IME composition is in progress. Always false without Cleanroom's IME hooks. */
    public static boolean composingText() {
        return Boolean.TRUE.equals(invoke(Ime.COMPOSING, null));
    }

    public static int textScrollOffset(GuiTextField field) {
        return ((GuiTextFieldAccess) field).celeritasExtra$lineScrollOffset();
    }

    /** Lets Cleanroom draw the IME composition for the field. Plain Forge has no composition to draw. */
    public static void drawTextInput(GuiTextField field, int x, int y) {
        invoke(Ime.DRAW, null, field, x, y);
    }

    private static Class<?> findClass(String name) {
        try {
            return Class.forName(name, false, WindowCompat.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError unavailable) {
            return null;
        }
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... parameters) {
        if (owner == null)
            return null;
        try {
            return owner.getMethod(name, parameters);
        } catch (NoSuchMethodException | LinkageError unavailable) {
            return null;
        }
    }

    private static Object invoke(Method method, Object target, Object... arguments) {
        if (method == null)
            return null;
        try {
            return method.invoke(target, arguments);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot call " + method, failure);
        }
    }

    /**
     * A handle typed {@code (Object)boolean} for a public no-argument predicate, or null. Unlike
     * {@link Method#invoke}, an exact call on a constant handle needs no argument array and inlines like a
     * direct call.
     */
    static MethodHandle predicate(Method method) {
        if (method == null || method.getParameterCount() != 0
            || method.getReturnType() != boolean.class && method.getReturnType() != Boolean.class)
            return null;
        try {
            return MethodHandles.publicLookup().unreflect(method)
                .asType(MethodType.methodType(boolean.class, Object.class));
        } catch (IllegalAccessException unavailable) {
            return null;
        }
    }

    static boolean call(MethodHandle predicate, Object target) {
        try {
            return (boolean) predicate.invokeExact(target);
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Throwable failure) {
            throw new IllegalStateException("Cannot call " + predicate, failure);
        }
    }

    private static Object read(Field field) {
        try {
            return field.get(null);
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException("Cannot read " + field, failure);
        }
    }

    /** Cleanroom's borderless preference, which makes its Display use a borderless window for fullscreen. */
    private static final class Borderless {

        private static final Field PREFERENCE = findPreference();
        // Cleanroom adds ConfigManager.sync(Class); Forge only syncs by Mod ID.
        private static final Method SYNC = findMethod(ConfigManager.class, "sync", Class.class);

        private static Field findPreference() {
            Class<?> config = findClass("net.minecraftforge.common.ForgeEarlyConfig");
            if (config == null)
                return null;
            try {
                return config.getField("WINDOW_BORDERLESS_REPLACES_FULLSCREEN");
            } catch (NoSuchFieldException unavailable) {
                return null;
            }
        }

    }

    private static final class Sdl {

        private static final Method WINDOW = findMethod(findClass("com.cleanroommc.client.sdl.SDL"), "window");
        private static final Class<?> VIDEO = findClass("org.lwjgl.sdl.SDLVideo");
        private static final Method GET_INTERVAL = findMethod(VIDEO, "SDL_GL_GetSwapInterval", IntBuffer.class);
        private static final Method SET_INTERVAL = findMethod(VIDEO, "SDL_GL_SetSwapInterval", int.class);
        private static final MethodHandle WINDOW_HANDLE = windowHandle();
        private static final MethodHandle MINIMIZED = predicate(windowMethod("minimized"));
        private static final MethodHandle HIDDEN = predicate(windowMethod("hidden"));
        private static final boolean WINDOW_STATE = WINDOW_HANDLE != null && MINIMIZED != null && HIDDEN != null;

        private static Object window() {
            try {
                return (Object) WINDOW_HANDLE.invokeExact();
            } catch (RuntimeException | Error failure) {
                throw failure;
            } catch (Throwable failure) {
                throw new IllegalStateException("Cannot get the SDL window", failure);
            }
        }

        private static MethodHandle windowHandle() {
            if (WINDOW == null || WINDOW.getParameterCount() != 0)
                return null;
            try {
                return MethodHandles.publicLookup().unreflect(WINDOW).asType(MethodType.methodType(Object.class));
            } catch (IllegalAccessException unavailable) {
                return null;
            }
        }

        private static Method windowMethod(String name) {
            return WINDOW == null ? null : findMethod(WINDOW.getReturnType(), name);
        }

    }

    private static final class Ime {

        private static final Class<?> HOOKS = findClass("com.cleanroommc.client.sdl.SDLHooks");
        private static final Method COMPOSING = findMethod(HOOKS, "composing");
        private static final Method DRAW = findMethod(HOOKS, "textFieldDraw", GuiTextField.class, int.class, int.class);

    }

}
