package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.ScreenshotHook;
import java.util.function.Consumer;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Screenshot.class)
abstract class ScreenshotMixin {
    @ModifyArg(method = "grab(Lnet/minecraft/client/Minecraft;Z)V", index = 2, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Screenshot;grab(Ljava/io/File;"
                    + "Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V"))
    private static Consumer<Component> sbu$copySavedPicture(Consumer<Component> vanilla) {
        return ScreenshotHook.wrap(vanilla);
    }
}
