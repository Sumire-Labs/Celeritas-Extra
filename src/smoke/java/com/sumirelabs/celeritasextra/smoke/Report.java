/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Writes results.tsv: one line per option test (TEST), targeted check (CHECK), environment note (INFO), or problem
 * (PROBLEM). Every line is flushed immediately so a crash keeps everything written before it.
 */
final class Report {

    private final PrintWriter out;
    private int problems;

    Report(File file) throws IOException {
        out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8), true);
        out.println(String.join("\t", "kind", "index", "scene", "subject", "from", "to", "flags", "available",
            "effect%", "noise%", "maxCell%", "glErrors", "detail", "image"));
    }

    void test(int index, String scene, String subject, Object from, Object to, String flags, boolean available,
        Shots.Diff effect, Shots.Diff noise, String glErrors, String detail, String image) {
        line("TEST", String.valueOf(index), scene, subject, String.valueOf(from), String.valueOf(to), flags,
            String.valueOf(available), percent(effect.changed), percent(noise.changed), percent(effect.maxCell),
            glErrors, detail, image);
    }

    void check(String scene, String subject, String verdict, String detail) {
        line("CHECK", "", scene, subject, "", "", "", "", "", "", "", "", verdict + ": " + detail, "");
        SmokeTestMod.LOGGER.info("CHECK {} {} -> {}: {}", scene, subject, verdict, detail);
    }

    void info(String subject, String detail) {
        line("INFO", "", "", subject, "", "", "", "", "", "", "", "", detail, "");
    }

    void problem(String detail) {
        problems++;
        line("PROBLEM", "", "", "", "", "", "", "", "", "", "", "", detail, "");
        SmokeTestMod.LOGGER.warn("PROBLEM {}", detail);
    }

    int problems() {
        return problems;
    }

    void close() {
        out.close();
    }

    private void line(String... columns) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < columns.length; i++) {
            if (i > 0) {
                builder.append('\t');
            }
            builder.append(columns[i] == null ? "" : columns[i].replace('\t', ' ').replace('\n', ' '));
        }
        out.println(builder);
    }

    private static String percent(double fraction) {
        return String.format(Locale.ROOT, "%.3f", fraction * 100.0);
    }

}
