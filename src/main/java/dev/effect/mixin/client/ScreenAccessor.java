package dev.effect.mixin.client;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes the widget add/remove helpers declared on {@link Screen} itself.
 * Mixin resolves {@code @Shadow} members against the target class only, so a
 * subclass mixin (e.g. InventorySortButtonMixin) cannot shadow them — the
 * apply fails with "was not located in the target class". Accessors target
 * the declaring class, which is the supported pattern (same as
 * {@link AbstractContainerScreenAccessor}).
 */
@Mixin(Screen.class)
public interface ScreenAccessor {

    @Invoker("addRenderableWidget")
    <T extends GuiEventListener & Renderable & NarratableEntry> T effect$addRenderableWidget(T widget);

    @Invoker("removeWidget")
    void effect$removeWidget(GuiEventListener widget);

    @Accessor("width")
    int effect$getWidth();

    @Accessor("height")
    int effect$getHeight();
}
