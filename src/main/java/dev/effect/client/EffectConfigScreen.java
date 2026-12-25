package dev.effect.client;

import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * One combined graphics/performance screen. Vanilla {@link OptionInstance}
 * values keep their vanilla behavior, but each option is wrapped in Effect's
 * own widgets: toggles, sliders with paired numeric fields and cycle buttons,
 * so no vanilla blue-gray buttons appear in the list.
 */
public class EffectConfigScreen extends VideoSettingsScreen {
    /** The header the restart-required warning is attached to (Effect's own header). */
    private LinearLayout effect$header;
    private StringWidget effect$restartWarning;
    private final Screen parentScreen;
    /** Bit set of settings that are baked into chunk meshes, taken when the screen opened. */
    private final int bakedAtOpen;
    private final Map<Tab, EffectButton> tabButtons = new EnumMap<>(Tab.class);
    private Tab currentTab = Tab.GENERAL;
    private EditBox searchBox;
    private String searchQuery = "";
    private boolean searchActive = false;

    private static final Component RESTART_REQUIRED_COMPONENT = Component.translatable("options.restartRequired").withColor(-2142128);

    /** Screen code reads EffectConfig.get() fresh at call time. */
    private static EffectConfig cfg() {
        return EffectConfig.get();
    }

    public EffectConfigScreen(Screen parent) {
        super(parent, Minecraft.getInstance(), Minecraft.getInstance().options);
        this.parentScreen = parent;
        this.layout.setHeaderHeight(110);
        this.bakedAtOpen = bakedSnapshot();
    }

    /**
     * Settings that are read while chunk meshes are built (transparent water,
     * connected glass, dynamic light, glowing ores). Changing them only shows
     * up after the affected sections are rebuilt.
     */
    private static int bakedSnapshot() {
        EffectConfig c = cfg();
        int bits = 0;
        if (c.transparentWater) bits |= 1;
        if (c.connectedGlass) bits |= 2;
        if (c.dynamicLights) bits |= 4;
        if (c.glowingOres) bits |= 8;
        return bits;
    }

    /**
     * No dark overlay on this screen (user request): only the vanilla menu
     * blur runs - the world behind stays fully visible and bright.
     */
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        this.extractBlurredBackground(graphics);
    }

    @Override
    protected void addTitle() {
        LinearLayout header = this.layout.addToHeader(LinearLayout.vertical().spacing(4));
        this.effect$header = header;
        header.addChild(new StringWidget(this.title, this.font), LayoutSettings::alignHorizontallyCenter);

        // Two rows of buttons (3 + 2): a single row of five overflows the
        // minimum scaled width (320px) and cuts off the rightmost tabs.
        Tab[][] rows = {
                {Tab.GENERAL, Tab.QUALITY, Tab.PHYSICS_SHADOWS},
                {Tab.EFFECT, Tab.ADVANCED}
        };
        for (Tab[] row : rows) {
            LinearLayout tabs = LinearLayout.horizontal().spacing(4);
            for (Tab tab : row) {
                EffectButton button = new EffectButton(
                        0, 0, 100, 20, Component.literal(tab.label), pressed -> this.selectTab(tab)
                );
                this.tabButtons.put(tab, button);
                tabs.addChild(button);
            }
            header.addChild(tabs, LayoutSettings::alignHorizontallyCenter);
        }

        this.searchBox = new EditBox(this.font, 0, 0, 200, 18, Component.literal("Search options"));
        this.searchBox.setHint(Component.literal("Search options..."));
        this.searchBox.setResponder(this::applySearch);
        header.addChild(this.searchBox, LayoutSettings::alignHorizontallyCenter);

        this.updateTabButtons();
    }

    @Override
    protected void addContents() {
        EffectOptionsList effectList = new EffectOptionsList(this.minecraft, this.width, this);
        this.list = this.layout.addToContents(effectList);
        this.addOptions();
    }

    /**
     * Vanilla tick() would create the restart-required warning inside its own
     * (never attached on this screen) header layout and render it at (0,0).
     * Keep the same behaviour against this screen's own header instead — the
     * widget is created on first demand and repositioned via the layout.
     */
    @Override
    public void tick() {
        boolean restartRequired = this.options.isRestartRequiredToApplyVideoSettings();
        if (restartRequired && this.effect$restartWarning == null && this.effect$header != null) {
            this.effect$restartWarning = new StringWidget(RESTART_REQUIRED_COMPONENT, this.font);
            this.effect$header.addChild(this.effect$restartWarning, LayoutSettings::alignHorizontallyCenter);
            this.addRenderableWidget(this.effect$restartWarning);
            this.repositionElements();
        } else if (this.effect$restartWarning != null) {
            boolean wasVisible = this.effect$restartWarning.visible;
            this.effect$restartWarning.visible = restartRequired;
            if (wasVisible != restartRequired) {
                this.repositionElements();
            }
        }
    }

    /**
     * Rebuild the current tab from the current option values — invoked by
     * vanilla (GraphicsPreset.apply / setGraphicsPresetToCustom), so the
     * Effect rows always track the options. The vanilla list reset is kept.
     */
    @Override
    public void resetOption(OptionInstance<?> option) {
        super.resetOption(option);
        this.rebuildCurrentList();
    }

    private void rebuildCurrentList() {
        if (this.list instanceof EffectOptionsList effectList) {
            effectList.applyUnsavedChanges();
            effectList.clearForTab();
        }
        if (this.searchActive) {
            // Search mode: re-render matching rows across every tab.
            Tab saved = this.currentTab;
            for (Tab tab : Tab.values()) {
                this.currentTab = tab;
                this.addOptions();
            }
            this.currentTab = saved;
        } else {
            this.addOptions();
        }
        this.updateTabButtons();
    }

    @Override
    protected void addFooter() {
        LinearLayout footer = LinearLayout.horizontal().spacing(8);
        footer.addChild(new EffectButton(0, 0, 150, 20, CommonComponents.GUI_DONE, pressed -> this.onClose()));
        footer.addChild(new EffectButton(0, 0, 150, 20, Component.literal("Vanilla graphics"), pressed -> {
            cfg().save();
            this.minecraft.gui.setScreen(new VideoSettingsScreen(this.lastScreen, this.minecraft, this.options));
        }));
        this.layout.addToFooter(footer);
    }

    @Override
    protected void addOptions() {
        // In search mode the list is a flat, cross-tab result set (no headers).
        if (!this.searchActive) {
            this.list.addHeader(Component.literal(this.currentTab.label));
        }
        switch (this.currentTab) {
            case GENERAL -> this.addGeneralOptions();
            case QUALITY -> this.addQualityOptions();
            case PHYSICS_SHADOWS -> this.addPhysicsShadowOptions();
            case EFFECT -> this.addEffectOptions();
            case ADVANCED -> this.addAdvancedOptions();
        }
    }

    private void addGeneralOptions() {
        this.addOption(this.options.framerateLimit());
        this.addOption(this.options.enableVsync());
        this.addOption(this.options.inactivityFpsLimit());
        this.addOption(this.options.guiScale());
        this.addOption(this.options.gamma());
        this.addFullscreenOptions();
    }

    /**
     * Fullscreen display settings that vanilla owns exactly the same way.
     * The resolution picker is the one custom vanilla option; everything else
     * is a plain vanilla boolean that Effect renders as a toggle.
     */
    private void addFullscreenOptions() {
        Window window = this.minecraft.getWindow();
        Monitor monitor = window.findBestMonitor();
        int initialValue;
        if (monitor == null) {
            initialValue = -1;
        } else {
            initialValue = window.getPreferredFullscreenVideoMode().map(monitor::indexOfMode).orElse(-1);
        }
        OptionInstance<Integer> fullscreenOption = new OptionInstance<>(
            "options.fullscreen.resolution",
            OptionInstance.noTooltip(),
            (caption, value) -> {
                if (monitor == null) {
                    return Component.translatable("options.fullscreen.unavailable");
                }
                if (value == -1) {
                    return Options.genericValueLabel(caption, Component.translatable("options.fullscreen.current"));
                }
                VideoMode mode = monitor.mode(value);
                return Options.genericValueLabel(
                    caption,
                    Component.translatable(
                        "options.fullscreen.entry",
                        mode.getWidth(),
                        mode.getHeight(),
                        mode.getRefreshRate(),
                        mode.getRedBits() + mode.getGreenBits() + mode.getBlueBits()
                    )
                );
            },
            new OptionInstance.IntRange(-1, monitor != null ? monitor.modeCount() - 1 : -1),
            initialValue,
            value -> {
                if (monitor != null) {
                    window.setPreferredFullscreenVideoMode(value == -1 ? Optional.empty() : Optional.of(monitor.mode(value)));
                }
            }
        );
        this.addOption(this.options.fullscreen());
        this.addOption(this.options.exclusiveFullscreen());
        if (this.matchesSearch("Fullscreen resolution")) {
            this.list.addBig(fullscreenOption);
        }
    }

    private void addQualityOptions() {
        this.addOption(this.options.graphicsPreset());
        this.addOption(this.options.renderDistance());
        this.addOption(this.options.ambientOcclusion());
        this.addOption(this.options.cloudStatus());
        this.addOption(this.options.cloudRange());
        this.addOption(this.options.weatherRadius());
        this.addOption(this.options.improvedTransparency());
        this.addOption(this.options.mipmapLevels());
        this.addOption(this.options.maxAnisotropyBit());
        this.addOption(this.options.textureFiltering());
        this.addOption(this.options.cutoutLeaves());
    }

    private void addPhysicsShadowOptions() {
        this.addOption(this.options.entityShadows());
        this.addEntityDistanceOption();
        this.addOption(this.options.simulationDistance());
        this.addOption(this.options.particles());
        this.addInfo("Authoritative entity ticking, collisions and pathfinding are unchanged.");
    }

    /**
     * Effect's own settings: everything the mod changes on top of vanilla —
     * rendering tweaks, draw-time caps, world polish and screen transitions.
     * This tab is Effect-exclusive by design: vanilla options live elsewhere.
     */
    private void addEffectOptions() {
        this.addNumeric(
                "Fog distance (lower = fog closer)", cfg().fogDistanceScale, 0.1, 1.0, false,
                value -> cfg().fogDistanceScale = value.floatValue()
        );
        this.addInfo("Scales the overworld fog end distance; 1.0 is vanilla.");
        this.addToggle(
                "Dynamic lights (held/dropped)",
                () -> cfg().dynamicLights,
                value -> cfg().dynamicLights = value
        );
        this.addToggle(
                "SleepWarp (server-side, off by default)",
                () -> cfg().sleepWarp,
                value -> cfg().sleepWarp = value
        );
        this.addToggle(
                "Falling trees (server-side, off by default)",
                () -> cfg().fallingTrees,
                value -> cfg().fallingTrees = value
        );
        this.addToggle(
                "Gradient clouds (sunset tint)",
                () -> cfg().gradientClouds,
                value -> cfg().gradientClouds = value
        );
        this.addToggle(
                "Glowing ores (visual light)",
                () -> cfg().glowingOres,
                value -> cfg().glowingOres = value
        );
        this.addToggle(
                "Entity draw-distance culling (visual pop-in)",
                () -> cfg().enableEntityRenderCulling,
                value -> cfg().enableEntityRenderCulling = value
        );
        this.addNumeric(
                "Entity cull distance", cfg().entityRenderCullDistance, 16, 256, true,
                value -> cfg().entityRenderCullDistance = value.intValue()
        );
        this.addToggle(
                "Global particle limit",
                () -> cfg().enableParticleLimit,
                value -> cfg().enableParticleLimit = value
        );
        this.addNumeric(
                "Maximum particles", cfg().maxParticles, 100, 8000, true,
                value -> cfg().maxParticles = value.intValue()
        );
        this.addInfo("Particle budgeting is client-only and includes queued particles.");
        this.addNumeric(
                "Vertical section limit (0=off)", cfg().verticalSectionLimit, 0, 512, true,
                value -> cfg().verticalSectionLimit = value.intValue()
        );
        this.addInfo("Sections outside the band are skipped at draw time; visibility lists stay intact.");
        this.addToggle(
                "Fast world join (3x3 spawn preload instead of 7x7)",
                () -> cfg().fastWorldJoin,
                value -> cfg().fastWorldJoin = value
        );
        this.addToggle(
                "Smooth chunk updates (sync rebuild budget)",
                () -> cfg().smoothChunkUpdates,
                value -> cfg().smoothChunkUpdates = value
        );
        this.addToggle(
                "Smooth world entry (0.7s section fade-in floor)",
                () -> cfg().smoothWorldLoad,
                value -> cfg().smoothWorldLoad = value
        );
        this.addToggle(
                "Transparent water",
                () -> cfg().transparentWater,
                value -> cfg().transparentWater = value
        );
        this.addToggle(
                "Connected glass (hide shared faces)",
                () -> cfg().connectedGlass,
                value -> cfg().connectedGlass = value
        );
        this.addInfo("Water alpha is baked into chunk meshes; animated waves need a shader pack.");
        this.addToggle(
                "Flat item drops",
                () -> cfg().flatItemDrops,
                value -> cfg().flatItemDrops = value
        );
        this.addToggle(
                "Smooth biome fog",
                () -> cfg().smoothBiomeFog,
                value -> cfg().smoothBiomeFog = value
        );
        this.addToggle(
                "Sort containers (R key and Sort button)",
                () -> cfg().clientSort,
                value -> cfg().clientSort = value
        );
        this.addToggle(
                "Blur behind all GUIs",
                () -> cfg().blurAllGuis,
                value -> cfg().blurAllGuis = value
        );
        this.addToggle(
                "Clean menus (no separator lines, no list background)",
                () -> cfg().cleanMenuChrome,
                value -> cfg().cleanMenuChrome = value
        );
        this.addToggle(
                "Clean F3 overlay",
                () -> cfg().cleanF3,
                value -> cfg().cleanF3 = value
        );
        this.addToggle(
                "Only C418 music",
                () -> cfg().onlyC418Music,
                value -> cfg().onlyC418Music = value
        );
        this.addToggle(
                "Fast language switch",
                () -> cfg().fastLanguageSwitch,
                value -> cfg().fastLanguageSwitch = value
        );
        this.addToggle(
                "Background save on quit (FastQuit)",
                () -> cfg().fastQuit,
                value -> cfg().fastQuit = value
        );
        this.addToggle(
                "Clean title screen (no version/copyright/Realms)",
                () -> cfg().cleanTitleScreen,
                value -> cfg().cleanTitleScreen = value
        );
        this.addToggle(
                "Clean world list (no search box)",
                () -> cfg().cleanWorldList,
                value -> cfg().cleanWorldList = value
        );
        this.addToggle(
                "Clean menu background (no dark overlay)",
                () -> cfg().cleanMenuBackground,
                value -> cfg().cleanMenuBackground = value
        );
    }

    private void addAdvancedOptions() {
        this.addOption(this.options.menuBackgroundBlurriness());
        this.addNumeric(
                "Chunk fade-in time", this.options.chunkSectionFadeInTime().get(), 0.0, 2.0, false,
                value -> this.options.chunkSectionFadeInTime().set(value)
        );
        this.addOption(this.options.prioritizeChunkUpdates());
        this.addOption(this.options.biomeBlendRadius());
        this.addOption(this.options.vignette());
        this.addOption(this.options.attackIndicator());
        this.addOption(this.options.showAutosaveIndicator());
        this.list.addBig(EffectSettingRow.action(
                this.font, 0, 0, 310, 20,
                "Reset all Effect settings to defaults",
                () -> Component.literal(""),
                () -> {
                    EffectConfig.resetToDefaults();
                    Minecraft.getInstance().gui.setScreen(new EffectConfigScreen(this.parentScreen));
                }
        ));
        this.addOption(this.options.preferredGraphicsBackend());
        this.addInfo("Graphics API (OpenGL/Vulkan) applies on the next launch.");
        this.addInfo("Vanilla client telemetry and telemetry event logs are disabled by Effect.");
    }

    /**
     * Adds any vanilla option as Effect widgets: booleans become toggles,
     * integers become slider+field pairs, unit doubles (gamma, chat opacity)
     * become decimal sliders, and enumerations become cycle buttons. Unknown
     * value shapes fall back to the vanilla widget so nothing can break.
     */
    private void addOption(OptionInstance<?> option) {
        if (!this.matchesSearch(option.toString())) {
            return;
        }
        Object value = option.get();
        if (value instanceof Boolean) {
            @SuppressWarnings("unchecked")
            OptionInstance<Boolean> bool = (OptionInstance<Boolean>) option;
            this.addToggle(option.toString(), bool::get, bool::set);
            return;
        }
        if (value instanceof Integer) {
            Object values = option.values();
            if (values instanceof OptionInstance.IntRange range) {
                this.addIntegerOption(option, range.minInclusive(), range.maxInclusive());
            } else if (values instanceof OptionInstance.ClampingLazyMaxIntRange range) {
                this.addIntegerOption(option, range.minInclusive(), range.maxInclusive());
            } else {
                this.list.addBig(option.createButton(this.options, 0, 0, 310));
            }
            return;
        }
        if (value instanceof Double && option.values() instanceof OptionInstance.UnitDouble) {
            @SuppressWarnings("unchecked")
            OptionInstance<Double> doubles = (OptionInstance<Double>) option;
            this.addNumeric(option.toString(), doubles.get(), 0.0, 1.0, false, doubles::set);
            return;
        }
        List<?> cycle = cycleValues(option.values());
        if (!cycle.isEmpty() && cycle.contains(value)) {
            this.list.addBig(EffectSettingRow.action(
                    this.font, 0, 0, 310, 20, option.toString(),
                    () -> Component.literal(String.valueOf(option.get())),
                    () -> {
                        int index = cycle.indexOf(option.get());
                        Object next = cycle.get((index + 1) % cycle.size());
                        setOptionValue(option, next);
                    }
            ));
            return;
        }
        this.list.addBig(option.createButton(this.options, 0, 0, 310));
    }

    private void addIntegerOption(OptionInstance<?> option, int min, int max) {
        @SuppressWarnings("unchecked")
        OptionInstance<Integer> ints = (OptionInstance<Integer>) option;
        this.addNumeric(option.toString(), ints.get(), min, max, true, value -> ints.set((int) Math.rint(value)));
    }

    /** Entity distance is an IntRange mapped to doubles (0.5-5.0); edit it directly. */
    private void addEntityDistanceOption() {
        if (!this.matchesSearch("Entity distance")) {
            return;
        }
        this.addNumeric(
                "Entity distance", this.options.entityDistanceScaling().get(), 0.5, 5.0, false,
                value -> this.options.entityDistanceScaling().set(value)
        );
    }

    private static List<?> cycleValues(Object values) {
        if (values instanceof OptionInstance.Enum<?> enumerated) {
            return enumerated.values();
        }
        if (values instanceof OptionInstance.LazyEnum<?> lazy) {
            return lazy.values().get();
        }
        if (values instanceof OptionInstance.AltEnum<?> alt) {
            return alt.values();
        }
        if (values instanceof OptionInstance.SliderableEnum<?> sliderable) {
            return sliderable.values();
        }
        return List.of();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void setOptionValue(OptionInstance<?> option, Object value) {
        ((OptionInstance) option).set(value);
    }

    private void addToggle(String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        if (!this.matchesSearch(label)) {
            return;
        }
        this.list.addBig(EffectSettingRow.action(
                this.font, 0, 0, 310, 20, label,
                () -> Component.literal(getter.getAsBoolean() ? "ON" : "OFF"),
                () -> setter.accept(!getter.getAsBoolean())
        ));
    }

    private void addNumeric(
            String label, double initialValue, double dragMin, double dragMax,
            boolean integer, Consumer<Double> setter
    ) {
        if (!this.matchesSearch(label)) {
            return;
        }
        EffectNumericEditBox editor = EffectNumericSetting.createEditor(
                this.font, label, initialValue, dragMin, dragMax, integer, setter
        );
        if (this.list instanceof EffectOptionsList effectList) {
            effectList.trackEditor(editor);
        }
        this.list.addBig(EffectSettingRow.numeric(this.font, 0, 0, 310, 20, label, editor));
    }

    private void addInfo(String text) {
        if (!this.matchesSearch(text)) {
            return;
        }
        this.list.addBig(new StringWidget(310, 20, Component.literal(text), this.font));
    }

    /** True when the row should be shown: always outside search, else on match. */
    private boolean matchesSearch(String label) {
        return !this.searchActive || label.toLowerCase(Locale.ROOT).contains(this.searchQuery);
    }

    /**
     * Search box callback: with a query the list becomes a flat result set
     * across all tabs (no tab headers); clearing it rebuilds the current tab.
     */
    private void applySearch(String value) {
        this.searchQuery = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        this.searchActive = !this.searchQuery.isEmpty();
        if (this.list instanceof EffectOptionsList effectList) {
            effectList.applyUnsavedChanges();
            effectList.clearForTab();
        }
        if (this.searchActive) {
            Tab saved = this.currentTab;
            for (Tab tab : Tab.values()) {
                this.currentTab = tab;
                this.addOptions();
            }
            this.currentTab = saved;
        } else {
            this.addOptions();
        }
        this.updateTabButtons();
    }

    private void selectTab(Tab tab) {
        if (tab == this.currentTab) {
            return;
        }
        if (this.searchActive) {
            // Leaving search mode first: setValue triggers a normal rebuild.
            this.searchBox.setValue("");
        }
        if (this.list instanceof EffectOptionsList effectList) {
            effectList.applyUnsavedChanges();
            effectList.clearForTab();
        }
        this.currentTab = tab;
        this.addOptions();
        this.updateTabButtons();
    }

    private void updateTabButtons() {
        for (Map.Entry<Tab, EffectButton> entry : this.tabButtons.entrySet()) {
            Tab tab = entry.getKey();
            entry.getValue().setSelected(tab == this.currentTab);
        }
    }

    @Override
    public void onClose() {
        cfg().save();
        super.onClose();
    }

    @Override
    public void removed() {
        // Apply numeric fields that still have an uncommitted typed value.
        if (this.list instanceof EffectOptionsList effectList) {
            effectList.applyUnsavedChanges();
        }
        cfg().save();
        Minecraft minecraft = Minecraft.getInstance();
        if (bakedSnapshot() != bakedAtOpen && minecraft.level != null) {
            // Rebuild every chunk mesh so the changed baked settings take effect now.
            minecraft.levelRenderer.allChanged();
        }
        super.removed();
    }

    private enum Tab {
        GENERAL("General"),
        QUALITY("Quality"),
        PHYSICS_SHADOWS("Shadows"),
        EFFECT("Effect"),
        ADVANCED("Advanced");

        private final String label;

        Tab(String label) {
            this.label = label;
        }
    }
}
