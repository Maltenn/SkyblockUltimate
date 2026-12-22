package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How something is drawn, read only, to know whether its back is ever seen, and with which textures. */
@Mixin(RenderType.class)
public interface RenderTypeAccessor {
    @Accessor("nonOitPipeline")
    RenderPipeline sbu$pipeline();

    @Accessor("state")
    RenderSetup sbu$state();
}
