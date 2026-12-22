package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.DropSizeHook;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
abstract class DropSizeStateMixin implements DropSizeHook.State {
    @Unique private float sbu$dropSize = 1f;

    @Override public float sbu$dropSize() { return sbu$dropSize; }
    @Override public void sbu$dropSize(float scale) { sbu$dropSize = scale; }
}
