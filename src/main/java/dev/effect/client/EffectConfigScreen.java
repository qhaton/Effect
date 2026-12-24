package dev.effect.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Effect's own in-game graphics/performance screen.
 *
 * <p>This intentionally uses only vanilla 26.2 Screen and Button APIs. It does
 * not require ModMenu, Cloth Config, Sodium, or any other GUI library. The
 * screen is opened by the Options -> Video Settings button through a small
 * OptionsScreen mixin; the vanilla screen remains available from the bottom
 * button for players who want the original options.
 */
public class EffectConfigScreen extends Screen {

	private final Screen parent;
	private final EffectConfig cfg = EffectConfig.get();

	public EffectConfigScreen(Screen parent) {
		super(Component.literal("Effect — графика и FPS"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		super.init();

		int gap = 6;
		int columnWidth = Math.min(180, Math.max(120, (this.width - 24 - gap) / 2));
		int leftX = (this.width - (columnWidth * 2 + gap)) / 2;
		int rightX = leftX + columnWidth + gap;
		int y = 38;
		int rowHeight = 24;

		// Left column: on/off switches.
		addRenderableWidget(toggle(leftX, y, columnWidth, "Рендер сущностей",
				cfg.enableEntityRenderCulling, v -> cfg.enableEntityRenderCulling = v));
		y += rowHeight;
		addRenderableWidget(toggle(leftX, y, columnWidth, "Тик сущностей",
				cfg.enableEntityTickCulling, v -> cfg.enableEntityTickCulling = v));
		y += rowHeight;
		addRenderableWidget(toggle(leftX, y, columnWidth, "Квадрат чанков",
				cfg.enableSquareChunkRender, v -> cfg.enableSquareChunkRender = v));
		y += rowHeight;
		addRenderableWidget(toggle(leftX, y, columnWidth, "Вертикальный кулл",
				cfg.enableVerticalChunkCull, v -> cfg.enableVerticalChunkCull = v));
		y += rowHeight;
		addRenderableWidget(toggle(leftX, y, columnWidth, "Ускоренный свет",
				cfg.enableFastLighting, v -> cfg.enableFastLighting = v));
		y += rowHeight;
		addRenderableWidget(toggle(leftX, y, columnWidth, "Быстрый язык",
				cfg.enableFastLanguageReload, v -> cfg.enableFastLanguageReload = v));
		y += rowHeight;

		// Particle limiting is still a configuration placeholder. Keep it visible
		// so the screen honestly shows what is and is not implemented yet.
		Button particleButton = Button.builder(Component.literal("Лимит частиц: скоро"), button -> {
		}).pos(leftX, y).size(columnWidth, 20).build();
		particleButton.active = false;
		addRenderableWidget(particleButton);

		// Right column: numeric values, cycled by clicking.
		y = 38;
		addRenderableWidget(intCycle(rightX, y, columnWidth, "Дальность сущн.",
				new int[]{48, 64, 96, 128, 192}, (int) cfg.entityRenderCullDistance,
				v -> cfg.entityRenderCullDistance = v));
		y += rowHeight;
		addRenderableWidget(intCycle(rightX, y, columnWidth, "Радиус тика",
				new int[]{64, 96, 128, 192, 256}, cfg.entityTickCullRadius,
				v -> cfg.entityTickCullRadius = v));
		y += rowHeight;
		addRenderableWidget(intCycle(rightX, y, columnWidth, "Радиус квадрата",
				new int[]{4, 6, 8, 12, 16}, cfg.squareChunkRadius,
				v -> cfg.squareChunkRadius = v));
		y += rowHeight;
		addRenderableWidget(intCycle(rightX, y, columnWidth, "Вертикаль",
				new int[]{2, 4, 6, 8, 12}, cfg.verticalChunkCullSections,
				v -> cfg.verticalChunkCullSections = v));
		y += rowHeight;
		addRenderableWidget(intCycle(rightX, y, columnWidth, "Интервал света",
				new int[]{1, 2, 3, 4}, cfg.lightUpdateInterval,
				v -> cfg.lightUpdateInterval = v));

		// Bottom row: save/close and a safe route back to vanilla graphics.
		int bottomWidth = Math.min(150, Math.max(100, (this.width - 24 - gap) / 2));
		int bottomX = (this.width - (bottomWidth * 2 + gap)) / 2;
		int bottomY = this.height - 28;
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
				.pos(bottomX, bottomY).size(bottomWidth, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Штатная графика"), button -> {
			cfg.save();
			Minecraft minecraft = this.minecraft;
			minecraft.gui.setScreen(new VideoSettingsScreen(this.parent, minecraft, minecraft.options));
		}).pos(bottomX + bottomWidth + gap, bottomY).size(bottomWidth, 20).build());
	}

	@Override
	public void onClose() {
		cfg.save();
		if (this.minecraft != null) {
			this.minecraft.gui.setScreen(this.parent);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
		super.extractRenderState(ctx, mouseX, mouseY, delta);
		ctx.centeredText(this.font, this.title, this.width / 2, 9, 0xFFFFFFFF);
		ctx.centeredText(this.font, Component.literal("Done — сохранить и закрыть"),
				this.width / 2, 23, 0xFFAAAAAA);
	}

	private Button toggle(int x, int y, int width, String label, boolean initial, Consumer<Boolean> setter) {
		final boolean[] state = {initial};
		return Button.builder(toggleText(label, initial), button -> {
			state[0] = !state[0];
			setter.accept(state[0]);
			button.setMessage(toggleText(label, state[0]));
		}).pos(x, y).size(width, 20).build();
	}

	private static Component toggleText(String label, boolean value) {
		return Component.literal(label + ": " + (value ? "§aВКЛ" : "§cВЫКЛ"));
	}

	private Button intCycle(int x, int y, int width, String label, int[] values, int current,
			Consumer<Integer> setter) {
		final int[] state = {current};
		return Button.builder(cycleText(label, current), button -> {
			int next = values[0];
			for (int i = 0; i < values.length; i++) {
				if (values[i] == state[0]) {
					next = values[(i + 1) % values.length];
					break;
				}
				if (values[i] > state[0]) {
					next = values[i];
					break;
				}
			}
			state[0] = next;
			setter.accept(next);
			button.setMessage(cycleText(label, next));
		}).pos(x, y).size(width, 20).build();
	}

	private static Component cycleText(String label, int value) {
		return Component.literal(label + ": §e" + value);
	}
}
