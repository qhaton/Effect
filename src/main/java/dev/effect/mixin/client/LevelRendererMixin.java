package dev.effect.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.effect.EffectConfig;
import dev.effect.client.DynamicLights;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draw-time vertical section limit: sections whose Y range lies entirely
 * outside the camera's vertical band are left out of draw preparation and
 * block-entity extraction for the current frame.
 *
 * <p>This is deliberately NOT the old visibility-list mutation. Sections are
 * never removed from {@code visibleSections}, so occlusion-graph traversal,
 * translucency resorting, mesh rebuilding, F3 statistics and debug renderers
 * keep a consistent view of the world; only the commands that would put
 * pixels on screen are skipped. With the setting at 0 (default) both
 * redirects return the original iterators and behavior is exactly vanilla.
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    @Redirect(
            method = "prepareChunkRenders",
            at = @At(
                    value = "INVOKE",
                    target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;listIterator(I)Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"
            )
    )
    private ObjectListIterator<SectionRenderDispatcher.RenderSection> effect$verticalSectionLimitOnDraw(
            ObjectArrayList<SectionRenderDispatcher.RenderSection> sections, int index) {
        ObjectArrayList<SectionRenderDispatcher.RenderSection> filtered = effect$filterVerticalBand(sections);
        return (filtered != null ? filtered : sections).listIterator(index);
    }

    @Redirect(
            method = "extractVisibleBlockEntities",
            at = @At(
                    value = "INVOKE",
                    target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"
            )
    )
    private ObjectListIterator<SectionRenderDispatcher.RenderSection> effect$verticalSectionLimitOnBlockEntities(
            ObjectArrayList<SectionRenderDispatcher.RenderSection> sections) {
        ObjectArrayList<SectionRenderDispatcher.RenderSection> filtered = effect$filterVerticalBand(sections);
        return (filtered != null ? filtered : sections).iterator();
    }

    /**
     * Returns a copy of {@code sections} without out-of-band entries, or
     * null when the limit is off or nothing would be skipped — callers then
     * iterate the original list unchanged.
     */
    private static ObjectArrayList<SectionRenderDispatcher.RenderSection> effect$filterVerticalBand(
            ObjectArrayList<SectionRenderDispatcher.RenderSection> sections) {
        int limit = EffectConfig.get().verticalSectionLimit;
        if (limit <= 0 || sections.isEmpty()) {
            return null;
        }
        double camY = Minecraft.getInstance().gameRenderer.getMainCamera().position().y();
        double bandTop = camY + limit;
        double bandBottom = camY - limit;

        boolean anySkipped = false;
        for (SectionRenderDispatcher.RenderSection section : sections) {
            if (effect$isOutsideBand(section, bandTop, bandBottom)) {
                anySkipped = true;
                break;
            }
        }
        if (!anySkipped) {
            return null;
        }

        ObjectArrayList<SectionRenderDispatcher.RenderSection> filtered = new ObjectArrayList<>(sections.size());
        for (SectionRenderDispatcher.RenderSection section : sections) {
            if (!effect$isOutsideBand(section, bandTop, bandBottom)) {
                filtered.add(section);
            }
        }
        return filtered;
    }

    /** A section spans [originY, originY + 16); it is drawn if it touches the band. */
    private static boolean effect$isOutsideBand(SectionRenderDispatcher.RenderSection section, double bandTop, double bandBottom) {
        BlockPos origin = section.getRenderOrigin();
        int originY = origin.getY();
        return originY >= bandTop || originY + 16 <= bandBottom;
    }

    /**
     * Dynamic lights: fold the client-side dynamic light level into the block
     * half of the packed light coordinate (format sky &lt;&lt; 20 | block
     * &lt;&lt; 4, see LightCoordsUtil). The emissive full-bright shortcut and
     * vanilla levels are passed through when no source contributes.
     */
    @ModifyReturnValue(
            method = "getLightCoords(Lnet/minecraft/client/renderer/LevelRenderer$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
            at = @At("RETURN")
    )
    private static int effect$dynamicLight(
            int packed, LevelRenderer.BrightnessGetter getter, BlockAndLightGetter level, BlockState state, BlockPos pos) {
        if (packed == 15728880 || !EffectConfig.get().dynamicLights) {
            return packed;
        }
        int dynamic = DynamicLights.blockLightAt(pos.getX(), pos.getY(), pos.getZ());
        if (dynamic <= 0) {
            return packed;
        }
        int block = (packed >> 4) & 15;
        if (block >= dynamic) {
            return packed;
        }
        return (packed & ~0xF0) | (dynamic << 4);
    }

    /**
     * Gradient clouds (image-6 reference): around dawn and dusk the flat
     * cloud colour is blended into a sunset gradient — warm orange at the
     * edges of the event, pink at its peak, violet as it fades — so the
     * cloud deck picks up the colours of a sunset sky. Outside those windows
     * (and with {@code gradientClouds} off) the vanilla colour is untouched.
     * A true spatial gradient across a single cloud still needs a shader
     * pack; this is the day-cycle colour gradient.
     */
    @ModifyVariable(method = "addCloudsPass", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int effect$gradientCloudColor(int cloudColor) {
        if (!EffectConfig.get().gradientClouds) {
            return cloudColor;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return cloudColor;
        }
        long time = minecraft.level.getDayTime() % 24000L;
        if (time < 0L) {
            time += 24000L;
        }
        double warmth = 0.0;
        double phase = 0.0;
        long[] centers = {12000L, 23000L};
        for (long center : centers) {
            long delta = ((time - center + 12000L) % 24000L + 24000L) % 24000L - 12000L;
            double distance = Math.abs(delta);
            if (distance < 1800.0) {
                double w = 1.0 - distance / 1800.0;
                if (w > warmth) {
                    warmth = w;
                    phase = (delta + 1800.0) / 3600.0;
                }
            }
        }
        if (warmth <= 0.01) {
            return cloudColor;
        }
        int sunset = effect$sunsetGradient(phase);
        int vanillaR = (cloudColor >> 16) & 0xFF;
        int vanillaG = (cloudColor >> 8) & 0xFF;
        int vanillaB = cloudColor & 0xFF;
        int sunsetR = (sunset >> 16) & 0xFF;
        int sunsetG = (sunset >> 8) & 0xFF;
        int sunsetB = sunset & 0xFF;
        int r = (int) (vanillaR + (sunsetR - vanillaR) * warmth);
        int g = (int) (vanillaG + (sunsetG - vanillaG) * warmth);
        int b = (int) (vanillaB + (sunsetB - vanillaB) * warmth);
        return (cloudColor & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /** Orange -> pink -> violet along the sunset window (phase 0..1). */
    private static int effect$sunsetGradient(double phase) {
        double p = Math.max(0.0, Math.min(1.0, phase));
        int r;
        int g;
        int b;
        if (p < 0.5) {
            double t = p * 2.0;
            r = (int) (0xFF + (0xFF - 0xFF) * t);
            g = (int) (0x9A + (0x5D - 0x9A) * t);
            b = (int) (0x4D + (0x8F - 0x4D) * t);
        } else {
            double t = (p - 0.5) * 2.0;
            r = (int) (0xFF + (0x9B - 0xFF) * t);
            g = (int) (0x5D + (0x6B - 0x5D) * t);
            b = (int) (0x8F + (0xE0 - 0x8F) * t);
        }
        return (r << 16) | (g << 8) | b;
    }

    @Unique
    private int effect$syncRebuildBudget;

    @Unique
    private boolean effect$deferredSyncRebuild;

    /**
     * Smooth chunk updates (batch-2 item 9): with
     * {@code prioritizeChunkUpdates = NEARBY / PLAYER_AFFECTED} vanilla
     * rebuilds every matching dirty section synchronously on the main
     * thread in a single frame — a burst of nearby updates turns into a
     * visible hitch. The budget lets at most
     * {@value #EFFECT_SYNC_REBUILDS_PER_FRAME} sync rebuilds through per
     * frame; the rest keep their dirty flag and are retried on the next
     * frames, so blocks still update promptly, just spread out. The async
     * (deferred) path — the default mode — is untouched.
     */
    @Unique
    private static final int EFFECT_SYNC_REBUILDS_PER_FRAME = 2;

    @Inject(method = "compileSections", at = @At("HEAD"))
    private void effect$resetSyncRebuildBudget(CallbackInfo ci) {
        effect$syncRebuildBudget = EFFECT_SYNC_REBUILDS_PER_FRAME;
        effect$deferredSyncRebuild = false;
    }

    @Redirect(method = "compileSections", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher;rebuildSectionSync(Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;Lnet/minecraft/client/renderer/chunk/RenderRegionCache;)V"))
    private void effect$budgetSyncRebuild(
            SectionRenderDispatcher dispatcher, SectionRenderDispatcher.RenderSection section, RenderRegionCache cache) {
        if (!EffectConfig.get().smoothChunkUpdates || effect$syncRebuildBudget > 0) {
            if (EffectConfig.get().smoothChunkUpdates) {
                effect$syncRebuildBudget--;
            }
            dispatcher.rebuildSectionSync(section, cache);
            return;
        }
        // Budget exhausted: skip the rebuild AND the setNotDirty that
        // follows it, so the section stays dirty and retries next frame.
        effect$deferredSyncRebuild = true;
    }

    @Redirect(method = "compileSections", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;setNotDirty()V"))
    private void effect$conditionalNotDirty(SectionRenderDispatcher.RenderSection section) {
        if (effect$deferredSyncRebuild) {
            effect$deferredSyncRebuild = false;
            return;
        }
        section.setNotDirty();
    }
}
