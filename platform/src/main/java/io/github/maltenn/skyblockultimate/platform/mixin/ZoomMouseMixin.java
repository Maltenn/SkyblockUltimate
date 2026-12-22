package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.chat.ChatPeekHook;
import io.github.maltenn.skyblockultimate.platform.render.ZoomHook;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class ZoomMouseMixin implements ZoomHook.MouseApplied, ChatPeekHook.WheelApplied {
    @Inject(method = "onScroll", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/ScrollWheelHandler;onMouseScroll(DD)Lorg/joml/Vector2i;"),
            cancellable = true, require = 0)
    private void sbu$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (ZoomHook.scroll(vertical) || ChatPeekHook.scroll(vertical)) ci.cancel();
    }

    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), require = 0)
    private void sbu$zoomTurn(LocalPlayer player, double yaw, double pitch, Operation<Void> original) {
        original.call(player, ZoomHook.turn(yaw), ZoomHook.turn(pitch));
    }

    @ModifyExpressionValue(method = "turnPlayer", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Options;smoothCamera:Z", opcode = Opcodes.GETFIELD), require = 0)
    private boolean sbu$zoomCinematic(boolean original) {
        return ZoomHook.cinematic(original);
    }
}
