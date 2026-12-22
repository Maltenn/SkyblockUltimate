package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import java.util.List;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Builds only the faces of an item that can be seen. */
@Mixin(ItemFeatureRenderer.class)
abstract class ItemFacesMixin implements UnseenWork.FacesApplied {
    @WrapOperation(method = "prepareMainSubmit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/ItemFeatureRenderer$Submit;quads()Ljava/util/List;"))
    private List<BakedQuad> sbu$facing(ItemFeatureRenderer.Submit submit, Operation<List<BakedQuad>> quads) {
        return UnseenWork.facing(submit.pose(), quads.call(submit));
    }
}
