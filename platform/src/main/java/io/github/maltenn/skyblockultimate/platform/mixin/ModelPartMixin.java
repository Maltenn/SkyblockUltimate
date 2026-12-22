package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves out the boxes of a model that its texture makes fully see-through. */
@Mixin(ModelPart.class)
abstract class ModelPartMixin implements UnseenWork.PartsApplied {
    @WrapWithCondition(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/geom/ModelPart$Cube;compile"
                    + "(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private boolean sbu$seen(ModelPart.Cube cube, PoseStack.Pose pose, VertexConsumer builder, int light, int overlay,
                             int color) {
        return !UnseenWork.clear(cube);
    }
}
