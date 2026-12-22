package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.item.MenuScaleHook;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
abstract class MenuScaleScreenMixin implements MenuScaleHook.Scaled {
    @Unique private float sbu$scale = 1;
    @Unique private long sbu$version;

    public float sbu$scale() { return sbu$scale; }
    public long sbu$version() { return sbu$version; }
    public void sbu$layout(float factor, long version) {
        sbu$scale = factor;
        sbu$version = version;
    }

    @Accessor("imageWidth") public abstract int sbu$imageWidth();
    @Accessor("imageHeight") public abstract int sbu$imageHeight();
}
