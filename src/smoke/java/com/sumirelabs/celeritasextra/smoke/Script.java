/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.smoke;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;

/**
 * A queue of steps driven by client ticks. Steps added while a step runs are inserted right after it, so a step can
 * expand into sub-steps.
 */
final class Script {

    interface Step {

        /** Returns true when the step is finished. */
        boolean tick() throws Exception;

    }

    private final Deque<Step> queue = new ArrayDeque<>();
    private final Report report;
    private List<Step> inserted;

    Script(Report report) {
        this.report = report;
    }

    boolean isEmpty() {
        return queue.isEmpty();
    }

    void add(Step step) {
        if (inserted != null) {
            inserted.add(step);
        } else {
            queue.addLast(step);
        }
    }

    void run(Runnable action) {
        add(() -> {
            action.run();
            return true;
        });
    }

    void waitTicks(int ticks) {
        int[] left = {ticks};
        add(() -> left[0]-- <= 0);
    }

    /** Waits for a number of ticks computed when the wait starts. */
    void waitTicks(IntSupplier ticks) {
        int[] left = {Integer.MIN_VALUE};
        add(() -> {
            if (left[0] == Integer.MIN_VALUE) {
                left[0] = ticks.getAsInt();
            }
            return left[0]-- <= 0;
        });
    }

    void waitUntil(String what, BooleanSupplier condition, int timeoutTicks) {
        int[] left = {timeoutTicks};
        add(() -> {
            if (condition.getAsBoolean()) {
                return true;
            }
            if (--left[0] <= 0) {
                report.problem("Timed out waiting for " + what);
                return true;
            }
            return false;
        });
    }

    /** Runs an action on the integrated server thread and waits for it. */
    void server(String what, Consumer<MinecraftServer> action) {
        Object[] future = {null};
        add(() -> {
            MinecraftServer server = Minecraft.getMinecraft().getIntegratedServer();
            if (server == null) {
                report.problem(what + ": no integrated server");
                return true;
            }
            if (future[0] == null) {
                future[0] = server.addScheduledTask(() -> action.accept(server));
                return false;
            }
            Future<?> pending = (Future<?>) future[0];
            if (!pending.isDone()) {
                return false;
            }
            try {
                pending.get();
            } catch (ExecutionException exception) {
                report.problem(what + " failed: " + exception.getCause());
                SmokeTestMod.LOGGER.error("{} failed", what, exception.getCause());
            }
            return true;
        });
    }

    void tick() {
        for (int guard = 0; guard < 2000 && !queue.isEmpty(); guard++) {
            Step step = queue.peekFirst();
            inserted = new ArrayList<>();
            boolean done;
            try {
                done = step.tick();
            } catch (Throwable throwable) {
                report.problem("Step failed: " + throwable);
                SmokeTestMod.LOGGER.error("Smoke test step failed", throwable);
                done = true;
            }
            List<Step> added = inserted;
            inserted = null;
            if (done) {
                queue.pollFirst();
            }
            for (int i = added.size() - 1; i >= 0; i--) {
                queue.addFirst(added.get(i));
            }
            if (!done) {
                return;
            }
        }
    }

}
