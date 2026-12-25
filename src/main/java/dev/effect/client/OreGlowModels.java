package dev.effect.client;

import dev.effect.EffectConfig;
import dev.effect.EffectMod;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;
import java.util.function.Predicate;

/**
 * Glowing ore minerals (user request): only the mineral chunks INSIDE the
 * ore texture glow, the stone around them stays lit normally. This is the
 * OptiFine/Continuity "emissive" approach ( researched from Continuity's
 * 26.2 sources): for every ore quad an extra overlay quad is emitted that
 * uses a mask sprite (mineral pixels only, shipped in
 * assets/minecraft/textures/effectglow/) rendered on the cutout layer with the
 * emissive full-bright flag; the stone pixels of the mask are transparent so
 * only the mineral chunks light up.
 *
 * <p>Masks are generated from the EXACT 26.2 vanilla ore textures by
 * differencing against the base texture (stone/deepslate/netherrack), see
 * tools/make_ore_masks.py. The mask sprites join the block atlas through
 * assets/minecraft/atlases/blocks.json (vanilla merges atlas JSONs from all
 * namespaces; the atlas JSON and the mask textures both live under the
 * minecraft namespace). Overlay emission follows Continuity's
 * EmissiveBlockStateModel:
 * a scratch {@link MutableMesh} collects copies of ore quads during the
 * transform, then outputs them after the wrapped model finished.
 */
public final class OreGlowModels {

    /** Block-id file names that have an emissive mask (assets effectglow/). */
    private static final Set<String> ORE_NAMES = Set.of(
            "coal_ore", "iron_ore", "copper_ore", "gold_ore", "redstone_ore",
            "lapis_ore", "diamond_ore", "emerald_ore",
            "deepslate_coal_ore", "deepslate_iron_ore", "deepslate_copper_ore",
            "deepslate_gold_ore", "deepslate_redstone_ore", "deepslate_lapis_ore",
            "deepslate_diamond_ore", "deepslate_emerald_ore",
            "nether_gold_ore", "nether_quartz_ore");

    private static final Identifier MASK_PREFIX = Identifier.fromNamespaceAndPath("minecraft", "effectglow/");
    private static int wrappedModels;

    private OreGlowModels() {
    }

    public static void init() {
        ModelLoadingPlugin.register(ctx ->
                ctx.modifyBlockModelAfterBake().register(ModelModifier.WRAP_LAST_PHASE, (model, mctx) -> {
                    Identifier id = BuiltInRegistries.BLOCK.getKey(mctx.state().getBlock());
                    if (!EffectConfig.get().glowingOres || !ORE_NAMES.contains(id.getPath())) {
                        return model;
                    }
                    if (wrappedModels < 4) {
                        wrappedModels++;
                        EffectMod.LOGGER.debug("[Effect] ores: emissive wrapper for {}", id);
                    }
                    return new OreBlockStateModel(model);
                }));
        EffectMod.LOGGER.debug("[Effect] ores: emissive wrapper registered (Continuity-style masks)");
    }

    static final class OreBlockStateModel extends WrapperBlockStateModel {

        OreBlockStateModel(BlockStateModel wrapped) {
            super(wrapped);
        }

        @Override
        public void emitQuads(QuadEmitter emitter, BlockAndTintGetter level, BlockPos pos,
                              BlockState state, RandomSource random, Predicate<Direction> cullTest) {
            if (!EffectConfig.get().glowingOres) {
                super.emitQuads(emitter, level, pos, state, random, cullTest);
                return;
            }
            TextureAtlas atlas;
            SpriteFinder finder;
            try {
                atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
                finder = SpriteFinders.forAtlas(atlas);
            } catch (RuntimeException e) {
                super.emitQuads(emitter, level, pos, state, random, cullTest);
                return;
            }
            // Renderer.get() MUST NOT be cached in a static field: the active
            // renderer plug-in registers only after client init (a static
            // initializer here crashes the entrypoint - seen in the field).
            // At chunk-build time it is always registered.
            MutableMesh scratch = Renderer.get().mutableMesh();
            QuadEmitter scratchEmitter = scratch.emitter();
            emitter.pushTransform(quad -> {
                TextureAtlasSprite sprite = finder.find(quad);
                Identifier spriteId = sprite.contents().name();
                if (!"minecraft".equals(spriteId.getNamespace())) {
                    return true;
                }
                String path = spriteId.getPath();
                String file = path.substring(path.lastIndexOf('/') + 1);
                if (!ORE_NAMES.contains(file)) {
                    return true;
                }
                Identifier maskId = MASK_PREFIX.withPath(MASK_PREFIX.getPath() + file);
                TextureAtlasSprite mask = atlas.getSprite(maskId);
                if (mask == null || !maskId.equals(mask.contents().name())) {
                    return true;
                }
                scratchEmitter.copyFrom(quad);
                scratchEmitter.emissive(true).diffuseShade(false).ambientOcclusion(TriState.FALSE);
                if (quad.chunkLayer() == ChunkSectionLayer.SOLID) {
                    scratchEmitter.chunkLayer(ChunkSectionLayer.CUTOUT);
                }
                interpolateUv(scratchEmitter, sprite, mask);
                scratchEmitter.emit();
                return true;
            });
            super.emitQuads(emitter, level, pos, state, random, cullTest);
            emitter.popTransform();
            scratch.outputTo(emitter);
            scratch.clear();
        }

        @Override
        public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos,
                                        BlockState state, RandomSource random) {
            // Overlay geometry matches the wrapped model 1:1, so the vanilla
            // key stays valid - pass through.
            return super.createGeometryKey(level, pos, state, random);
        }
    }

    /** Remaps quad UVs from the ore sprite onto the mask sprite (same 16x16 layout). */
    private static void interpolateUv(MutableQuadView quad, TextureAtlasSprite ore, TextureAtlasSprite mask) {
        float oreMinU = ore.getU0();
        float oreMinV = ore.getV0();
        float maskMinU = mask.getU0();
        float maskMinV = mask.getV0();
        float uFactor = (mask.getU1() - maskMinU) / (ore.getU1() - oreMinU);
        float vFactor = (mask.getV1() - maskMinV) / (ore.getV1() - oreMinV);
        for (int i = 0; i < 4; i++) {
            quad.uv(i,
                    maskMinU + (quad.u(i) - oreMinU) * uFactor,
                    maskMinV + (quad.v(i) - oreMinV) * vFactor);
        }
    }
}
