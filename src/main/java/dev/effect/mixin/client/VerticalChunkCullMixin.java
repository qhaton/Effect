package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.SectionPos;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vertical chunk-section culling for Minecraft 26.2.
 *
 * <p>The 26.2 renderer fills {@code visibleSections} and
 * {@code nearbyVisibleSections} during level extraction and then calls
 * {@code prepareChunkRenders} to build the draw lists. Filtering those two
 * lists immediately before preparation prevents distant vertical sections
 * from being submitted without changing chunk loading or block updates.
 *
 * <p>The lists are refreshed by vanilla during extraction, so removing an
 * entry here does not permanently discard a section. If the player is not
 * available, or the option is disabled, vanilla rendering is left untouched.
 */
@Mixin(LevelRenderer.class)
public abstract class VerticalChunkCullMixin {

	@Shadow
	@Final
	private ObjectArrayList<RenderSection> visibleSections;

	@Shadow
	@Final
	private ObjectArrayList<RenderSection> nearbyVisibleSections;

	@Inject(method = "prepareChunkRenders", at = @At("HEAD"), require = 0)
	private void effect$verticalCull(
			Matrix4fc matrix,
			CallbackInfoReturnable<ChunkSectionsToRender> cir) {
		EffectConfig cfg = EffectConfig.get();
		if (!cfg.enableVerticalChunkCull) {
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft != null ? minecraft.player : null;
		if (player == null) {
			return;
		}

		int playerSectionY = SectionPos.blockToSectionCoord(player.getBlockY());
		int radius = cfg.effectiveVerticalSections();
		effect$filterVerticalSections(this.visibleSections, playerSectionY, radius);
		effect$filterVerticalSections(this.nearbyVisibleSections, playerSectionY, radius);
	}

	@Unique
	private void effect$filterVerticalSections(
			ObjectArrayList<RenderSection> sections, int playerSectionY, int radius) {
		if (sections == null) {
			return;
		}
		for (int i = sections.size() - 1; i >= 0; i--) {
			RenderSection section = sections.get(i);
			if (section == null) {
				continue;
			}
			int sectionY = SectionPos.blockToSectionCoord(section.getRenderOrigin().getY());
			if (Math.abs(sectionY - playerSectionY) > radius) {
				sections.remove(i);
			}
		}
	}
}
