package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;

/** Says which texture the model being built is drawn with. */
@Mixin(ModelFeatureRenderer.class)
abstract class ModelTextureMixin implements UnseenWork.ModelApplied {
    @WrapMethod(method = "prepareModel")
    private <S> void sbu$texture(ModelFeatureRenderer.Submit<S> submit, Operation<Void> build) {
        UnseenWork.beforeModel(submit);
        try {
            build.call(submit);
        } finally {
            UnseenWork.afterModel();
        }
    }
}
