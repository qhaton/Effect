package dev.effect.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Skip the whole debug-gizmo pass when nothing that draws gizmos is active.
 *
 * <p>Vanilla {@code DebugRenderer.emitGizmos} allocates a fresh
 * {@code DebugValueAccess}, re-reads the renderer list and iterates it every
 * frame — even on frames where no debug entry is enabled. Effect's own F3
 * default profile (cleanF3) is overlay-only, so those five entries
 * (FPS/TPS/memory/position/biome) keep the list non-empty without being able
 * to draw gizmos; the real gate is therefore the renderer list itself.
 *
 * <p>The list always contains the (unconditional) ChunkCullingDebugRenderer,
 * so the gate opens the full path whenever the list holds a real gizmo
 * renderer, when the two section-path sub-toggles are on, or when the camera
 * has a captured frustum (the capture path draws outlines of the frustum
 * itself, which is not an entry-driven gizmo).
 */
@Mixin(DebugRenderer.class)
public class DebugRendererMixin {

    @Shadow
    private List<DebugRenderer.SimpleDebugRenderer> renderers;

    @Inject(
            method = "emitGizmos(Lnet/minecraft/client/renderer/culling/Frustum;DDDF)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void effect$skipIdleDebugRenderers(
            Frustum frustum, double camX, double camY, double camZ, float partialTicks, CallbackInfo ci
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (this.renderers.size() > 1) {
            return;
        }
        if (minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.CHUNK_SECTION_PATHS)
                || minecraft.debugEntries.isCurrentlyEnabled(DebugScreenEntries.CHUNK_SECTION_VISIBILITY)) {
            return;
        }
        if (minecraft.gameRenderer.mainCamera().getCapturedFrustum() != null) {
            return;
        }
        ci.cancel();
    }
}
