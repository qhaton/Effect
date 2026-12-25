package dev.effect.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.effect.EffectConfig;
import dev.effect.client.VerticalSections;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draw-time vertical section limit (draw half) + gradient sunset clouds +
 * smooth chunk updates, adapted to the final 26.2 renderer.
 *
 * <p>26.2 ground truth (final jar):
 * <ul>
 *   <li>the block-entity extraction moved to {@code LevelExtractor} — its
 *       iterator redirect lives in {@link LevelExtractorMixin} now;</li>
 *   <li>per-block mesh light moved to {@code LightCoordsUtil} — the dynamic
 *       light fold lives in {@link LightCoordsUtilMixin} now;</li>
 *   <li>the camera accessor is {@code GameRenderer#mainCamera()};</li>
 *   <li>the day phase vanilla feeds the sky is {@code gameTime % 24000};</li>
 *   <li>{@code compileSections(CameraRenderState)} rebuilds dirty sections
 *       via {@code RenderSection#compileSync(region)} / {@code compileAsync};
 *       the dirty flag is already cleared at extraction time
 *       ({@code LevelExtractor} calls {@code dirtyState.setNotDirty()}), so
 *       skipping a sync rebuild would LOSE the update — the budget instead
 *       degrades the rebuild to {@code compileAsync}, which still happens
 *       but on the worker pool, off the main thread.</li>
 * </ul>
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    /**
     * Draw-time vertical section limit (draw half). The shared draw-group
     * builder {@code extractSectionDrawGroups} (used by both the separated
     * and MultiDraw indirect draw paths) iterates {@code visibleSections}
     * through {@code iterator()} — that one call is redirected here. The
     * filtered COPY is returned; vanilla's lists are never mutated, so
     * occlusion graph traversal, translucency resorting, F3 stats and debug
     * renderers keep the full view of the world.
     */
    @Redirect(
            method = "extractSectionDrawGroups",
            at = @At(
                    value = "INVOKE",
                    target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"
            )
    )
    private ObjectListIterator<SectionRenderDispatcher.RenderSection> effect$verticalSectionLimitOnDraw(
            ObjectArrayList<SectionRenderDispatcher.RenderSection> sections) {
        ObjectArrayList<SectionRenderDispatcher.RenderSection> filtered = VerticalSections.filter(sections);
        return (filtered != null ? filtered : sections).iterator();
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
    @ModifyVariable(method = "addCloudsPass", at = @At("HEAD"), argsOnly = true, ordinal = 5)
    private int effect$gradientCloudColor(int cloudColor) {
        if (!EffectConfig.get().gradientClouds) {
            return cloudColor;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return cloudColor;
        }
        // Same phase value vanilla feeds the sky shader
        // (GlobalSettingsUniform: gameTime % 24000).
        long time = minecraft.level.getGameTime() % 24000L;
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

    /**
     * Smooth chunk updates (batch-2 item 9): with
     * {@code prioritizeChunkUpdates = NEARBY / PLAYER_AFFECTED} vanilla
     * rebuilds every matching dirty section synchronously on the main
     * thread in a single frame — a burst of nearby updates turns into a
     * visible hitch. The budget lets at most
     * {@value #EFFECT_SYNC_REBUILDS_PER_FRAME} sync rebuilds through per
     * frame; the rest are downgraded to {@code compileAsync}, so blocks
     * still update promptly (a frame or two later) without the main-thread
     * burst. The deferred (async) default path is untouched.
     */
    @Unique
    private int effect$syncRebuildBudget;

    @Unique
    private static final int EFFECT_SYNC_REBUILDS_PER_FRAME = 2;

    @Inject(method = "compileSections", at = @At("HEAD"))
    private void effect$resetSyncRebuildBudget(CallbackInfo ci) {
        effect$syncRebuildBudget = EFFECT_SYNC_REBUILDS_PER_FRAME;
    }

    @Redirect(method = "compileSections", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;compileSync(Lnet/minecraft/client/renderer/chunk/RenderSectionRegion;)V"))
    private void effect$budgetSyncRebuild(
            SectionRenderDispatcher.RenderSection section, RenderSectionRegion region) {
        if (!EffectConfig.get().smoothChunkUpdates || effect$syncRebuildBudget > 0) {
            if (EffectConfig.get().smoothChunkUpdates) {
                effect$syncRebuildBudget--;
            }
            section.compileSync(region);
            return;
        }
        // Budget exhausted: the dirty flag was already cleared at extraction
        // time (LevelExtractor calls dirtyState.setNotDirty()), so skipping
        // outright would lose the update — degrade to the worker pool
        // instead, keeping the world correct and the main thread smooth.
        section.compileAsync(region);
    }

    /**
     * Smooth world transitions: the section fade-in duration vanilla reads
     * here is {@code options.chunkSectionFadeInTime * 1000}. Vanilla
     * {@code Mth.floor(double)} returns an {@code int} (widened to the long
     * {@code fadeDuration} at the call site — the true-26.2 sources have no
     * {@code Mth.floor(D)J}), and this is the only {@code Mth.floor} call in
     * the method, so the expression redirect is unambiguous. With
     * {@code smoothWorldLoad} the fade is floored at 700 ms so freshly loaded
     * sections appear gradually even when the vanilla option is 0 — a
     * render-side value only, user options are never written.
     */
    @ModifyExpressionValue(method = "compileSections", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/util/Mth;floor(D)I"
    ))
    private int effect$fadeFloor(int original) {
        if (EffectConfig.get().smoothWorldLoad && original < 700) {
            return 700;
        }
        return original;
    }
}
