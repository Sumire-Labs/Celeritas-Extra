/*
 * Copyright (c) 2026 Pepelys
 * Copyright (c) 2026 Sumire Labs
 * SPDX-License-Identifier: LGPL-3.0-only
 */

package com.sumirelabs.celeritasextra.client.gui;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.embeddedt.embeddium.impl.gui.frame.AbstractFrame;
import org.embeddedt.embeddium.impl.gui.frame.tab.Tab;
import org.embeddedt.embeddium.impl.gui.frame.tab.TabFrame;
import org.embeddedt.embeddium.impl.gui.framework.*;
import org.embeddedt.embeddium.impl.util.Dim2i;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.taumc.celeritas.api.options.OptionIdentifier;
import org.taumc.celeritas.api.options.control.*;
import org.taumc.celeritas.api.options.structure.*;

import com.sumirelabs.celeritasextra.client.CeleritasExtraClientMod;
import com.sumirelabs.celeritasextra.mixin.options_search.MixinOptionsController;
import com.sumirelabs.celeritasextra.mixin.options_search.MixinSliderScroll;
import com.sumirelabs.celeritasextra.mixin.options_search.TabFrameAccess;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises Celeritas's real TabFrame/OptionPageFrame builders without an OpenGL window. */
class OptionsGuiIntegrationTest {

    @Test
    void nestedSectionsFoldOnlyTheirRowsAndSearchRevealsHiddenPendingValues() {
        var option = new TestOption("Red", "Color channel");
        option.setValue(9);
        var parent = new OptionSections.Section("test/colors", TextComponent.literal("Colors"), true, true, null);
        var child = new OptionSections.Section("test/colors/fps", TextComponent.literal("FPS color"), true, true,
            parent);
        var group = OptionSections.annotate(OptionGroup.createBuilder().add(option).build(), child);
        var page = new OptionPage(OptionIdentifier.create("test", "colors"), TextComponent.literal("HUD"),
            List.of(group));
        var state = new OptionsCollapseState();
        var closed = com.sumirelabs.celeritasextra.client.gui.rso.frame.PageLayout.create(page, o -> true, null, state,
            false);
        assertEquals(1, closed.rows().size());
        assertNull(closed.rows().getFirst().option());
        state.toggleGroup(parent);
        var children = com.sumirelabs.celeritasextra.client.gui.rso.frame.PageLayout.create(page, o -> true, null,
            state, false);
        assertEquals(2, children.rows().size());
        assertTrue(children.rows().stream().noneMatch(row -> row.option() != null));
        state.toggleGroup(child);
        var open = com.sumirelabs.celeritasextra.client.gui.rso.frame.PageLayout.create(page, o -> true, null, state,
            false);
        assertEquals(List.of(option), open.rows().stream().map(row -> row.option()).filter(Objects::nonNull).toList());
        state.toggleGroup(parent);
        var search = com.sumirelabs.celeritasextra.client.gui.rso.frame.PageLayout.create(page, o -> true, null, state,
            true);
        assertEquals(1, search.rows().stream().filter(row -> row.option() != null).count());
        assertTrue(state.groupCollapsed(parent));
        assertEquals(9, option.getValue());
        assertTrue(option.hasChanged());
    }

    @Test
    void sectionHeaderUsesTheRootRebuildCallbackWithoutChangingAnyOption() {
        var option = new TestOption("Red", "Color channel");
        var section = new OptionSections.Section("test/fold", TextComponent.literal("Color"), true, true, null);
        var group = OptionSections.annotate(OptionGroup.createBuilder().add(option).build(), section);
        var page = new OptionPage(OptionIdentifier.create("test", "fold"), TextComponent.literal("HUD"),
            List.of(group));
        var state = new OptionsCollapseState();
        var rebuilds = new AtomicInteger();
        var frame = OptionActionFrame.createRso(new Dim2i(10, 30, 200, 100), page, o -> true, new AtomicReference<>(0),
            state, false, rebuilds::incrementAndGet);
        assertTrue(frame.mouseClicked(new TestInteractionContext() {
        }, 20, 39, 0));
        assertFalse(state.groupCollapsed(section));
        assertEquals(1, rebuilds.get());
        assertEquals(3, option.getValue());
    }

    @Test
    void rsoSearchIndexesParentSectionNamesAndIncludesFoldedOptions() throws Exception {
        var option = new TestOption("Red", "Channel");
        var section = new OptionSections.Section("test/color-search", TextComponent.literal("Tint palette"), true, true,
            null);
        var group = OptionSections.annotate(OptionGroup.createBuilder().add(option).build(), section);
        var page = new OptionPage(OptionIdentifier.create("test", "color_search"), TextComponent.literal("HUD"),
            List.of(group));
        var controller = controller(List.of(page));
        assertTrue(controls(filteredFrame(controller)).isEmpty());
        controller.celeritasExtra$search("tint palette");
        assertEquals(List.of(option),
            controls(filteredFrame(controller)).stream().map(ControlElement::getOption).toList());
        controller.celeritasExtra$search("");
        assertTrue(controls(filteredFrame(controller)).isEmpty());
    }

    @Test
    void customAddonControlsRetainTheirRenderingAndCallbacksInsideRsoRows() {
        var clicks = new AtomicInteger();
        var colors = new ArrayList<Integer>();
        var option = new TestOption("Custom add-on", "Original tooltip") {

            @Override
            public Control<Integer> getControl() {
                TestOption owner = this;
                return new Control<>() {

                    public Option<Integer> getOption() {
                        return owner;
                    }
                    public int getMaxWidth() {
                        return 30;
                    }
                    public ControlElement<Integer> createElement(Dim2i bounds) {
                        return new ControlElement<>(owner, bounds) {

                            @Override
                            public void render(DrawContext context, int x, int y, float delta) {
                                context.fill(bounds.x(), bounds.y(), bounds.getLimitX(), bounds.getLimitY(),
                                    0xFFAA0000);
                            }
                            @Override
                            public boolean mouseClicked(InteractionContext c, double x, double y, int button) {
                                if (button != 0 || !bounds.containsCursor(x, y))
                                    return false;
                                clicks.incrementAndGet();
                                owner.setValue(5);
                                return true;
                            }

                        };
                    }

                };
            }

        };
        var prefs = CeleritasExtraClientMod.options().extraSettings;
        prefs.showUndoButton = false;
        prefs.showResetButton = false;
        var row = new OptionActionElement<>(option, new Dim2i(10, 20, 200, 18));
        var drawing = (DrawContext) Proxy.newProxyInstance(DrawContext.class.getClassLoader(),
            new Class[]{DrawContext.class}, (p, m, a) -> {
                if (m.getName().equals("fill"))
                    colors.add((Integer) a[4]);
                return m.getReturnType() == int.class ? 0 : null;
            });
        row.render(drawing, 30, 25, 0);
        assertEquals(List.of(0xFFAA0000), colors, "Custom status backgrounds must not be replaced by RSO's theme");
        assertTrue(row.mouseClicked(new TestInteractionContext() {
        }, 30, 25, 0));
        assertEquals(1, clicks.get());
        assertEquals(5, option.getValue());
    }

    @Test
    void duplicateAddonPageNamesKeepSelectionByIdentifierAcrossRebuilds() throws Exception {
        var one = page("one", new TestOption("One", ""));
        var two = page("two", new TestOption("Two", ""));
        var first = new OptionPage(one.getId(), TextComponent.literal("Settings"), one.getGroups());
        var second = new OptionPage(two.getId(), TextComponent.literal("Settings"), two.getGroups());
        var controller = controller(List.of(first, second));
        var frame = (CollapsibleTabFrame) filteredFrame(controller);
        assertTrue(frame.selectTab(second.getId()));
        assertEquals("Two", controls(frame).getFirst().getOption().getName().toString());
        assertEquals("Two", controls(filteredFrame(controller)).getFirst().getOption().getName().toString());
    }

    @Test
    void inactiveNativeAndRsoFramesNeverOverwriteTheActivePageScrollOffset() throws Exception {
        var options = java.util.stream.IntStream.range(0, 30).mapToObj(i -> new TestOption("Long " + i, ""))
            .toArray(TestOption[]::new);
        var controller = controller(List.of(page("long", options), page("short", new TestOption("Short", ""))));
        var offsetField = MixinOptionsController.class.getDeclaredField("optionPageScrollBarOffset");
        offsetField.setAccessible(true);
        @SuppressWarnings("unchecked")
        var offset = (AtomicReference<Integer>) offsetField.get(controller);
        offset.set(60);
        var save = MixinOptionsController.class.getDeclaredMethod("celeritasExtra$savePageOffset", Dim2i.class,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable.class);
        save.setAccessible(true);
        save.invoke(controller, new Dim2i(0, 30, 400, 200), null);
        offset.set(0); // Simulate the native inactive-page warm-up before our return hook.
        filteredFrame(controller);
        assertEquals(60, offset.get());
    }

    @Test
    void rsoTooltipDrawsWithoutAViewportScissorAndClearsWhenTheHoveredRowDisappears() throws Exception {
        var option = new TestOption("Tooltip", "Original add-on description");
        var row = option.getControl().createElement(new Dim2i(10, 210, 200, 18));
        var tooltip = new com.sumirelabs.celeritasextra.client.gui.rso.frame.OptionTooltipController();
        tooltip.update(row);
        var started = tooltip.getClass().getDeclaredField("started");
        started.setAccessible(true);
        started.setLong(tooltip, System.nanoTime() - 600_000_000L);
        var calls = new ArrayList<String>();
        var context = (DrawContext) Proxy.newProxyInstance(DrawContext.class.getClassLoader(),
            new Class[]{DrawContext.class}, (p, m, a) -> {
                calls.add(m.getName());
                return switch (m.getName()) {
                    case "split" -> List.of(a[0]);
                    case "extractString", "substrByWidth" -> a[0].toString();
                    case "getStringWidth" -> 100;
                    case "lineHeight" -> 9;
                    default -> m.getReturnType() == int.class ? 0 : null;
                };
            });
        tooltip.render(context, page("tooltips", option), new Dim2i(10, 30, 200, 100), 180);
        assertTrue(calls.contains("fill") && calls.contains("drawBorder") && calls.contains("drawString"));
        assertFalse(calls.contains("enableScissor"), "Tooltip must render after the scrolled content's scissor ends");
        calls.clear();
        tooltip.update(null);
        tooltip.render(context, page("tooltips", option), new Dim2i(10, 30, 200, 100), 180);
        assertTrue(calls.isEmpty());
    }

    private Field configField;
    private Object previousConfig;

    @BeforeEach
    void initializeActionPreferences() throws Exception {
        configField = CeleritasExtraClientMod.class.getDeclaredField("CONFIG");
        configField.setAccessible(true);
        previousConfig = configField.get(null);
        configField.set(null, new CeleritasExtraGameOptions());
    }

    @AfterEach
    void restoreActionPreferences() throws Exception {
        configField.set(null, previousConfig);
    }

    @Test
    void hidingEachActionKeepsTheOtherActionAndRestoresControlWidth() throws Exception {
        var option = OptionDefaults.register(new TestOption("Distance", ""), 0);
        var settings = CeleritasExtraClientMod.options().extraSettings;
        var context = new TestInteractionContext() {
        };
        settings.showUndoButton = false;
        option.setValue(9);
        var resetOnly = new OptionActionElement<>(option, new Dim2i(0, 0, 200, 18));
        assertTrue(resetOnly.mouseClicked(context, 190, 9, 0));
        assertEquals(0, option.getValue(), "Remaining Reset button must not invoke Undo");
        settings.showUndoButton = true;
        settings.showResetButton = false;
        option.setValue(9);
        var undoOnly = new OptionActionElement<>(option, new Dim2i(0, 0, 200, 18));
        assertTrue(undoOnly.mouseClicked(context, 190, 9, 0));
        assertEquals(3, option.getValue(), "Remaining Undo button must not reset to defaults");
        option.setValue(9);
        settings.showUndoButton = false;
        var hidden = undoOnly;
        hidden.isMouseOver(10, 9);
        for (String name : List.of("undo", "reset")) {
            var field = OptionActionElement.class.getDeclaredField(name);
            field.setAccessible(true);
            assertNull(field.get(hidden));
        }
        var field = OptionActionElement.class.getDeclaredField("control");
        field.setAccessible(true);
        assertEquals(200, ((ControlElement<?>) field.get(hidden)).getDimensions().width());
        assertTrue(hidden.mouseClicked(context, 190, 9, 0));
        assertEquals(12, option.getValue(), "Former action area must belong to the native slider");
    }

    @Test
    void addonStorageDefaultsWorkThroughAnAvailabilityWrapperWithoutChangingLiveData() {
        class Data {

            int amount;
            Data(int amount) {
                this.amount = amount;
            }

        }
        var storage = new DefaultOptionStorage<Data>() {

            final Data live = new Data(3);
            public Data getData() {
                return live;
            }
            public Data getDefaultData() {
                return new Data(0);
            }
            public void save() {}

        };
        class Bound extends TestOption
            implements
                com.sumirelabs.celeritasextra.mixin.options_search.OptionBindingAccess {

            Bound() {
                super("Add-on", "");
            }
            public OptionStorage<?> getStorage() {
                return storage;
            }
            public org.taumc.celeritas.api.options.binding.OptionBinding<?, ?> celeritasExtra$binding() {
                return new org.taumc.celeritas.api.options.binding.OptionBinding<Data, Integer>() {

                    public void setValue(Data data, Integer value) {
                        data.amount = value;
                    }
                    public Integer getValue(Data data) {
                        return data.amount;
                    }

                };
            }

        }
        var bound = new Bound();
        var wrapper = new TestOption("Wrapped add-on", "") {

            public OptionStorage<?> getStorage() {
                return storage;
            }
            public Control<Integer> getControl() {
                return bound.getControl();
            }
            public Integer getValue() {
                return bound.getValue();
            }
            public void setValue(Integer value) {
                bound.setValue(value);
            }
            public boolean hasChanged() {
                return bound.hasChanged();
            }

        };
        assertTrue(OptionDefaults.known(wrapper));
        OptionDefaults.reset(wrapper);
        assertEquals(0, bound.getValue());
        assertEquals(3, storage.getData().amount);
    }

    @Test
    void thirdPartyDefaultCapabilityUsesTheProvidersCurrentDefault() {
        class Provided extends TestOption implements DefaultValueOption<Integer> {

            int defaultValue = 0;
            Provided() {
                super("External option", "");
            }
            public Integer getDefaultValue() {
                return defaultValue;
            }

        }
        var option = new Provided();
        assertTrue(OptionDefaults.known(option));
        assertTrue(OptionDefaults.canReset(option));
        OptionDefaults.reset(option);
        assertEquals(0, option.getValue());
        assertTrue(option.hasChanged());
        assertFalse(OptionDefaults.canReset(option));
        option.defaultValue = 6;
        OptionDefaults.reset(option);
        assertEquals(6, option.getValue());
        option.reset();
        assertEquals(3, option.getValue());
    }

    @Test
    void rankedSearchSpansPagesAndRetainsOriginalOptions() throws Exception {
        var description = new TestOption("Sky", "Cloud rendering");
        var exact = new TestOption("Cloud", "");
        var partial = new TestOption("Cloud height", "");
        var typo = new TestOption("Cluod", "");
        var controller = controller(List.of(page("first", description, typo), page("second", partial, exact)));
        partial.setValue(9);
        controller.celeritasExtra$search("cloud");
        assertEquals(List.of(description),
            controls(filteredFrame(controller)).stream().map(ControlElement::getOption).toList());
        controller.celeritasExtra$nextSearchResult(false);
        assertEquals(List.of(exact, partial),
            controls(filteredFrame(controller)).stream().map(ControlElement::getOption).toList());
        controller.celeritasExtra$nextSearchResult(false);
        controller.celeritasExtra$nextSearchResult(false);
        assertEquals(List.of(description),
            controls(filteredFrame(controller)).stream().map(ControlElement::getOption).toList());
        assertEquals(3, controller.celeritasExtra$resultCount());
        assertEquals(9, partial.getValue());
        controller.celeritasExtra$search("");
        assertEquals(List.of(description, typo),
            controls(filteredFrame(controller)).stream().map(ControlElement::getOption).toList());
    }

    @Test
    void perOptionUndoAndResetLeaveOtherPendingValuesUntouched() {
        var first = OptionDefaults.register(new TestOption("First", ""), 0);
        var second = new TestOption("Second", "");
        first.setValue(9);
        second.setValue(12);
        var row = new OptionActionElement<>(first, new Dim2i(0, 0, 200, 18));
        var context = new TestInteractionContext() {
        };
        assertTrue(row.mouseClicked(context, 170, 9, 0));
        assertEquals(3, first.getValue(), "Undo returns to the applied value, not the factory default");
        assertEquals(12, second.getValue());
        assertTrue(row.mouseClicked(context, 190, 9, 0));
        assertEquals(0, first.getValue());
        assertTrue(first.hasChanged(), "Reset remains pending until Apply");
        assertEquals(12, second.getValue());
        first.available = false;
        row.mouseClicked(context, 170, 9, 0);
        assertEquals(0, first.getValue());
        assertFalse(OptionDefaults.known(second), "Never guess another mod's defaults");
    }

    @Test
    void actionButtonsReceiveClicksThroughTheNativeScrollableFrame() {
        var option = OptionDefaults.register(new TestOption("Distance", ""), 0);
        option.setValue(9);
        var frame = OptionActionFrame.create(new Dim2i(10, 30, 200, 100), page("actions", option),
            value -> true, new AtomicReference<>(0));
        var context = new TestInteractionContext() {
        };
        assertTrue(frame.mouseClicked(context, 180, 39, 0));
        assertEquals(3, option.getValue());
        assertTrue(frame.mouseClicked(context, 200, 39, 0));
        assertEquals(0, option.getValue());
    }

    @Test
    void pageGroupsHaveOnlyNativeOptionRowsAndKeepPendingValues() throws Exception {
        var sun = new TestOption("Sun", "Render sun");
        var moon = new TestOption("Moon", "Render moon");
        var fog = new TestOption("Fog", "Distance");
        var first = OptionGroup.createBuilder().add(sun).add(moon).build();
        var second = OptionGroup.createBuilder().add(fog).build();
        var page = new OptionPage(OptionIdentifier.create("test", "plain_groups"), TextComponent.literal("Sky"),
            List.of(first, second));
        var controller = controller(List.of(page));
        var frame = filteredFrame(controller);
        var selectedField = CollapsibleTabFrame.class.getDeclaredField("selectedFrame");
        selectedField.setAccessible(true);
        var selected = (AbstractFrame) selectedField.get(frame);
        var body = selected.interactableChildren()
            .filter(child -> child instanceof org.embeddedt.embeddium.impl.gui.frame.OptionPageFrame)
            .map(child -> (org.embeddedt.embeddium.impl.gui.frame.OptionPageFrame) child).findFirst().orElseThrow();
        assertEquals(58, body.getDimensions().height(), "No extra group header rows");
        assertTrue(body.interactableChildren().allMatch(child -> child instanceof ControlElement<?>));
        sun.setValue(9);
        controller.celeritasExtra$search("fog");
        assertTrue(controller.celeritasExtra$hasChanges());
        controller.celeritasExtra$search("");
        assertEquals(3, controls(filteredFrame(controller)).size());
        assertEquals(9, sun.getValue());
    }
    @Test
    void modHeadersCollapseTabsWhileRetainingTheSelectedPage() throws Exception {
        var option = new TestOption("Sun", "Render sun");
        var controller = controller(List.of(page("sky", option), page("fog", new TestOption("Fog", "Distance"))));
        var frame = filteredFrame(controller);
        assertTrue(frame instanceof CollapsibleTabFrame);
        // The native sidebar ScrollableFrame transforms coordinates before dispatch.
        assertTrue(frame.mouseClicked(new TestInteractionContext() {
        }, 10, 35, 0));
        var collapsed = filteredFrame(controller);
        assertEquals(1, controls(collapsed).size(), "The active page remains visible when its mod rail collapses");
        var stateField = MixinOptionsController.class.getDeclaredField("celeritasExtra$collapse");
        stateField.setAccessible(true);
        var state = (OptionsCollapseState) stateField.get(controller);
        assertTrue(state.modCollapsed("test", false));
        controller.celeritasExtra$search("fog");
        assertFalse(state.modCollapsed("test", true));
        assertEquals("Fog", controls(filteredFrame(controller)).getFirst().getOption().getName().toString());
        controller.celeritasExtra$search("");
        assertTrue(state.modCollapsed("test", false));
    }

    private static final DrawContext FONT = (DrawContext) Proxy.newProxyInstance(DrawContext.class.getClassLoader(),
        new Class<?>[]{DrawContext.class}, (proxy, method, args) -> switch (method.getName()) {
            case "extractString", "substrByWidth" -> args[0].toString();
            case "getStringWidth" -> args[0].toString().length() * 6;
            case "lineHeight" -> 9;
            case "split" -> List.of(args[0]);
            case "getFriendlyModName" -> TextComponent.literal(args[0].toString());
            default -> method.getReturnType() == int.class ? 0 : null;
        });

    @Test
    void filteringBuildsNativeFramesAndPreservesHiddenPendingValues() throws Exception {
        var sun = new TestOption("Sun", "Render the sun");
        var moon = new TestOption("Moon", "Render the moon");
        var fog = new TestOption("Fog", "Atmospheric distance");
        var pages = List.of(page("sky", sun, moon), page("fog", fog));
        var controller = controller(pages);
        sun.setValue(8);
        controller.celeritasExtra$search("moon");
        assertEquals(1, controller.celeritasExtra$resultCount());
        assertTrue(controller.celeritasExtra$hasChanges(), "Hidden settings remain pending");
        AbstractFrame frame = filteredFrame(controller);
        assertEquals(List.of(moon), controls(frame).stream().map(ControlElement::getOption).toList());
        assertEquals(8, sun.getValue());
        assertEquals(3, controller.celeritasExtra$optionCount());
        controller.celeritasExtra$search("");
        assertEquals(3, controller.celeritasExtra$resultCount());
        assertEquals(8, sun.getValue());
        pages.stream().flatMap(p -> p.getOptions().stream()).forEach(Option::reset);
        assertFalse(controller.celeritasExtra$hasChanges());
    }

    @Test
    void noResultsBuildsAnEmptyNativeFrameRatherThanThrowing() throws Exception {
        var controller = controller(List.of(page("sky", new TestOption("Sun", "Render sun"))));
        controller.celeritasExtra$search("does not exist");
        assertEquals(0, controller.celeritasExtra$resultCount());
        assertTrue(controls(filteredFrame(controller)).isEmpty());
    }

    @Test
    void shaderPackActionSurvivesFilteringAndOpensItsScreenWithoutBecomingTheSelectedPage() throws Exception {
        var sky = page("sky", new TestOption("Sun", "Render sun"));
        var controller = controller(List.of(sky));
        var opens = new AtomicInteger();
        Tab<?> shader = new Tab<>(OptionIdentifier.create("iris", "shader_packs"),
            TextComponent.literal("Shader Packs"),
            () -> {
                opens.incrementAndGet();
                return false;
            }, null);
        Map<String, List<Tab<?>>> nativeTabs = new LinkedHashMap<>();
        nativeTabs.put("test", List.of(Tab.from(sky, option -> true, new AtomicReference<>(0))));
        nativeTabs.put("iris", List.of(shader));
        AbstractFrame frame = filteredFrame(controller, nativeTabs);
        assertTrue(frame.mouseClicked(new TestInteractionContext() {
        }, 10, 67, 0));
        assertEquals(1, opens.get(), "The retained native callback must open the shader pack screen");
        assertEquals(1, controls(frame).size(), "Opening a separate screen must not replace the selected option page");
        controller.celeritasExtra$search("shader packs");
        frame = filteredFrame(controller, nativeTabs);
        assertEquals(1, controller.celeritasExtra$resultCount(), "Matching action tabs count as search results");
        assertTrue(controls(frame).isEmpty(), "An action-only result has no option controls");
        assertTrue(frame.mouseClicked(new TestInteractionContext() {
        }, 10, 40, 0));
        assertEquals(2, opens.get());
        assertSame(shader, nativeTabs.get("iris").getFirst(), "Filtering must not mutate Celeritas's native tabs");
        controller.celeritasExtra$search("unmatched");
        assertTrue(controls(filteredFrame(controller, nativeTabs)).isEmpty());
        assertEquals(0, controller.celeritasExtra$resultCount());
        controller.celeritasExtra$search("");
        assertEquals(1, controls(filteredFrame(controller, nativeTabs)).size());
    }

    @Test
    void shiftWheelUsesIntervalAndDoesNotChangeDisabledOrUnhoveredSliders() throws Exception {
        var option = new TestOption("Distance", "Blocks");
        var slider = new MixinSliderScroll(option, new Dim2i(0, 0, 200, 20)) {
        };
        set(MixinSliderScroll.class, slider, "min", 0);
        set(MixinSliderScroll.class, slider, "max", 12);
        set(MixinSliderScroll.class, slider, "interval", 3);
        InteractionContext shift = new TestInteractionContext() {

            public boolean isSpecialKeyDown(SpecialKey key) {
                return key == SpecialKey.SHIFT;
            }

        };
        assertFalse(slider.mouseScrolled(new TestInteractionContext() {
        }, 10, 10, 0, 1));
        assertFalse(slider.mouseScrolled(shift, 210, 10, 0, 1));
        assertTrue(slider.mouseScrolled(shift, 10, 10, 0, 1));
        assertEquals(6, option.getValue());
        option.available = false;
        assertFalse(slider.mouseScrolled(shift, 10, 10, 0, 1));
        assertEquals(6, option.getValue());
        option.available = true;
        option.setValue(12);
        assertTrue(slider.mouseScrolled(shift, 10, 10, 0, 1), "Boundary scroll must be consumed");
        assertEquals(12, option.getValue());
        assertEquals(Integer.MAX_VALUE, SliderScroll.adjust(Integer.MAX_VALUE, 0, Integer.MAX_VALUE, 100, 1));
    }

    private static MixinOptionsController controller(List<OptionPage> pages) throws Exception {
        var controller = new MixinOptionsController() {

            public void init(int width, int height) {}

        };
        set(MixinOptionsController.class, controller, "pages", pages);
        set(MixinOptionsController.class, controller, "font", FONT);
        set(MixinOptionsController.class, controller, "optionPageScrollBarOffset", new AtomicReference<>(0));
        set(MixinOptionsController.class, controller, "tabFrameScrollBarOffset", new AtomicReference<>(0));
        set(MixinOptionsController.class, null, "tabFrameSelectedTab", new AtomicReference<TextComponent>());
        return controller;
    }
    private static AbstractFrame filteredFrame(MixinOptionsController controller) throws Exception {
        var pagesField = MixinOptionsController.class.getDeclaredField("pages");
        pagesField.setAccessible(true);
        @SuppressWarnings("unchecked")
        var pages = (List<OptionPage>) pagesField.get(controller);
        Map<String, List<Tab<?>>> tabs = new LinkedHashMap<>();
        for (var page : pages)
            tabs.computeIfAbsent(page.getId().getModId(), ignored -> new ArrayList<>())
                .add(Tab.from(page, option -> true, new AtomicReference<>(0)));
        return filteredFrame(controller, tabs);
    }

    private static AbstractFrame filteredFrame(MixinOptionsController controller, Map<String, List<Tab<?>>> tabs)
        throws Exception {
        Method method = MixinOptionsController.class.getDeclaredMethod("celeritasExtra$filterOptions",
            AbstractFrame.class, Dim2i.class);
        method.setAccessible(true);
        var bounds = new Dim2i(0, 30, 400, 200);
        return (AbstractFrame) method.invoke(controller, new NativeTabs(bounds, tabs), bounds);
    }

    private static final class NativeTabs extends TabFrame implements TabFrameAccess {

        private final Map<String, List<Tab<?>>> tabs;
        private NativeTabs(Dim2i bounds, Map<String, List<Tab<?>>> tabs) {
            super(FONT, bounds, false, tabs, () -> {
            }, new AtomicReference<>(), new AtomicReference<>(0));
            this.tabs = tabs;
        }
        @Override
        public Map<String, List<Tab<?>>> celeritasExtra$nativeTabs() {
            return tabs;
        }

    }
    @SuppressWarnings("unchecked")
    private static List<ControlElement<?>> controls(AbstractFrame frame) throws Exception {
        Field field = AbstractFrame.class.getDeclaredField("controlElements");
        field.setAccessible(true);
        return (List<ControlElement<?>>) field.get(frame);
    }
    private static void set(Class<?> type, Object object, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }
    private static OptionPage page(String id, TestOption... options) {
        var group = OptionGroup.createBuilder();
        for (var option : options)
            group.add(option);
        return new OptionPage(OptionIdentifier.create("test", id), TextComponent.literal(id), List.of(group.build()));
    }
    private static class TestOption implements Option<Integer> {

        private final String name, tooltip;
        private int value = 3;
        private boolean available = true;
        TestOption(String name, String tooltip) {
            this.name = name;
            this.tooltip = tooltip;
        }
        public TextComponent getName() {
            return TextComponent.literal(name);
        }
        public TextComponent getTooltip() {
            return TextComponent.literal(tooltip);
        }
        public OptionImpact getImpact() {
            return OptionImpact.LOW;
        }
        public Control<Integer> getControl() {
            return new SliderControl(this, 0, 12, 3, ControlValueFormatter.number());
        }
        public Integer getValue() {
            return value;
        }
        public void setValue(Integer value) {
            this.value = value;
        }
        public void reset() {
            value = 3;
        }
        public OptionStorage<?> getStorage() {
            return null;
        }
        public boolean isAvailable() {
            return available;
        }
        public boolean hasChanged() {
            return value != 3;
        }
        public void applyChanges() {}
        public Collection<OptionFlag> getFlags() {
            return List.of();
        }

    }

}
