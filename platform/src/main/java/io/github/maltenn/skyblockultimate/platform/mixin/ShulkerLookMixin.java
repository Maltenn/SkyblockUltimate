package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.ShulkerLookHook;
import net.minecraft.client.renderer.entity.ShulkerRenderer;
import net.minecraft.client.renderer.entity.state.ShulkerRenderState;
import net.minecraft.world.entity.monster.Shulker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShulkerRenderer.class)
abstract class ShulkerLookMixin implements ShulkerLookHook.Applied {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/monster/Shulker;"
            + "Lnet/minecraft/client/renderer/entity/state/ShulkerRenderState;F)V", at = @At("TAIL"), require = 0)
    private void sbu$shulkerColor(Shulker entity, ShulkerRenderState state, float partialTick, CallbackInfo ci) {
        ShulkerLookHook.apply(state);
    }
}
