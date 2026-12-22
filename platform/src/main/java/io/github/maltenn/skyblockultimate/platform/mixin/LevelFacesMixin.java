package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Marks the world's own items, the only ones seen from the camera's place. */
@Mixin(LevelRenderer.class)
abstract class LevelFacesMixin implements UnseenWork.LevelFacesApplied {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;prepareFrame"
                    + "(Lnet/minecraft/client/renderer/SubmitNodeStorage;)"
                    + "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;"))
    private FeatureRenderDispatcher.PreparedFrame sbu$level(FeatureRenderDispatcher dispatcher,
                                                            SubmitNodeStorage storage,
                                                            Operation<FeatureRenderDispatcher.PreparedFrame> build) {
        return UnseenWork.inLevel(() -> build.call(dispatcher, storage));
    }
}
