package dev.effect.client;

import dev.effect.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * LambDynamicLights-style dynamic lighting (own implementation): dropped
 * light-emitting blocks and lit items held by entities light up the
 * surrounding blocks.
 *
 * <p>Algorithm follows the LambDynamicLights HOW_DOES_IT_WORK notes: each
 * source contributes {@code luminance * (1 - distance / 7.75)} (7.75 keeps
 * the affected span inside 8 blocks), contributions are max-merged and
 * clamped to 0..15, then folded into the block half of the packed light
 * coordinate by the LevelRenderer mixin.
 *
 * <p>The source list is rebuilt once per client tick and swapped as an
 * immutable array (mesh-building threads only ever read a consistent
 * snapshot). When a source moves by a block or disappears, the sections
 * within its lit radius are marked dirty so the affected meshes rebuild —
 * throttled to one rebuild per source per 100 ms (the "FAST" rebuild mode
 * idea from LambDynamicLights).
 */
public final class DynamicLights {

    /** Light range used by LambDynamicLights: 7.75 blocks. */
    private static final double RANGE = 7.75;
    private static final double RANGE_SQ = RANGE * RANGE;
    /** Minimum ms between section-dirty marks for one moving source. */
    private static final long REBUILD_COOLDOWN_MS = 100;
    /** Maximum number of moving sources that mark sections dirty in one client tick. */
    private static final int MAX_MARKS_PER_TICK = 8;

    public record Source(int id, double x, double y, double z, int luminance) {
    }

    private static volatile Source[] sources = new Source[0];
    /** entity id -> {blockX, blockY, blockZ, lastMarkMillis} */
    private static final Map<Integer, long[]> lastMark = new HashMap<>();

    private DynamicLights() {
    }

    public static void clientTick(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        if (!EffectConfig.get().dynamicLights || level == null) {
            if (sources.length > 0) {
                sources = new Source[0];
            }
            if (!lastMark.isEmpty()) {
                lastMark.clear();
            }
            return;
        }

        List<Source> found = new ArrayList<>();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof ItemEntity item) {
                int luminance = lightOf(item.getItem());
                if (luminance > 0) {
                    found.add(new Source(entity.getId(), item.getX(), item.getY() + 0.25, item.getZ(), luminance));
                }
            } else if (entity instanceof LivingEntity living) {
                int luminance = Math.max(lightOf(living.getMainHandItem()), lightOf(living.getOffhandItem()));
                if (luminance > 0) {
                    found.add(new Source(entity.getId(), living.getX(), living.getEyeY(), living.getZ(), luminance));
                }
            }
        }
        sources = found.toArray(new Source[0]);

        long now = System.currentTimeMillis();
        Set<Integer> present = new HashSet<>();
        int marks = 0;
        for (Source source : sources) {
            present.add(source.id());
            int blockX = (int) Math.floor(source.x());
            int blockY = (int) Math.floor(source.y());
            int blockZ = (int) Math.floor(source.z());
            long[] last = lastMark.get(source.id());
            boolean moved = last == null || last[0] != blockX || last[1] != blockY || last[2] != blockZ;
            if (!moved || (last != null && now - last[3] < REBUILD_COOLDOWN_MS)) {
                continue;
            }
            // Global cap: many moving sources must not dirty hundreds of sections
            // in one tick. Unmarked sources keep their old stamp and are retried next tick.
            if (marks >= MAX_MARKS_PER_TICK) {
                break;
            }
            markLitSections(level, blockX, blockY, blockZ);
            marks++;
            lastMark.put(source.id(), new long[]{blockX, blockY, blockZ, now});
        }
        lastMark.entrySet().removeIf(entry -> {
            if (present.contains(entry.getKey())) {
                return false;
            }
            long[] last = entry.getValue();
            markLitSections(level, (int) last[0], (int) last[1], (int) last[2]);
            return true;
        });
    }

    private static void markLitSections(ClientLevel level, int x, int y, int z) {
        int sx = SectionPos.blockToSectionCoord(x);
        int sy = SectionPos.blockToSectionCoord(y);
        int sz = SectionPos.blockToSectionCoord(z);
        // RANGE 7.75 -> at most one neighbouring section per axis.
        // 26.2: the section-dirty API lives on ClientLevel (LevelExtractor).
        level.setSectionRangeDirty(sx - 1, sy - 1, sz - 1, sx + 1, sy + 1, sz + 1);
    }

    /**
     * Dynamic block-light level at a position; called from mesh-building
     * threads, so it only reads the volatile source snapshot.
     */
    public static int blockLightAt(int x, int y, int z) {
        Source[] snapshot = sources;
        if (snapshot.length == 0) {
            return 0;
        }
        double px = x + 0.5;
        double py = y + 0.5;
        double pz = z + 0.5;
        int best = 0;
        for (Source source : snapshot) {
            double dx = source.x() - px;
            double dy = source.y() - py;
            double dz = source.z() - pz;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq > RANGE_SQ) {
                continue;
            }
            int level = (int) (source.luminance() * (1.0 - Math.sqrt(distSq) / RANGE));
            if (level > best) {
                best = level;
                if (best >= 15) {
                    break;
                }
            }
        }
        return best;
    }

    private static int lightOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (stack.getItem() instanceof BlockItem blockItem) {
            BlockState state = blockItem.getBlock().defaultBlockState();
            return state.getLightEmission();
        }
        return 0;
    }
}
