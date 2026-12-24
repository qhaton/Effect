package dev.effect.client;

import dev.effect.EffectConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * In-game configuration screen for Effect, opened from the ModMenu "Config"
 * button. Lets the player flip every optimization on/off and cycle numeric
 * values without editing config/effect.json by hand. All changes are written
 * to effect.json when "Done" is pressed.
 *
 * Built strictly against the verified Minecraft 26.2 GUI API (Mojang names):
 *   - Screen(Component) / protected init() / this.width / this.height /
 *     this.font / this.minecraft fields
 *   - Button.builder(Component, onPress).pos(x, y).size(w, h).build()
 *   - addRenderableWidget(...)
 *   - extractRenderState(GuiGraphicsExtractor, int, int, float) for drawing
 *   - minecraft.gui.setScreen(parent) to go back
 * No custom widgets are used - plain Buttons only, for maximum safety.
 */
public class EffectConfigScreen extends Screen {

	private final Screen parent;
	private final EffectConfig cfg = EffectConfig.get();

	public EffectConfigScreen(Screen parent) {
		super(Component.literal("Effect — настройки FPS"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int leftX = cx - 158;
		int rightX = cx + 3;
		int w = 155;
		int y = 32;
		int rowH = 26;

		// ---- Left column: on/off toggles ----
		addRenderableWidget(toggle(leftX, y, w, "Рендер-куллинг сущностей",
				cfg.enableEntityRenderCulling, v -> cfg.enableEntityRenderCulling = v));
		y += rowH;
		addRenderableWidget(toggle(leftX, y, w, "Тик-куллинг сущностей",
				cfg.enableEntityTickCulling, v -> cfg.enableEntityTickCulling = v));
		y += rowH;
		addRenderableWidget(toggle(leftX, y, w, "Квадратные чанки",
				cfg.enableSquareChunkRender, v -> cfg.enableSquareChunkRender = v));
		y += rowH;
		addRenderableWidget(toggle(leftX, y, w, "Троттлинг света",
				cfg.enableFastLighting, v -> cfg.enableFastLighting = v));
		y += rowH;
		addRenderableWidget(toggle(leftX, y, w, "Быстрая смена языка",
				cfg.enableFastLanguageReload, v -> cfg.enableFastLanguageReload = v));
		y += rowH;
		addRenderableWidget(toggle(leftX, y, w, "Лимит частиц",
				cfg.enableParticleLimit, v -> cfg.enableParticleLimit = v));

		// ---- Right column: numeric values (click to cycle) ----
		y = 32;
		addRenderableWidget(intCycle(rightX, y, w, "Дист. рендера",
				new int[]{48, 64, 96, 128, 192}, (int) cfg.entityRenderCullDistance,
				v -> cfg.entityRenderCullDistance = v));
		y += rowH;
		addRenderableWidget(intCycle(rightX, y, w, "Радиус тик-куллинга",
				new int[]{64, 96, 128, 192, 256}, cfg.entityTickCullRadius,
				v -> cfg.entityTickCullRadius = v));
		y += rowH;
		addRenderableWidget(intCycle(rightX, y, w, "Радиус квадрата чанков",
				new int[]{4, 6, 8, 12, 16}, cfg.squareChunkRadius,
				v -> cfg.squareChunkRadius = v));
		y += rowH;
		addRenderableWidget(intCycle(rightX, y, w, "Интервал света (N)",
				new int[]{1, 2, 3, 4}, cfg.lightUpdateInterval,
				v -> cfg.lightUpdateInterval = v));
		y += rowH;
		addRenderableWidget(intCycle(rightX, y, w, "Макс. частиц",
				new int[]{500, 1000, 2000, 4000}, cfg.maxParticles,
				v -> cfg.maxParticles = v));

		// ---- Done: save and go back ----
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> {
			cfg.save();
			this.minecraft.gui.setScreen(this.parent);
		}).pos(cx - 75, this.height - 28).size(150, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
		super.extractRenderState(ctx, mouseX, mouseY, delta);
		ctx.centeredText(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
		ctx.centeredText(this.font, Component.literal("Изменения применяются после перезахода в мир"),
				this.width / 2, this.height - 44, 0xFFAAAAAA);
	}

	/** A button showing "label: ВКЛ/ВЫКЛ" that flips a boolean field on click. */
	private Button toggle(int x, int y, int w, String label, boolean initial, Consumer<Boolean> setter) {
		// The press handler needs mutable state; keep the current value in an array.
		final boolean[] state = {initial};
		return Button.builder(toggleText(label, initial), button -> {
			state[0] = !state[0];
			setter.accept(state[0]);
			button.setMessage(toggleText(label, state[0]));
		}).pos(x, y).size(w, 20).build();
	}

	private static Component toggleText(String label, boolean value) {
		return Component.literal(label + ": " + (value ? "§aВКЛ" : "§cВЫКЛ"));
	}

	/** A button showing "label: value" that cycles through allowed values. */
	private Button intCycle(int x, int y, int w, String label, int[] values, int current, Consumer<Integer> setter) {
		final int[] state = {current};
		return Button.builder(cycleText(label, current), button -> {
			int next = values[0];
			for (int i = 0; i < values.length; i++) {
				if (values[i] == state[0]) {
					next = values[(i + 1) % values.length];
					break;
				}
				// Current value not in the list: snap to the first larger one.
				if (values[i] > state[0]) {
					next = values[i];
					break;
				}
			}
			state[0] = next;
			setter.accept(next);
			button.setMessage(cycleText(label, next));
		}).pos(x, y).size(w, 20).build();
	}

	private static Component cycleText(String label, int value) {
		return Component.literal(label + ": §e" + value);
	}
}
