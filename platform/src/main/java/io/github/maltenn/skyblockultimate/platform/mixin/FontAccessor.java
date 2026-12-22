package io.github.maltenn.skyblockultimate.platform.mixin;

import net.minecraft.client.gui.Font;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a font gets its glyphs, read only, so our menu font can answer from the same place. */
@Mixin(Font.class)
public interface FontAccessor {
    @Accessor("provider")
    Font.Provider sbu$provider();
}
