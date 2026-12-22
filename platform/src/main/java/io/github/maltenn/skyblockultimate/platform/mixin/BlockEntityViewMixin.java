package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Leaves out heads, signs, banners and chests outside the camera's view. */
@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityViewMixin implements UnseenWork.BlocksApplied {
    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity, S extends BlockEntityRenderState> void sbu$outOfView(
            E block, float partialTick, ModelFeatureRenderer.CrumblingOverlay breaking, boolean global,
            CallbackInfoReturnable<S> cir) {
        if (!global && UnseenWork.outOfView(block)) cir.setReturnValue(null);
    }
}
