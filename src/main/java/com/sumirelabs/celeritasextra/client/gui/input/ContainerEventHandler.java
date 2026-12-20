/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui.input;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;

import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenAxis;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenDirection;
import com.sumirelabs.celeritasextra.client.gui.navigation.ScreenRectangle;

/**
 * An element with children, routing input the way modern Minecraft's container screens do: a click goes to the
 * child under the cursor and makes it the focused child, drags and the release of a left-button drag go to the
 * focused child, keys and characters go to the focused child, and Tab or arrow keys walk the children through
 * {@link #nextFocusPath}.
 */
public interface ContainerEventHandler extends GuiEventListener {

    List<? extends GuiEventListener> children();

    @Nullable GuiEventListener getFocused();

    /** Makes {@code focused} the focused child, unfocusing the previous one; {@code null} clears it. */
    void setFocused(@Nullable GuiEventListener focused);

    boolean isDragging();

    void setDragging(boolean dragging);

    default Optional<GuiEventListener> getChildAt(double mouseX, double mouseY) {
        for (GuiEventListener child : this.children()) {
            if (child.isMouseOver(mouseX, mouseY)) {
                return Optional.of(child);
            }
        }
        return Optional.empty();
    }

    /** Returns true whenever a child is under the cursor, even if that child ignored the click. */
    @Override
    default boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        Optional<GuiEventListener> target = this.getChildAt(mouseX, mouseY);
        if (target.isEmpty()) {
            return false;
        }
        GuiEventListener child = target.get();
        if (child.mouseClicked(context, mouseX, mouseY, button)) {
            this.setFocused(child);
            if (button == 0) {
                this.setDragging(true);
            }
        }
        return true;
    }

    @Override
    default boolean mouseReleased(InteractionContext context, double mouseX, double mouseY, int button) {
        if (button == 0 && this.isDragging()) {
            this.setDragging(false);
            GuiEventListener focused = this.getFocused();
            if (focused != null) {
                return focused.mouseReleased(context, mouseX, mouseY, button);
            }
        }
        return false;
    }

    @Override
    default boolean mouseDragged(InteractionContext context, double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        GuiEventListener focused = this.getFocused();
        return focused != null && this.isDragging() && button == 0 && focused.mouseDragged(context, mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    default boolean mouseScrolled(InteractionContext context, double mouseX, double mouseY, double deltaX, double deltaY) {
        return this.getChildAt(mouseX, mouseY).filter(child -> child.mouseScrolled(context, mouseX, mouseY, deltaX, deltaY)).isPresent();
    }

    @Override
    default boolean keyPressed(InteractionContext context, KeyInput input) {
        GuiEventListener focused = this.getFocused();
        return focused != null && focused.keyPressed(context, input);
    }

    @Override
    default boolean charTyped(InteractionContext context, char character) {
        GuiEventListener focused = this.getFocused();
        return focused != null && focused.charTyped(context, character);
    }

    /** Lets the focused child move focus inside itself first, then walks this container's children. */
    @Override
    default @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        GuiEventListener focused = this.getFocused();
        if (focused != null) {
            ComponentPath inner = focused.nextFocusPath(event);
            if (inner != null) {
                return ComponentPath.path(this, inner);
            }
        }
        if (event instanceof FocusNavigationEvent.TabNavigation tab) {
            return this.nextTabFocusPath(tab);
        }
        if (event instanceof FocusNavigationEvent.ArrowNavigation arrow) {
            return this.nextArrowFocusPath(arrow);
        }
        return null;
    }

    @Override
    default @Nullable ComponentPath getCurrentFocusPath() {
        GuiEventListener focused = this.getFocused();
        return focused == null ? null : ComponentPath.path(this, focused.getCurrentFocusPath());
    }

    private @Nullable ComponentPath nextTabFocusPath(FocusNavigationEvent.TabNavigation event) {
        List<GuiEventListener> ordered = new ArrayList<>(this.children());
        ordered.sort(Comparator.comparingInt(GuiEventListener::getTabOrderGroup));

        int current = ordered.indexOf(this.getFocused());
        int step = event.forward() ? 1 : -1;
        int index;
        if (current >= 0) {
            index = current + step;
        } else {
            index = event.forward() ? 0 : ordered.size() - 1;
        }

        for (; index >= 0 && index < ordered.size(); index += step) {
            ComponentPath path = ordered.get(index).nextFocusPath(event);
            if (path != null) {
                return ComponentPath.path(this, path);
            }
        }
        return null;
    }

    private @Nullable ComponentPath nextArrowFocusPath(FocusNavigationEvent.ArrowNavigation event) {
        ScreenDirection direction = event.direction();
        GuiEventListener focused = this.getFocused();
        ScreenRectangle origin = focused != null ? focused.getRectangle() : this.getRectangle().getBorder(direction.getOpposite());
        return ComponentPath.path(this, this.nextFocusPathInDirection(origin, direction, focused, event));
    }

    /**
     * Prefers children that share a row or column with {@code origin} and start beyond it, nearest first;
     * falls back to the nearest child whose leading edge lies anywhere ahead.
     */
    private @Nullable ComponentPath nextFocusPathInDirection(ScreenRectangle origin, ScreenDirection direction, @Nullable GuiEventListener excluded, FocusNavigationEvent event) {
        ScreenAxis across = direction.getAxis().orthogonal();
        ScreenDirection acrossPositive = across.getPositive();
        int originStart = origin.getBoundInDirection(direction.getOpposite());
        int originEnd = origin.getBoundInDirection(direction);

        List<GuiEventListener> aligned = new ArrayList<>();
        for (GuiEventListener child : this.children()) {
            if (child == excluded) {
                continue;
            }
            ScreenRectangle rect = child.getRectangle();
            if (!rect.overlapsInAxis(origin, across)) {
                continue;
            }
            int childStart = rect.getBoundInDirection(direction.getOpposite());
            if (direction.isAfter(childStart, originStart)
                || childStart == originStart && direction.isAfter(rect.getBoundInDirection(direction), originEnd)) {
                aligned.add(child);
            }
        }

        Comparator<GuiEventListener> alongDirection = Comparator.comparing(
            (GuiEventListener child) -> child.getRectangle().getBoundInDirection(direction.getOpposite()), direction.coordinateValueComparator());
        Comparator<GuiEventListener> acrossDirection = Comparator.comparing(
            (GuiEventListener child) -> child.getRectangle().getBoundInDirection(acrossPositive.getOpposite()), acrossPositive.coordinateValueComparator());
        aligned.sort(alongDirection.thenComparing(acrossDirection));

        for (GuiEventListener child : aligned) {
            ComponentPath path = child.nextFocusPath(event);
            if (path != null) {
                return path;
            }
        }
        return this.nextFocusPathAheadInDirection(origin, direction, excluded, event);
    }

    private @Nullable ComponentPath nextFocusPathAheadInDirection(ScreenRectangle origin, ScreenDirection direction, @Nullable GuiEventListener excluded, FocusNavigationEvent event) {
        ScreenAxis along = direction.getAxis();
        ScreenAxis across = along.orthogonal();
        int fromAlong = origin.getBoundInDirection(direction);
        int fromAcross = origin.getCenterInAxis(across);

        record Candidate(GuiEventListener child, long distanceSquared) {}
        List<Candidate> ahead = new ArrayList<>();
        for (GuiEventListener child : this.children()) {
            if (child == excluded) {
                continue;
            }
            ScreenRectangle rect = child.getRectangle();
            int toAlong = rect.getBoundInDirection(direction.getOpposite());
            int toAcross = rect.getCenterInAxis(across);
            if (direction.isAfter(toAlong, fromAlong)) {
                long dAlong = toAlong - fromAlong;
                long dAcross = toAcross - fromAcross;
                ahead.add(new Candidate(child, dAlong * dAlong + dAcross * dAcross));
            }
        }
        ahead.sort(Comparator.comparingLong(Candidate::distanceSquared));

        for (Candidate candidate : ahead) {
            ComponentPath path = candidate.child().nextFocusPath(event);
            if (path != null) {
                return path;
            }
        }
        return null;
    }

}
