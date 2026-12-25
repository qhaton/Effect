package dev.effect;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * File-based configuration for Effect.
 *
 * <p>Only client-side, reversible optimizations are represented here. In
 * particular, there are deliberately no switches for cancelling server entity
 * ticks, skipping light updates, or changing the chunk loading radius: those
 * operations can change authoritative gameplay or make chunks disappear.
 */
public final class EffectConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("effect.json");

    /** Experimental client-only draw-distance culling. It can cause visual pop-in. */
    public boolean enableEntityRenderCulling = false;
    public int entityRenderCullDistance = 96;

    /** Client-only global particle budget. Negative means unlimited. */
    public boolean enableParticleLimit = false;
    public int maxParticles = 2000;

    /**
     * Fixed FPS cap for menu screens. The former {@code interfaceFpsLimit}
     * setting was removed on request: UI always runs at this cap while a
     * screen is open; gameplay FPS is unaffected.
     */
    public static final int INTERFACE_FPS_LIMIT = 30;

    /**
     * FPS cap while a screen is open. Default 30 (the fixed value Effect has
     * always shipped). Set a higher value in effect.json (e.g. 60) for smooth
     * scrolling and hover animations in menus. Clamped to 30..240 on load.
     */
    public int interfaceFpsLimit = INTERFACE_FPS_LIMIT;

    /**
     * c418only-style filter: inside vanilla {@code music.*} events only tracks
     * whose file name contains "c418" survive, so post-1.16 composers never
     * play. Events without any c418 track fall back to a pool collected during
     * the same reload (or to the original list if the pool is empty).
     */
    public boolean onlyC418Music = true;

    /** Lay dropped items flat on the ground and tumble them while airborne. */
    public boolean flatItemDrops = true;

    /** Blur the world behind in-game GUIs (inventories, containers, chat). */
    public boolean blurAllGuis = false;

    /** Ease fog colour changes (biome borders, weather) instead of stepping. */
    public boolean smoothBiomeFog = true;

    /** Replace the pristine default F3 profile with a minimal entry set. */
    public boolean cleanF3 = true;

    /** Apply language changes without a full resource-pack reload. */
    public boolean fastLanguageSwitch = true;

    /** Skip the fake world-creation delay and the 7x7 join-area wait (Ksyxis). */
    public boolean fastWorldJoin = true;

    /** Save single-player worlds in the background when returning to the menu (FastQuit). */
    public boolean fastQuit = true;

    /**
     * LambDynamicLights-style lighting: dropped/held light-emitting blocks
     * light nearby blocks (range 7.75, throttled section rebuilds).
     */
    public boolean dynamicLights = false;

    /** Tint clouds with an orange->pink->violet sunset gradient at dawn/dusk. */
    public boolean gradientClouds = true;

    /**
     * Cap synchronous (main-thread) section rebuilds to 2 per frame when
     * prioritizeChunkUpdates is NEARBY/PLAYER_AFFECTED; extras retry next
     * frame. Spreads chunk-update cost to avoid hitching.
     */
    public boolean smoothChunkUpdates = true;

    /**
     * Smooth world transitions: enforce a 0.7 s chunk fade-in floor on world
     * entry even when the vanilla fade option is 0, so freshly loaded
     * sections appear gradually instead of popping in.
     */
    public boolean smoothWorldLoad = true;

    /** Light up ore blocks visually (client-side lightmap only). */
    public boolean glowingOres = true;

    /** Title screen without the version/copyright lines, Realms, and with the icon row moved to the bottom. */
    public boolean cleanTitleScreen = true;

    /** World list without the search box and the separator lines. */
    public boolean cleanWorldList = true;

    /** Menu screens (world list, options) without the dark overlay texture. */
    public boolean cleanMenuBackground = true;

    /**
     * Fog end as a fraction of the render distance (1.0 = at the render edge,
     * lower = closer). The vanilla fog end is far beyond the view, which is
     * why no fog was visible. Default 0.9 puts the fog just inside the edge.
     */
    public float fogDistanceScale = 0.9F;

    /**
     * Schema version written to the file. Files without it predate version 2,
     * when fogDistanceScale changed meaning (it used to scale the vanilla
     * 1024-block fog end). Old 0.25 values are migrated to the new default.
     */
    public int configVersion = 2;

    /** Sort the open container / inventory with the R key (client-side clicks). */
    public boolean clientSort = true;

    /** Remove the two separator lines and the list background from every menu screen. */
    public boolean cleanMenuChrome = true;

    /**
     * Server-side: accelerate time while players sleep. Changes authoritative
     * server behaviour, so it is off by default and must be enabled on the
     * server that runs the mod.
     */
    public boolean sleepWarp = false;

    /**
     * Server-side: collapse a tree from the bottom log instead of breaking it
     * one block at a time. Changes authoritative server behaviour, so it is
     * off by default.
     */
    public boolean fallingTrees = false;

    /** Bake a reduced water tint alpha so water renders transparent. */
    public boolean transparentWater = true;

    /** Hide faces shared by two same transparent blocks (connected glass). */
    public boolean connectedGlass = true;

    /**
     * Draw only chunk sections within this many blocks above/below the
     * camera (0 = off). Sections are skipped at draw time only — they stay
     * in the visibility lists, so no post-processing state is mutated.
     */
    public int verticalSectionLimit = 0;

    private static EffectConfig INSTANCE;

    /**
     * Set when config/effect.json exists but cannot be read. In that case the
     * defaults are used for this session and the file is NOT overwritten, so
     * the user's settings are not lost. The unreadable file is copied aside.
     */
    private static boolean loadFailed;

    public static EffectConfig get() {
        if (INSTANCE == null) {
            INSTANCE = load();
        }
        return INSTANCE;
    }

    /** Restore every setting to its default and persist immediately. */
    public static void resetToDefaults() {
        loadFailed = false;
        INSTANCE = new EffectConfig();
        INSTANCE.save();
    }

    private static EffectConfig load() {
        EffectConfig cfg = new EffectConfig();
        try {
            if (Files.exists(PATH)) {
                String text = Files.readString(PATH);
                JsonObject obj = GSON.fromJson(text, JsonObject.class);
                if (obj != null) {
                    if (obj.has("enableEntityRenderCulling")) {
                        cfg.enableEntityRenderCulling = obj.get("enableEntityRenderCulling").getAsBoolean();
                    }
                    if (obj.has("entityRenderCullDistance")) {
                        // Older files stored a double; getAsInt rounds it so no
                        // fractional distance can leak into the settings screen.
                        cfg.entityRenderCullDistance = obj.get("entityRenderCullDistance").getAsInt();
                    }
                    if (obj.has("enableParticleLimit")) {
                        cfg.enableParticleLimit = obj.get("enableParticleLimit").getAsBoolean();
                    }
                    if (obj.has("maxParticles")) {
                        cfg.maxParticles = obj.get("maxParticles").getAsInt();
                    }
                    if (obj.has("onlyC418Music")) {
                        cfg.onlyC418Music = obj.get("onlyC418Music").getAsBoolean();
                    }
                    if (obj.has("flatItemDrops")) {
                        cfg.flatItemDrops = obj.get("flatItemDrops").getAsBoolean();
                    }
                    if (obj.has("blurAllGuis")) {
                        cfg.blurAllGuis = obj.get("blurAllGuis").getAsBoolean();
                    }
                    if (obj.has("smoothBiomeFog")) {
                        cfg.smoothBiomeFog = obj.get("smoothBiomeFog").getAsBoolean();
                    }
                    if (obj.has("cleanF3")) {
                        cfg.cleanF3 = obj.get("cleanF3").getAsBoolean();
                    }
                    if (obj.has("fastLanguageSwitch")) {
                        cfg.fastLanguageSwitch = obj.get("fastLanguageSwitch").getAsBoolean();
                    }
                    if (obj.has("fastWorldJoin")) {
                        cfg.fastWorldJoin = obj.get("fastWorldJoin").getAsBoolean();
                    }
                    if (obj.has("fastQuit")) {
                        cfg.fastQuit = obj.get("fastQuit").getAsBoolean();
                    }
                    if (obj.has("dynamicLights")) {
                        cfg.dynamicLights = obj.get("dynamicLights").getAsBoolean();
                    }
                    if (obj.has("gradientClouds")) {
                        cfg.gradientClouds = obj.get("gradientClouds").getAsBoolean();
                    }
                    if (obj.has("smoothChunkUpdates")) {
                        cfg.smoothChunkUpdates = obj.get("smoothChunkUpdates").getAsBoolean();
                    }
                    if (obj.has("smoothWorldLoad")) {
                        cfg.smoothWorldLoad = obj.get("smoothWorldLoad").getAsBoolean();
                    }
                    if (obj.has("glowingOres")) {
                        cfg.glowingOres = obj.get("glowingOres").getAsBoolean();
                    }
                    if (obj.has("cleanTitleScreen")) {
                        cfg.cleanTitleScreen = obj.get("cleanTitleScreen").getAsBoolean();
                    }
                    if (obj.has("cleanWorldList")) {
                        cfg.cleanWorldList = obj.get("cleanWorldList").getAsBoolean();
                    }
                    if (obj.has("cleanMenuBackground")) {
                        cfg.cleanMenuBackground = obj.get("cleanMenuBackground").getAsBoolean();
                    }
                    if (obj.has("fogDistanceScale")) {
                        float scale = obj.get("fogDistanceScale").getAsFloat();
                        boolean legacy = !obj.has("configVersion");
                        if (legacy && scale == 0.25F) {
                            // Old default meant "1024-block fog end * 0.25"; under the new
                            // meaning it would hide the world. Move it to the new default.
                            scale = new EffectConfig().fogDistanceScale;
                        }
                        // Keep the same floor the settings screen editor clamps
                        // to (0.1); lower values from older files stay valid in
                        // the editor path but are clamped there on save.
                        if (Float.isFinite(scale) && scale >= 0.1F && scale <= 1.0F) {
                            cfg.fogDistanceScale = scale;
                        }
                    }
                    if (obj.has("clientSort")) {
                        cfg.clientSort = obj.get("clientSort").getAsBoolean();
                    }
                    if (obj.has("transparentWater")) {
                        cfg.transparentWater = obj.get("transparentWater").getAsBoolean();
                    }
                    if (obj.has("connectedGlass")) {
                        cfg.connectedGlass = obj.get("connectedGlass").getAsBoolean();
                    }
                    if (obj.has("cleanMenuChrome")) {
                        cfg.cleanMenuChrome = obj.get("cleanMenuChrome").getAsBoolean();
                    }
                    if (obj.has("interfaceFpsLimit")) {
                        int limit = obj.get("interfaceFpsLimit").getAsInt();
                        cfg.interfaceFpsLimit = Math.max(INTERFACE_FPS_LIMIT, Math.min(240, limit));
                    }
                    if (obj.has("verticalSectionLimit")) {
                        cfg.verticalSectionLimit = obj.get("verticalSectionLimit").getAsInt();
                    }
                    if (obj.has("sleepWarp")) {
                        cfg.sleepWarp = obj.get("sleepWarp").getAsBoolean();
                    }
                    if (obj.has("fallingTrees")) {
                        cfg.fallingTrees = obj.get("fallingTrees").getAsBoolean();
                    }
                    // Unknown keys from older Effect versions are intentionally
                    // ignored. This makes removing unsafe legacy hooks safe for
                    // existing config files.
                }
            } else {
                if (PATH.getParent() != null) {
                    Files.createDirectories(PATH.getParent());
                }
                Files.writeString(PATH, GSON.toJson(cfg));
            }
        } catch (IOException | RuntimeException e) {
            loadFailed = true;
            EffectMod.LOGGER.warn("[Effect] failed to load config, using defaults for this session: {}", e.getMessage());
            backupUnreadableFile();
        }
        return cfg;
    }

    /**
     * Return a squared distance without allowing NaN or infinity to disable
     * all safety checks. Invalid/negative input disables optional culling.
     */
    public double entityRenderCullDistanceSq() {
        double distance = entityRenderCullDistance;
        if (!Double.isFinite(distance) || distance < 0.0 || distance > 1.0e150) {
            return Double.MAX_VALUE;
        }
        return distance * distance;
    }

    /** A long limit avoids overflow when the active and queued counts are added. */
    public long effectiveMaxParticles() {
        return maxParticles < 0 ? Long.MAX_VALUE : maxParticles;
    }

    /** Copy an unreadable config aside so the user can recover it by hand. */
    private static void backupUnreadableFile() {
        try {
            Files.copy(PATH, PATH.resolveSibling("effect.json.broken"),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            EffectMod.LOGGER.warn("[Effect] could not back up unreadable config: {}", e.getMessage());
        }
    }

    /** Write the current values back to config/effect.json. */
    public void save() {
        if (loadFailed) {
            EffectMod.LOGGER.warn("[Effect] config was unreadable at startup; not overwriting {}", PATH);
            return;
        }
        try {
            if (PATH.getParent() != null) {
                Files.createDirectories(PATH.getParent());
            }
            Files.writeString(PATH, GSON.toJson(this));
        } catch (IOException | RuntimeException e) {
            EffectMod.LOGGER.warn("[Effect] failed to save config: {}", e.getMessage());
        }
    }
}
