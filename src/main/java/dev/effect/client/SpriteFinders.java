package dev.effect.client;

import net.minecraft.client.renderer.texture.SpriteFinder;
import net.minecraft.client.renderer.texture.TextureAtlas;

/**
 * Per-thread cache of {@link SpriteFinder} instances.
 *
 * <p>Connected glass and glowing ores look up sprites for every block they
 * mesh. Creating a finder per block costs far more than the lookup, and chunk
 * meshing runs on many threads at once. The cache keeps one finder per thread
 * and rebuilds it only when the atlas object changes (a resource reload
 * creates a new atlas).</p>
 */
public final class SpriteFinders {

    private record Entry(TextureAtlas atlas, SpriteFinder finder) {
    }

    private static final ThreadLocal<Entry> CACHE = new ThreadLocal<>();

    private SpriteFinders() {
    }

    public static SpriteFinder forAtlas(TextureAtlas atlas) {
        Entry entry = CACHE.get();
        if (entry != null && entry.atlas() == atlas) {
            return entry.finder();
        }
        SpriteFinder finder = atlas.spriteFinder();
        CACHE.set(new Entry(atlas, finder));
        return finder;
    }
}
