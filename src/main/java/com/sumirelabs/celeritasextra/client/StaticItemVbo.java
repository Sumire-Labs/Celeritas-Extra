/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.client.renderer.vertex.VertexFormat;

/** Draws the vanilla ITEM layout from a resident VBO. */
final class StaticItemVbo {

    private static final int STRIDE = 28;
    private static final List<?> ITEM_ELEMENTS = List.of(DefaultVertexFormats.POSITION_3F,
        DefaultVertexFormats.COLOR_4UB, DefaultVertexFormats.TEX_2F, DefaultVertexFormats.NORMAL_3B,
        DefaultVertexFormats.PADDING_1B);

    private final VertexBuffer vertices;
    private final int vao;

    private StaticItemVbo(VertexBuffer vertices, int vao) {
        this.vertices = vertices;
        this.vao = vao;
    }

    static boolean supports(VertexFormat format) {
        return OpenGlHelper.vboSupported && format == DefaultVertexFormats.ITEM && format.getSize() == STRIDE
            && format.getElements().equals(ITEM_ELEMENTS) && supportsClientArrays();
    }

    private static final Pattern GL_VERSION = Pattern.compile("(\\d+)\\.(\\d+)");
    private static Boolean clientArrays;

    /** VAOs plus legacy client arrays: OpenGL 3.0+ in a context that still has the fixed-function API. */
    private static boolean supportsClientArrays() {
        if (clientArrays == null)
            clientArrays = detectClientArrays(GL11.glGetString(GL11.GL_VERSION));
        return clientArrays;
    }

    // Uses only GL11 queries, which Forge's LWJGL 2 and Cleanroom's LWJGL 3 both provide.
    private static boolean detectClientArrays(String version) {
        Matcher matcher = version == null ? null : GL_VERSION.matcher(version);
        if (matcher == null || !matcher.find())
            return false;
        int major = Integer.parseInt(matcher.group(1));
        int minor = Integer.parseInt(matcher.group(2));
        if (major < 3)
            return false;
        if (major > 3 || minor >= 2)
            return (GL11.glGetInteger(GL32.GL_CONTEXT_PROFILE_MASK) & GL32.GL_CONTEXT_COMPATIBILITY_PROFILE_BIT) != 0;
        if (minor == 1) {
            String extensions = GL11.glGetString(GL11.GL_EXTENSIONS);
            return extensions != null && extensions.contains("GL_ARB_compatibility");
        }
        return (GL11.glGetInteger(GL30.GL_CONTEXT_FLAGS) & GL30.GL_CONTEXT_FLAG_FORWARD_COMPATIBLE_BIT) == 0;
    }

    static StaticItemVbo upload(int[] data) {
        // A garbage-collected direct buffer: LWJGL 2 has no explicit allocator like LWJGL 3's MemoryUtil.
        var bytes = BufferUtils.createByteBuffer(data.length * Integer.BYTES);
        bytes.asIntBuffer().put(data);
        var vbo = new VertexBuffer(DefaultVertexFormats.ITEM);
        int previous = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int vao = GL30.glGenVertexArrays();
        boolean ready = false;
        GL11.glPushClientAttrib(GL11.GL_CLIENT_VERTEX_ARRAY_BIT);
        try {
            if (vao == 0)
                return null;
            vbo.bufferData(bytes);
            GL30.glBindVertexArray(vao);
            vbo.bindBuffer();
            if (GL15.glGetBufferParameteri(GL15.GL_ARRAY_BUFFER, GL15.GL_BUFFER_SIZE) != bytes.remaining())
                return null;
            configureArrays();
            ready = true;
            return new StaticItemVbo(vbo, vao);
        } finally {
            GL30.glBindVertexArray(previous);
            GL11.glPopClientAttrib();
            if (!ready) {
                GL30.glDeleteVertexArrays(vao);
                vbo.deleteGlBuffers();
            }
        }
    }

    void draw() {
        int previous = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        GL30.glBindVertexArray(vao);
        try {
            vertices.drawArrays(GL11.GL_QUADS);
        } finally {
            GL30.glBindVertexArray(previous);
            GlStateManager.resetColor();
        }
    }

    void delete() {
        GL30.glDeleteVertexArrays(vao);
        vertices.deleteGlBuffers();
    }

    private static void configureArrays() {
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0);
        GlStateManager.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 12);
        GlStateManager.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, 16);
        GL11.glNormalPointer(GL11.GL_BYTE, STRIDE, 24L);
        GlStateManager.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GlStateManager.glEnableClientState(GL11.GL_COLOR_ARRAY);
        GlStateManager.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GlStateManager.glEnableClientState(GL11.GL_NORMAL_ARRAY);
    }

}
