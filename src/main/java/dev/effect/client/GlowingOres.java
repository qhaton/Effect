package dev.effect.client;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/**
 * Visual glow for ore blocks: the client folds an extra block-light level
 * into the mesh light of these blocks (LightCoordsUtilMixin), so ores read
 * as glowing even in dark caves. Purely client-side lightmap math — the
 * server's own light data, mob spawning and gameplay are untouched.
 */
public final class GlowingOres {

    private static final Map<Block, Integer> LEVELS = build();

    private GlowingOres() {
    }

    private static Map<Block, Integer> build() {
        Map<Block, Integer> map = new HashMap<>();
        put(map, 4, Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE);
        put(map, 5, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
        put(map, 6, Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE, Blocks.NETHER_QUARTZ_ORE);
        put(map, 7, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE, Blocks.NETHER_GOLD_ORE);
        put(map, 9, Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
        return Map.copyOf(map);
    }

    private static void put(Map<Block, Integer> map, int level, Block... blocks) {
        for (Block block : blocks) {
            map.put(block, level);
        }
    }

    public static int level(BlockState state) {
        Integer level = LEVELS.get(state.getBlock());
        return level == null ? 0 : level;
    }
}
