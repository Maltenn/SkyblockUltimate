package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Says from where the world's heads, signs, banners and chests are being chosen. */
@Mixin(LevelExtractor.class)
abstract class BlockViewMixin implements UnseenWork.BlockViewApplied {
    @WrapOperation(method = "extract", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractVisibleBlockEntities"
                    + "(Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/state/level/LevelRenderState;)V"))
    private void sbu$view(LevelExtractor extractor, Camera camera, float partialTick, LevelRenderState state,
                          Operation<Void> extract) {
        UnseenWork.withView(camera.getCullFrustum(), () -> extract.call(extractor, camera, partialTick, state));
    }
}
