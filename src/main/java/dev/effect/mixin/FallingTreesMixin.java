package dev.effect.mixin;

import dev.effect.EffectConfig;
import dev.effect.EffectMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;

/**
 * Panda Falling Trees (GPL-3.0): breaking the bottom log of a tree collapses
 * the entire tree instead of breaking one block at a time. When a tagged log
 * is broken directly under a continuing trunk, the tree is analyzed and the
 * rest of the trunk and canopy are broken in one pass: the trunk column is
 * walked upward from the broken log, then every leaf attached to the top
 * trunk block is collected, and the whole thing is removed top-to-bottom in
 * the same tick — logs drop their vanilla item drops via the normal vanilla
 * player-destroy sequence, leaves vanish the way vanilla canopy decay
 * leaves go.
 *
 * <p>The simulation is intentionally bounded (max trunk height and max leaf
 * count) so it cannot freeze the server on unusual constructions.</p>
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

    @Unique
    private static final int LEAF_RADIUS = 3;

    @Unique
    private static final int LEAF_HEIGHT = 1;

    @Unique
    private boolean effect$captureActive;

    @Unique
    private int effect$capturedX;

    @Unique
    private int effect$capturedY;

    @Unique
    private int effect$capturedZ;

    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z", at = @At("HEAD"))
    private void effect$captureLogBreak(BlockPos pos, CallbackInfo ci) {
        if (!EffectConfig.get().fallingTrees) {
            effect$captureActive = false;
            return;
        }
        BlockState state = this.level.getBlockState(pos);
        if (state.isAir() || !state.is(BlockTags.LOGS)) {
            effect$captureActive = false;
            return;
        }
        // Only trunks that continue upward — a lone log is not a tree.
        BlockState above = this.level.getBlockState(pos.above());
        if (!above.is(BlockTags.LOGS)) {
            effect$captureActive = false;
            return;
        }
        effect$captureActive = true;
        effect$capturedX = pos.getX();
        effect$capturedY = pos.getY();
        effect$capturedZ = pos.getZ();
    }

    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z", at = @At("TAIL"))
    private void effect$collapseTree(BlockPos destroyedPos, CallbackInfo ci) {
        if (!effect$captureActive) {
            return;
        }
        effect$captureActive = false;
        // Guard: if the vanilla break was cancelled (e.g. the tool cannot
        // mine this block), the base log is still there and the tree must
        // NOT be collapsed.
        BlockPos basePos = new BlockPos(effect$capturedX, effect$capturedY, effect$capturedZ);
        if (!this.level.getBlockState(basePos).isAir()) {
            return;
        }
        try {
            effect$collapseTreeAt(this.level, this.player, effect$capturedX, effect$capturedY, effect$capturedZ);
        } catch (RuntimeException e) {
            EffectMod.LOGGER.debug("[Effect] falling trees skipped: {}", e.toString());
        }
    }

    @Unique
    private void effect$collapseTreeAt(ServerLevel level, Player player, int x, int baseY, int z) {
        // Walk the trunk upward from the broken log (inclusive, minus the
        // broken block itself).
        List<BlockPos> trunk = new ArrayList<>();
        for (int y = baseY + 1; y <= baseY + MAX_TRUNK; y++) {
            BlockState state = level.getBlockState(new BlockPos(x, y, z));
            if (!state.is(BlockTags.LOGS)) {
                break;
            }
            trunk.add(new BlockPos(x, y, z));
        }
        if (trunk.isEmpty()) {
            return;
        }
        BlockPos top = trunk.get(trunk.size() - 1);

        // Collect canopy leaves: radius around the top log, a few blocks up.
        List<BlockPos> leaves = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        for (int dy = -LEAF_HEIGHT; dy <= LEAF_HEIGHT + 2; dy++) {
            for (int dx = -LEAF_RADIUS; dx <= LEAF_RADIUS; dx++) {
                for (int dz = -LEAF_RADIUS; dz <= LEAF_RADIUS; dz++) {
                    BlockPos pos = top.offset(dx, dy, dz);
                    if (visited.contains(pos)) {
                        continue;
                    }
                    visited.add(pos);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(BlockTags.LEAVES)) {
                        leaves.add(pos);
                        if (leaves.size() >= MAX_LEAVES) {
                            break;
                        }
                    }
                }
            }
        }

        // Combine and sort top-to-bottom. The base log itself is already
        // removed by the vanilla break — do not try to break it again.
        List<BlockPos> toBreak = new ArrayList<>(trunk);
        toBreak.addAll(leaves);
        toBreak.sort((a, b) -> Long.compare((long) b.getY(), (long) a.getY()));

        for (BlockPos pos : toBreak) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            Block block = state.getBlock();
            BlockEntity blockEntity = level.getBlockEntity(pos);
            BlockState adjustedState = block.playerWillDestroy(level, pos, state, player);
            boolean changed = level.removeBlock(pos, false);
            if (changed) {
                block.destroy(level, pos, adjustedState);
            }
            if (changed && state.is(BlockTags.LOGS) && !player.preventsBlockDrops()) {
                ItemStack itemStack = player.getMainHandItem();
                ItemStack destroyedWith = itemStack.copy();
                if (player.hasCorrectToolForDrops(adjustedState)) {
                    itemStack.mineBlock(level, adjustedState, pos, player);
                    block.playerDestroy(level, player, pos, adjustedState, blockEntity, destroyedWith);
                }
            }
        }
        EffectMod.LOGGER.debug("[Effect] falling trees collapsed {} blocks ({} logs, {} leaves)",
                toBreak.size(), trunk.size(), leaves.size());
    }
}
