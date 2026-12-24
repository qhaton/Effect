package dev.effect.mixin.client;

import dev.effect.EffectConfig;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Draw-time vertical section limit: sections whose Y range lies entirely
 * outside the camera's vertical band are left out of draw preparation and
 * block-entity extraction for the current frame.
 *
 * <p>This is deliberately NOT the old visibility-list mutation. Sections are
 * never removed from {@code visibleSections}, so occlusion-graph traversal,
 * translucency resorting, mesh rebuilding, F3 statistics and debug renderers
 * keep a consistent view of the world; only the commands that would put
 * pixels on screen are skipped. With the setting at 0 (default) both
 * redirects return the original iterators and behavior is exactly vanilla.
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    @Redirect(
            method = "prepareChunkRenders",
            at = @At(
                    value = "INVOKE",
                    target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;listIterator(I)Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"
            )
    )
    private ObjectListIterator<SectionRenderDispatcher.RenderSection> effect$verticalSectionLimitOnDraw(
            ObjectArrayList<SectionRenderDispatcher.RenderSection> sections, int index) {
        ObjectArrayList<SectionRenderDispatcher.RenderSection> filtered = effect$filterVerticalBand(sections);
        return (filtered != null ? filtered : sections).listIterator(index);
    }

    @Redirect(
            method = "extractVisibleBlockEntities",
            at = @At(
                    value = "INVOKE",
                    target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"
            )
    )
    private ObjectListIterator<SectionRenderDispatcher.RenderSection> effect$verticalSectionLimitOnBlockEntities(
            ObjectArrayList<SectionRenderDispatcher.RenderSection> sections) {
        ObjectArrayList<SectionRenderDispatcher.RenderSection> filtered = effect$filterVerticalBand(sections);
        return (filtered != null ? filtered : sections).iterator();
    }

    /**
     * Returns a copy of {@code sections} without out-of-band entries, or
     * null when the limit is off or nothing would be skipped — callers then
     * iterate the original list unchanged.
     */
    private static ObjectArrayList<SectionRenderDispatcher.RenderSection> effect$filterVerticalBand(
            ObjectArrayList<SectionRenderDispatcher.RenderSection> sections) {
        int limit = EffectConfig.get().verticalSectionLimit;
        if (limit <= 0 || sections.isEmpty()) {
            return null;
        }
        double camY = Minecraft.getInstance().gameRenderer.getMainCamera().position().y();
        double bandTop = camY + limit;
        double bandBottom = camY - limit;

        boolean anySkipped = false;
        for (SectionRenderDispatcher.RenderSection section : sections) {
            if (effect$isOutsideBand(section, bandTop, bandBottom)) {
                anySkipped = true;
                break;
            }
        }
        if (!anySkipped) {
            return null;
        }

        ObjectArrayList<SectionRenderDispatcher.RenderSection> filtered = new ObjectArrayList<>(sections.size());
        for (SectionRenderDispatcher.RenderSection section : sections) {
            if (!effect$isOutsideBand(section, bandTop, bandBottom)) {
                filtered.add(section);
            }
        }
        return filtered;
    }

    /** A section spans [originY, originY + 16); it is drawn if it touches the band. */
    private static boolean effect$isOutsideBand(SectionRenderDispatcher.RenderSection section, double bandTop, double bandBottom) {
        BlockPos origin = section.getRenderOrigin();
        int originY = origin.getY();
        return originY >= bandTop || originY + 16 <= bandBottom;
    }
}
