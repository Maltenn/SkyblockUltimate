package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
abstract class EntityRendererNameMixin implements NameTagTextHook.Applied {
    @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true, require = 0)
    private void sbu$rewrite(Entity entity, CallbackInfoReturnable<Component> result) {
        try {
            Component original = result.getReturnValue();
            Component replacement = NameTagTextHook.replace(entity, original);
            if (replacement != original) {
                result.setReturnValue(replacement);
            }
        } catch (RuntimeException | LinkageError e) {
            NameTagTextHook.fail(e);
        }
    }
}
