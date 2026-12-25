package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.maltenn.skyblockultimate.platform.render.EntityLookHook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla leaves out the name of whoever the camera follows. Only that one reason is lifted. */
@Mixin(LivingEntityRenderer.class)
abstract class OwnNameMixin implements EntityLookHook.NameApplied {
    @WrapOperation(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity sbu$ownName(Minecraft client, Operation<Entity> camera, @Local(argsOnly = true) LivingEntity entity) {
        return EntityLookHook.showsOwnName(entity) ? null : camera.call(client);
    }
}
