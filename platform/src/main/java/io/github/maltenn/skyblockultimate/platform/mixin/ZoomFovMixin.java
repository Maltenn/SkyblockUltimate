package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.ZoomHook;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class ZoomFovMixin implements ZoomHook.FovApplied {
    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"), require = 0)
    private float sbu$zoom(float original) {
        return ZoomHook.fov(original);
    }
}
