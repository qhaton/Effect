package dev.effect.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * One combined graphics/performance screen. Vanilla OptionInstance widgets are
 * used directly, so vanilla graphics options retain their normal behavior.
 */
public class EffectConfigScreen extends VideoSettingsScreen {
    private final EffectConfig cfg = EffectConfig.get();
    private final Map<Tab, EffectButton> tabButtons = new EnumMap<>(Tab.class);
    private Tab currentTab = Tab.GENERAL;

    public EffectConfigScreen(Screen parent) {
        super(parent, Minecraft.getInstance(), Minecraft.getInstance().options);
        this.layout.setHeaderHeight(88);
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
        this.list.addBig(this.options.framerateLimit());
        this.list.addSmall(this.options.enableVsync(), this.options.inactivityFpsLimit());
        this.list.addSmall(this.options.guiScale(), this.options.gamma());
        this.addNumeric(
                "Interface FPS cap (0=off)", this.cfg.interfaceFpsLimit, 30, 144, true,
                value -> this.cfg.interfaceFpsLimit = value.intValue()
        );
        this.addInfo("The additional cap applies while a menu screen is open.");
    }

    private void addQualityOptions() {
        this.list.addBig(this.options.graphicsPreset());
        this.list.addSmall(this.options.renderDistance(), this.options.simulationDistance());
        this.list.addSmall(this.options.ambientOcclusion(), this.options.cloudStatus());
        this.list.addSmall(this.options.cloudRange(), this.options.weatherRadius());
        this.list.addSmall(this.options.entityShadows(), this.options.entityDistanceScaling());
        this.list.addSmall(this.options.menuBackgroundBlurriness(), this.options.improvedTransparency());
        this.list.addSmall(this.options.mipmapLevels(), this.options.maxAnisotropyBit());
        this.list.addBig(this.options.textureFiltering());
        this.list.addBig(this.options.cutoutLeaves());
    }

    private void addPerformanceOptions() {
        this.addToggle(
                "Entity draw-distance culling (visual pop-in)",
                () -> this.cfg.enableEntityRenderCulling,
                value -> this.cfg.enableEntityRenderCulling = value
        );
        this.addNumeric(
                "Entity cull distance", this.cfg.entityRenderCullDistance, 16, 256, false,
                value -> this.cfg.entityRenderCullDistance = value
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
    }

    private void addWaterGlassOptions() {
        this.addInfo("Custom water/glass rendering is not enabled in this stage.");
        this.list.addBig(this.options.improvedTransparency());
        this.list.addSmall(this.options.cloudStatus(), this.options.cutoutLeaves());
        this.list.addSmall(this.options.entityShadows(), this.options.weatherRadius());
    }

    private void addPhysicsShadowOptions() {
        this.list.addBig(this.options.entityShadows());
        this.list.addSmall(this.options.entityDistanceScaling(), this.options.simulationDistance());
        this.list.addBig(this.options.particles());
        this.addInfo("Authoritative entity ticking, collisions and pathfinding are unchanged.");
    }

    private void addAdvancedOptions() {
        this.list.addSmall(this.options.menuBackgroundBlurriness(), this.options.chunkSectionFadeInTime());
        this.list.addSmall(this.options.prioritizeChunkUpdates(), this.options.biomeBlendRadius());
        this.list.addSmall(this.options.vignette(), this.options.attackIndicator());
        this.addInfo("Vanilla client telemetry and telemetry event logs are disabled by Effect.");
    }

    private void addToggle(String label, BooleanSupplier getter, Consumer<Boolean> setter) {
        EffectButton button = new EffectButton(
                0, 0, 310, 20, toggleText(label, getter.getAsBoolean()), pressed -> {
            boolean next = !getter.getAsBoolean();
            setter.accept(next);
            pressed.setMessage(toggleText(label, next));
        }
        );
        this.list.addBig(button);
    }

    private void addNumeric(
            String label, double initialValue, double dragMin, double dragMax,
            boolean integer, Consumer<Double> setter
    ) {
        EffectNumericSetting setting = new EffectNumericSetting(
                this.font, label, initialValue, dragMin, dragMax, integer, setter
        );
        this.list.addSmall(setting.slider(), setting.editor());
    }

    private void addInfo(String text) {
        this.list.addBig(new StringWidget(310, 20, Component.literal(text), this.font));
    }

    private void selectTab(Tab tab) {
        if (tab == this.currentTab) {
            return;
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

    private static Component toggleText(String label, boolean value) {
        return Component.literal(label + ": " + (value ? "ON" : "OFF"));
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
        graphics.fillGradient(0, 0, this.width, this.height, 0xE0101722, 0xF0080D16);
    }

    @Override
    public void extractMenuBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, this.width, this.height, 0xF0101722);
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
