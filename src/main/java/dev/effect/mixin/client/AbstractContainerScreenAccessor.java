package dev.effect.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the inherited {@code menu} field of container screens: the field is
 * declared on AbstractContainerScreen, so a @Shadow in a subclass mixin
 * cannot reach it. Used by CreativeModeInventoryScreenMixin for the smooth
 * creative-inventory scroll.
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor<T extends AbstractContainerMenu> {

    @Accessor("menu")
    T effect$getMenu();
}
