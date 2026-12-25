package dev.effect.mixin.client;

import dev.effect.client.VerticalSections;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.extract.LevelExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Draw-preparation vertical section limit, block-entity half.
 *
 * <p>Final 26.2 extracts visible block entities in
 * {@code LevelExtractor#extractVisibleBlockEntities}, which iterates
 * {@code LevelRenderer#visibleSections()} — that iterator call is redirected
 * here (the same redirect used to live in LevelRendererMixin when the method
 * was still on LevelRenderer). Filtering returns a copy, so vanilla's
 * section lists are never mutated.
 */
@Mixin(LevelExtractor.class)
public class LevelExtractorMixin {

    @Redirect(
            method = "extractVisibleBlockEntities",
            at = @At(
                    value = "INVOKE",
                    target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;iterator()Lit/unimi/dsi/fastutil/objects/ObjectListIterator;"
            )
    )
    private ObjectListIterator<SectionRenderDispatcher.RenderSection> effect$verticalSectionLimitOnBlockEntities(
            ObjectArrayList<SectionRenderDispatcher.RenderSection> sections) {
        ObjectArrayList<SectionRenderDispatcher.RenderSection> filtered = VerticalSections.filter(sections);
        return (filtered != null ? filtered : sections).iterator();
    }
}
