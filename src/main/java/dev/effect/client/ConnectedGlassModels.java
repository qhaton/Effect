package dev.effect.client;

import dev.effect.EffectConfig;
import dev.effect.EffectMod;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Predicate;

/**
 * Registers the connected-glass model wrapper through fabric's model-loading
 * API — the exact mechanism Continuity uses on 26.2 (its
 * {@code ModelWrappingHandler} wraps baked block-state models in the
 * {@code wrap_last} phase, where connected textures are supposed to run).
 *
 * <p>Why this replaces the old ModelBlockRenderer hook: fabric-api's
 * SectionCompilerMixin redirects the vanilla
 * {@code ModelBlockRenderer.tesselateBlock} call to fabric's
 * {@code AltModelBlockRenderer}, so vanilla tessellation code (and anything
 * hooked into it) never executes for chunk meshes. The wrapper below rides
 * the fabric pipeline itself: during {@code emitQuads} it pushes a
 * {@code QuadTransform} that crops frame edges between same-glass blocks.
 *
 * <p>{@code createGeometryKey} returns {@code null} (like Continuity's
 * CtmBlockStateModel): the geometry now depends on block NEIGHBOURS, so
 * baked meshes must not be cached across positions.
 */
public final class ConnectedGlassModels {

    private static int wrappedModels;

    private ConnectedGlassModels() {
    }

    public static void init() {
        ModelLoadingPlugin.register(ctx ->
                ctx.modifyBlockModelAfterBake().register(ModelModifier.WRAP_LAST_PHASE, (model, mctx) -> {
                    if (ConnectedGlass.glassKind(mctx.state().getBlock()) != 0) {
                        return model;
                    }
                    if (wrappedModels < 8) {
                        wrappedModels++;
                        EffectMod.LOGGER.debug("[Effect] glass: wrapped model for {}", mctx.state());
                    }
                    return new GlassBlockStateModel(model);
                }));
        EffectMod.LOGGER.debug("[Effect] glass: connected-glass wrapper registered (fabric wrap_last phase)");
    }

    static final class GlassBlockStateModel extends WrapperBlockStateModel {

        GlassBlockStateModel(BlockStateModel wrapped) {
            super(wrapped);
        }

        @Override
        public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos,
                              BlockState state, RandomSource random, Predicate<Direction> cullTest) {
            if (!EffectConfig.get().connectedGlass) {
                super.emitQuads(emitter, level, pos, state, random, cullTest);
                return;
            }
            SpriteFinder finder;
            try {
                finder = SpriteFinders.forAtlas(Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS));
            } catch (RuntimeException e) {
                super.emitQuads(emitter, level, pos, state, random, cullTest);
                return;
            }
            emitter.pushTransform(quad -> ConnectedGlass.transformQuad(quad, finder, level, pos, state));
            super.emitQuads(emitter, level, pos, state, random, cullTest);
            emitter.popTransform();
        }

        @Override
        public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos,
                                        BlockState state, RandomSource random) {
            // Geometry depends on the block's neighbours; never cacheable.
            return null;
        }
    }
}
