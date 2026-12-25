package dev.effect.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.effect.client.ConnectedGlass;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Routes every emitted block quad of the tesselation pipeline through
 * {@link ConnectedGlass}, which may return a UV-cropped copy for glass faces
 * in the middle of a same-block surface. Lighting is prepared from the
 * original quad's positions before this point, so only texture coordinates
 * change; all other blocks pass the quad through untouched.
 */
@Mixin(ModelBlockRenderer.class)
public class ModelBlockRendererMixin {

    @WrapOperation(
            method = {"tesselateAmbientOcclusion", "tesselateFlat"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;putQuadWithTint(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/resources/model/geometry/BakedQuad;)V"
            )
    )
    private void effect$connectedGlass(
            ModelBlockRenderer self,
            BlockQuadOutput output,
            float x,
            float y,
            float z,
            BlockAndTintGetter level,
            BlockState state,
            BlockPos pos,
            BakedQuad quad,
            Operation<Void> original
    ) {
        original.call(self, output, x, y, z, level, state, pos, ConnectedGlass.cropIfSurrounded(quad, level, state, pos));
    }
}
