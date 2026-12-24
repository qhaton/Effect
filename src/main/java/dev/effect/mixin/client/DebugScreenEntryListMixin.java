package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Map;

/**
 * Clean F3: when the overlay is reset to the vanilla DEFAULT profile (no
 * user customisation yet), Effect swaps in a minimal entry set — FPS, TPS,
 * memory, position and biome. Everything else defaults to NEVER, so the
 * overlay shows only what matters. The swap only matches the pristine
 * default profile by identity: any custom profile loaded from
 * debug-profile.json or edited through the F3 options screen is untouched.
 */
@Mixin(DebugScreenEntryList.class)
public class DebugScreenEntryListMixin {

    @ModifyVariable(method = "resetStatuses", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Map<Identifier, DebugScreenEntryStatus> effect$cleanDefaultProfile(Map<Identifier, DebugScreenEntryStatus> statuses) {
        if (EffectConfig.get().cleanF3 && statuses == DebugScreenEntries.PROFILES.get(DebugScreenProfile.DEFAULT)) {
            return Map.of(
                    DebugScreenEntries.FPS, DebugScreenEntryStatus.IN_OVERLAY,
                    DebugScreenEntries.TPS, DebugScreenEntryStatus.IN_OVERLAY,
                    DebugScreenEntries.MEMORY, DebugScreenEntryStatus.IN_OVERLAY,
                    DebugScreenEntries.PLAYER_POSITION, DebugScreenEntryStatus.IN_OVERLAY,
                    DebugScreenEntries.BIOME, DebugScreenEntryStatus.IN_OVERLAY
            );
        }
        return statuses;
    }
}
