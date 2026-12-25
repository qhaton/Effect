package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundEventRegistration;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * c418only-style music filter. Inside {@code SoundManager$Preparations}
 * every vanilla {@code music.*} event is reduced to the tracks whose file
 * name contains "c418", so the post-1.16 composers never play; music discs
 * ({@code music_disc.*}) are untouched.
 *
 * <p>Events that carry no c418 track at all (biome-specific pools) are
 * replaced from a pool collected during the same reload, so they still play
 * c418 instead of silence. The pool is validated by vanilla
 * {@code validateSoundResource} like every other entry, so stale paths are
 * dropped automatically. If the pool is empty the original list is kept.
 *
 * <p>The event id is captured from the single {@code registry.get} call in
 * {@code handleRegistration} and consumed by the {@code getSounds} redirect
 * that runs a few instructions later in the same method.
 */
@Mixin(targets = "net.minecraft.client.sounds.SoundManager$Preparations")
public class SoundManagerMixin {

    /** Per-preparation pool: a new reload starts empty, so stale packs cannot leak in. */
    @Unique
    private final List<Sound> effect$c418Pool = new ArrayList<>();

    @Unique
    private Identifier effect$currentEvent;

    @Redirect(method = "handleRegistration", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object effect$captureEvent(Map<Object, Object> registry, Object key) {
        if (key instanceof Identifier id) {
            this.effect$currentEvent = id;
        }
        return registry.get(key);
    }

    @Redirect(method = "handleRegistration", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/sounds/SoundEventRegistration;getSounds()Ljava/util/List;"))
    private List<Sound> effect$onlyC418(SoundEventRegistration registration) {
        List<Sound> sounds = registration.getSounds();
        Identifier event = this.effect$currentEvent;
        if (event == null) {
            return sounds;
        }

        List<Sound> c418 = new ArrayList<>();
        for (Sound sound : sounds) {
            if (effect$isC418(sound)) {
                c418.add(sound);
                Identifier location = sound.getLocation();
                boolean known = false;
                for (Sound pooled : this.effect$c418Pool) {
                    if (pooled.getLocation().equals(location)) {
                        known = true;
                        break;
                    }
                }
                if (!known) {
                    this.effect$c418Pool.add(sound);
                }
            }
        }

        boolean vanillaMusic = "minecraft".equals(event.getNamespace()) && event.getPath().startsWith("music.");
        if (!EffectConfig.get().onlyC418Music || !vanillaMusic) {
            return sounds;
        }
        if (!c418.isEmpty()) {
            return c418;
        }
        return this.effect$c418Pool.isEmpty() ? sounds : new ArrayList<>(this.effect$c418Pool);
    }

    @Unique
    private static boolean effect$isC418(Sound sound) {
        String path = sound.getLocation().getPath().toLowerCase();
        return path.contains("c418");
    }
}
