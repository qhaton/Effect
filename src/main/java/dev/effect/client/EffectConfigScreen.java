package dev.effect.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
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
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * One combined graphics/performance screen. Vanilla {@link OptionInstance}
 * values keep their vanilla behavior, but each option is wrapped in Effect's
 * own widgets: toggles, sliders with paired numeric fields and cycle buttons,
 * so no vanilla blue-gray buttons appear in the list.
 */
public class EffectConfigScreen extends VideoSettingsScreen {
    private final EffectConfig cfg = EffectConfig.get();
    private final Screen parentScreen;
    private final Map<Tab, EffectButton> tabButtons = new EnumMap<>(Tab.class);
    private Tab currentTab = Tab.GENERAL;
    private EditBox searchBox;
    private String searchQuery = "";
    private boolean searchActive = false;

    public EffectConfigScreen(Screen parent) {
        super(parent, Minecraft.getInstance(), Minecraft.getInstance().options);
        this.parentScreen = parent;
        this.layout.setHeaderHeight(110);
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
        header.addChild(new StringWidget(this.title, this.font), LayoutSettings::alignHorizontallyCenter);

        // Two rows of three buttons: a single row of six overflows the
        // minimum scaled width (320px) and cuts off the rightmost tabs.
        Tab[][] rows = {
                {Tab.GENERAL, Tab.QUALITY, Tab.PERFORMANCE},
                {Tab.WATER_GLASS, Tab.PHYSICS_SHADOWS, Tab.ADVANCED}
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

    @Override
    protected void addFooter() {
        LinearLayout footer = LinearLayout.horizontal().spacing(8);
        footer.addChild(new EffectButton(0, 0, 150, 20, CommonComponents.GUI_DONE, pressed -> this.onClose()));
        footer.addChild(new EffectButton(0, 0, 150, 20, Component.literal("Vanilla graphics"), pressed -> {
            this.cfg.save();
            this.minecraft.gui.setScreen(new VideoSettingsScreen(this.lastScreen, this.minecraft, this.options));
        }));
        this.layout.addToFooter(footer);
    }

    @Override
    protected void addOptions() {
        this.list.addHeader(Component.literal(this.currentTab.label));
        switch (this.currentTab) {
            case GENERAL -> this.addGeneralOptions();
            case QUALITY -> this.addQualityOptions();
            case PERFORMANCE -> this.addPerformanceOptions();
            case WATER_GLASS -> this.addWaterGlassOptions();
            case PHYSICS_SHADOWS -> this.addPhysicsShadowOptions();
            case ADVANCED -> this.addAdvancedOptions();
        }
    }

    private void addGeneralOptions() {
        this.addOption(this.options.framerateLimit());
        this.addOption(this.options.enableVsync());
        this.addOption(this.options.inactivityFpsLimit());
        this.addOption(this.options.guiScale());
        this.addOption(this.options.gamma());
    }

    private void addQualityOptions() {
        this.addOption(this.options.graphicsPreset());
        this.addOption(this.options.renderDistance());
        this.addOption(this.options.simulationDistance());
        this.addOption(this.options.ambientOcclusion());
        this.addOption(this.options.cloudStatus());
        this.addOption(this.options.cloudRange());
        this.addOption(this.options.weatherRadius());
        this.addOption(this.options.entityShadows());
        this.addEntityDistanceOption();
        this.addOption(this.options.menuBackgroundBlurriness());
        this.addNumeric(
                "Fog distance (lower = fog closer)", this.cfg.fogDistanceScale, 0.1, 1.0, false,
                value -> this.cfg.fogDistanceScale = value.floatValue()
        );
        this.addInfo("Scales the overworld fog end distance; 1.0 is vanilla.");
        this.addOption(this.options.improvedTransparency());
        this.addOption(this.options.mipmapLevels());
        this.addOption(this.options.maxAnisotropyBit());
        this.addOption(this.options.textureFiltering());
        this.addOption(this.options.cutoutLeaves());
        this.addToggle(
                "Dynamic lights (held/dropped)",
                () -> this.cfg.dynamicLights,
                value -> this.cfg.dynamicLights = value
        );
        this.addToggle(
                "Gradient clouds (sunset tint)",
                () -> this.cfg.gradientClouds,
                value -> this.cfg.gradientClouds = value
        );
        this.addToggle(
                "Glowing ores (visual light)",
                () -> this.cfg.glowingOres,
                value -> this.cfg.glowingOres = value
        );
    }

    private void addPerformanceOptions() {
        this.addToggle(
                "Entity draw-distance culling (visual pop-in)",
                () -> this.cfg.enableEntityRenderCulling,
                value -> this.cfg.enableEntityRenderCulling = value
        );
        this.addNumeric(
                "Entity cull distance", this.cfg.entityRenderCullDistance, 16, 256, true,
                value -> this.cfg.entityRenderCullDistance = value.intValue()
        );
        this.addToggle(
                "Global particle limit",
                () -> this.cfg.enableParticleLimit,
                value -> this.cfg.enableParticleLimit = value
        );
        this.addNumeric(
                "Maximum particles (-1=unlimited)", this.cfg.maxParticles, 100, 8000, true,
                value -> this.cfg.maxParticles = value.intValue()
        );
        this.addInfo("Particle budgeting is client-only and includes queued particles.");
        this.addToggle(
                "Cull hidden leaf faces",
                () -> this.cfg.cullLeaves,
                value -> this.cfg.cullLeaves = value
        );
        this.addNumeric(
                "Vertical section limit (0=off)", this.cfg.verticalSectionLimit, 0, 512, true,
                value -> this.cfg.verticalSectionLimit = value.intValue()
        );
        this.addInfo("Sections outside the band are skipped at draw time; visibility lists stay intact.");
        this.addToggle(
                "Fast world join (3x3 spawn preload instead of 7x7)",
                () -> this.cfg.fastWorldJoin,
                value -> this.cfg.fastWorldJoin = value
        );
        this.addToggle(
                "Smooth chunk updates (sync rebuild budget)",
                () -> this.cfg.smoothChunkUpdates,
                value -> this.cfg.smoothChunkUpdates = value
        );
        this.addToggle(
                "Smooth world entry (0.7s section fade-in floor)",
                () -> this.cfg.smoothWorldLoad,
                value -> this.cfg.smoothWorldLoad = value
        );
    }

    private void addWaterGlassOptions() {
        this.addToggle(
                "Transparent water",
                () -> this.cfg.transparentWater,
                value -> this.cfg.transparentWater = value
        );
        this.addToggle(
                "Connected glass (hide shared faces)",
                () -> this.cfg.connectedGlass,
                value -> this.cfg.connectedGlass = value
        );
        this.addInfo("Water alpha is baked into chunk meshes; animated waves need a shader pack.");
        this.addOption(this.options.improvedTransparency());
        this.addOption(this.options.cloudStatus());
        this.addOption(this.options.cutoutLeaves());
        this.addOption(this.options.entityShadows());
        this.addOption(this.options.weatherRadius());
    }

    private void addPhysicsShadowOptions() {
        this.addOption(this.options.entityShadows());
        this.addEntityDistanceOption();
        this.addOption(this.options.simulationDistance());
        this.addOption(this.options.particles());
        this.addToggle(
                "Flat item drops",
                () -> this.cfg.flatItemDrops,
                value -> this.cfg.flatItemDrops = value
        );
        this.addInfo("Authoritative entity ticking, collisions and pathfinding are unchanged.");
    }

    private void addAdvancedOptions() {
        this.addOption(this.options.menuBackgroundBlurriness());
        this.addNumeric(
                "Chunk fade-in time", this.options.chunkSectionFadeInTime().get(), 0.0, 2.0, false,
                value -> this.options.chunkSectionFadeInTime().set(value)
        );
        this.addOption(this.options.prioritizeChunkUpdates());
        this.addOption(this.options.biomeBlendRadius());
        this.addToggle(
                "Smooth biome fog",
                () -> this.cfg.smoothBiomeFog,
                value -> this.cfg.smoothBiomeFog = value
        );
        this.addToggle(
                "Sort containers with R key",
                () -> this.cfg.clientSort,
                value -> this.cfg.clientSort = value
        );
        this.addToggle(
                "Blur behind all GUIs",
                () -> this.cfg.blurAllGuis,
                value -> this.cfg.blurAllGuis = value
        );
        this.addToggle(
                "Clean F3 overlay",
                () -> this.cfg.cleanF3,
                value -> this.cfg.cleanF3 = value
        );
        this.addOption(this.options.vignette());
        this.addOption(this.options.attackIndicator());
        this.addToggle(
                "Only C418 music",
                () -> this.cfg.onlyC418Music,
                value -> this.cfg.onlyC418Music = value
        );
        this.addToggle(
                "Fast language switch",
                () -> this.cfg.fastLanguageSwitch,
                value -> this.cfg.fastLanguageSwitch = value
        );
        this.addToggle(
                "Background save on quit (FastQuit)",
                () -> this.cfg.fastQuit,
                value -> this.cfg.fastQuit = value
        );
        this.addToggle(
                "Clean title screen (no version/copyright/Realms)",
                () -> this.cfg.cleanTitleScreen,
                value -> this.cfg.cleanTitleScreen = value
        );
        this.addToggle(
                "Clean world list (no search box, no separator lines)",
                () -> this.cfg.cleanWorldList,
                value -> this.cfg.cleanWorldList = value
        );
        this.addToggle(
                "Clean menu background (no dark overlay)",
                () -> this.cfg.cleanMenuBackground,
                value -> this.cfg.cleanMenuBackground = value
        );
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
            entry.getValue().setMessage(Component.literal((tab == this.currentTab ? "■ " : "") + tab.label));
        }
    }

    @Override
    public void onClose() {
        this.cfg.save();
        super.onClose();
    }

    @Override
    public void removed() {
        this.cfg.save();
        super.removed();
    }

    @Override
    public void extractTransparentBackground(GuiGraphicsExtractor graphics) {
        // Low-alpha neutral dim: the menu blur stays clearly visible behind
        // the screen (a solid dark overlay would hide it) and no blue tint.
        graphics.fillGradient(0, 0, this.width, this.height, 0x59000000, 0x8C000000);
    }

    @Override
    public void extractMenuBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xE0141416);
    }

    private enum Tab {
        GENERAL("General"),
        QUALITY("Quality"),
        PERFORMANCE("Performance"),
        WATER_GLASS("Water & Glass"),
        PHYSICS_SHADOWS("Shadows"),
        ADVANCED("Advanced");

        private final String label;

        Tab(String label) {
            this.label = label;
        }
    }
}
