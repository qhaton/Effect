package dev.effect.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the container layout fields of {@link AbstractContainerScreen}: the
 * fields live on the class itself, so a @Shadow in a subclass mixin cannot
 * reach them. Looked at directly by {@link dev.effect.client.SortButton}.
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor<T extends AbstractContainerMenu> {

    @Accessor("menu")
    T effect$getMenu();

    @Accessor("leftPos")
    int effect$getLeftPos();

    @Accessor("topPos")
    int effect$getTopPos();

    @Accessor("imageWidth")
    int effect$getImageWidth();
}
