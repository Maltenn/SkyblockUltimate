package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.maltenn.skyblockultimate.platform.chat.ChatMotionHook;
import net.minecraft.client.gui.ActiveTextCollector.Parameters;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$ClickableTextOnlyGraphicsAccess")
abstract class ChatHitMotionMixin {
    @ModifyExpressionValue(method = "updatePose", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ActiveTextCollector$Parameters;withPose(Lorg/joml/Matrix3x2fc;)Lnet/minecraft/client/gui/ActiveTextCollector$Parameters;"), require = 0)
    private Parameters sbu$shiftHit(Parameters text) {
        return ChatMotionHook.hit(text);
    }
}
