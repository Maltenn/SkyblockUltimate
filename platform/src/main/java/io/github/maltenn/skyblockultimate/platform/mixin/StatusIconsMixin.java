package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Hud.class)
abstract class StatusIconsMixin implements RenderLimitHook.IconsApplied {
    @WrapOperation(method = "extractEffects", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/effect/MobEffectInstance;showIcon()Z"), require = 0)
    private boolean sbu$showIcon(MobEffectInstance instance, Operation<Boolean> original) {
        return original.call(instance) && RenderLimitHook.showsIcon(instance);
    }
}
