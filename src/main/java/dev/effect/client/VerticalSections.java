package dev.effect.client;

import dev.effect.EffectConfig;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;

/**
 * Draw-time vertical section band shared by LevelRendererMixin
 * ({@code extractSectionDrawGroups}) and LevelExtractorMixin
 * ({@code extractVisibleBlockEntities}).
 *
 * <p>Returns a filtered COPY of the section list; sections are never
 * removed from vanilla's {@code visibleSections}, so occlusion-graph
 * traversal, translucency resorting, mesh rebuilding, F3 statistics and
 * debug renderers keep a consistent view of the world. {@code null} means
 * "limit off or nothing would be skipped" and the caller iterates the
 * original list unchanged.
 */
public final class VerticalSections {

    private VerticalSections() {
    }

    /** A section spans [originY, originY + 16); it is drawn if it touches the band. */
    public static ObjectArrayList<RenderSection> filter(ObjectArrayList<RenderSection> sections) {
        int limit = EffectConfig.get().verticalSectionLimit;
        if (limit <= 0 || sections.isEmpty()) {
            return null;
        }
        // 26.2: the camera accessor is GameRenderer#mainCamera().
        double camY = Minecraft.getInstance().gameRenderer.mainCamera().position().y();
        double bandTop = camY + limit;
        double bandBottom = camY - limit;

        boolean anySkipped = false;
        for (RenderSection section : sections) {
            if (isOutsideBand(section, bandTop, bandBottom)) {
                anySkipped = true;
                break;
            }
        }
        if (!anySkipped) {
            return null;
        }

        ObjectArrayList<RenderSection> filtered = new ObjectArrayList<>(sections.size());
        for (RenderSection section : sections) {
            if (!isOutsideBand(section, bandTop, bandBottom)) {
                filtered.add(section);
            }
        }
        return filtered;
    }

    private static boolean isOutsideBand(RenderSection section, double bandTop, double bandBottom) {
        // The fork stores the origin as longs (section << 4 overflows int), so
        // the exact Y comes from renderOriginYLong(), not from getRenderOrigin().
        int originY = (int) section.renderOriginYLong();
        return originY >= bandTop || originY + 16 <= bandBottom;
    }
}
