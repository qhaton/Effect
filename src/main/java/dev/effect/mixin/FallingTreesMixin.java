package dev.effect.mixin;

import dev.effect.EffectConfig;
import dev.effect.EffectMod;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Falling trees: breaking the bottom log of a trunk that continues upward
 * also removes the rest of the trunk (same block type) and the leaves that
 * are connected to it.
 *
 * <p>Safety rules, all enforced before anything is removed:</p>
 * <ul>
 *   <li>The whole trunk is checked first. If the player may not break any
 *       trunk block (spawn protection, claims, adventure rules, other mods
 *       via {@link PlayerBlockBreakEvents#BEFORE}), nothing is removed.</li>
 *   <li>Leaves are only taken if they are reached by a flood fill from the
 *       trunk through other leaves, and never if they are player-placed
 *       ({@code persistent=true}). Leaves that the player may not break are
 *       left in place.</li>
 *   <li>Searches are bounded by trunk height, horizontal reach and leaf count.</li>
 * </ul>
 *
 * <p>Drops are granted like vanilla drops for each removed log, but no extra
 * tool durability is spent: the vanilla break of the base log already did.</p>
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class FallingTreesMixin {

    @Shadow
    protected ServerLevel level;

    @Shadow
    protected ServerPlayer player;

    @Unique
    private static final int MAX_TRUNK = 32;

    @Unique
    private static final int MAX_LEAVES = 400;

    /** Horizontal distance from the trunk column that a leaf may have. */
    @Unique
    private static final int LEAF_REACH = 4;

    /** How far above the top log leaves are considered. */
    @Unique
    private static final int LEAF_ABOVE = 3;

    /** How far below the base log leaves are considered. */
    @Unique
    private static final int LEAF_BELOW = 1;

    @Unique
    private BlockPos effect$basePos;

    @Unique
    private Block effect$baseBlock;

    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z", at = @At("HEAD"))
    private void effect$captureLogBreak(BlockPos pos, CallbackInfo ci) {
        effect$basePos = null;
        effect$baseBlock = null;
        if (!EffectConfig.get().fallingTrees) {
            return;
        }
        BlockState state = this.level.getBlockState(pos);
        if (!state.is(BlockTags.LOGS)) {
            return;
        }
        // Only a trunk that continues upward counts as a tree.
        if (!this.level.getBlockState(pos.above()).is(state.getBlock())) {
            return;
        }
        effect$basePos = pos.immutable();
        effect$baseBlock = state.getBlock();
    }

    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z", at = @At("TAIL"))
    private void effect$collapseTree(BlockPos destroyedPos, CallbackInfo ci) {
        BlockPos base = effect$basePos;
        Block baseBlock = effect$baseBlock;
        effect$basePos = null;
        effect$baseBlock = null;
        if (base == null || baseBlock == null) {
            return;
        }
        // If vanilla refused the break, the base log is still there and the
        // tree must stay intact.
        if (!this.level.getBlockState(base).isAir()) {
            return;
        }
        try {
            effect$collapse(base, baseBlock);
        } catch (RuntimeException e) {
            EffectMod.LOGGER.debug("[Effect] falling trees skipped: {}", e.toString());
        }
    }

    @Unique
    private void effect$collapse(BlockPos base, Block baseBlock) {
        // 1. Trunk: contiguous blocks of the same type above the broken log.
        List<BlockPos> trunk = new ArrayList<>();
        for (int i = 1; i <= MAX_TRUNK; i++) {
            BlockPos pos = base.above(i);
            if (!this.level.getBlockState(pos).is(baseBlock)) {
                break;
            }
            trunk.add(pos);
        }
        if (trunk.isEmpty()) {
            return;
        }

        // 2. All-or-nothing permission check on the trunk.
        for (BlockPos pos : trunk) {
            if (!effect$mayBreak(pos)) {
                return;
            }
        }

        // 3. Leaves connected to the trunk; skip the ones we may not break.
        List<BlockPos> targets = new ArrayList<>(trunk);
        for (BlockPos leaf : effect$collectConnectedLeaves(base, trunk)) {
            if (effect$mayBreak(leaf)) {
                targets.add(leaf);
            }
        }

        // 4. Remove top-to-bottom so nothing is left floating mid-fall.
        targets.sort((a, b) -> Integer.compare(b.getY(), a.getY()));
        ItemStack tool = this.player.getMainHandItem();
        for (BlockPos pos : targets) {
            BlockState state = this.level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            Block block = state.getBlock();
            boolean isLog = state.is(BlockTags.LOGS);
            BlockEntity blockEntity = this.level.getBlockEntity(pos);
            BlockState adjusted = block.playerWillDestroy(this.level, pos, state, this.player);
            if (!this.level.removeBlock(pos, false)) {
                continue;
            }
            block.destroy(this.level, pos, adjusted);
            if (isLog && !this.player.preventsBlockDrops() && this.player.hasCorrectToolForDrops(adjusted)) {
                block.playerDestroy(this.level, this.player, pos, adjusted, blockEntity, tool.copy());
            }
        }
        EffectMod.LOGGER.debug("[Effect] falling trees removed {} blocks", targets.size());
    }

    /** Vanilla spawn/adventure rules plus other mods' break permission events. */
    @Unique
    private boolean effect$mayBreak(BlockPos pos) {
        if (!this.level.mayInteract(this.player, pos)) {
            return false;
        }
        BlockState state = this.level.getBlockState(pos);
        if (this.player.blockActionRestricted(this.level, pos,
                ((ServerPlayerGameMode) (Object) this).getGameModeForPlayer())) {
            return false;
        }
        return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(
                this.level, this.player, pos, state, this.level.getBlockEntity(pos));
    }

    /**
     * Flood fill through leaves, starting from leaves touching the trunk.
     * Persistent (player-placed) leaves are neither taken nor traversed.
     */
    @Unique
    private List<BlockPos> effect$collectConnectedLeaves(BlockPos base, List<BlockPos> trunk) {
        BlockPos top = trunk.get(trunk.size() - 1);
        int minY = base.getY() - LEAF_BELOW;
        int maxY = top.getY() + LEAF_ABOVE;

        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        List<BlockPos> leaves = new ArrayList<>();

        for (BlockPos log : trunk) {
            for (Direction dir : Direction.values()) {
                BlockPos candidate = log.relative(dir);
                if (seen.add(candidate) && isNaturalLeaf(candidate)) {
                    queue.add(candidate);
                }
            }
        }

        while (!queue.isEmpty() && leaves.size() < MAX_LEAVES) {
            BlockPos pos = queue.poll();
            leaves.add(pos);
            for (Direction dir : Direction.values()) {
                BlockPos next = pos.relative(dir);
                if (!seen.add(next)) {
                    continue;
                }
                if (next.getY() < minY || next.getY() > maxY) {
                    continue;
                }
                if (Math.abs(next.getX() - base.getX()) > LEAF_REACH
                        || Math.abs(next.getZ() - base.getZ()) > LEAF_REACH) {
                    continue;
                }
                if (isNaturalLeaf(next)) {
                    queue.add(next);
                }
            }
        }
        return leaves;
    }

    @Unique
    private boolean isNaturalLeaf(BlockPos pos) {
        BlockState state = this.level.getBlockState(pos);
        if (!state.is(BlockTags.LEAVES)) {
            return false;
        }
        return !(state.hasProperty(LeavesBlock.PERSISTENT) && state.getValue(LeavesBlock.PERSISTENT));
    }
}
