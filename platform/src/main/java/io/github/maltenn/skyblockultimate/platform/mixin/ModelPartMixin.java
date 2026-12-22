package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Builds only the sides of a model's boxes that can be seen: none where its texture is see-through. */
@Mixin(ModelPart.class)
abstract class ModelPartMixin implements UnseenWork.PartsApplied {
    // Hands on a box with fewer sides instead of changing how one is built, which Sodium does in its own way.
    @WrapOperation(method = "compile", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/model/geom/ModelPart$Cube;compile"
                    + "(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void sbu$seen(ModelPart.Cube cube, PoseStack.Pose pose, VertexConsumer builder, int light, int overlay,
                          int color, Operation<Void> compile) {
        ModelPart.Cube seen = UnseenWork.seen(cube, pose);
        if (seen != null) compile.call(seen, pose, builder, light, overlay, color);
    }
}
