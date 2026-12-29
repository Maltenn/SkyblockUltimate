package io.github.maltenn.skyblockultimate.platform.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.textures.GpuSampler;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import io.github.maltenn.skyblockultimate.platform.ui.ItemColors;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.TextureResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Notes where a skin or entity texture is see-through while its picture is still at hand. */
@Mixin(TextureResources.class)
abstract class TextureAlphaMixin implements UnseenWork.AlphaApplied {
    @Inject(method = "from2dImage(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/platform/NativeImage;"
            + "Lcom/mojang/renderpearl/api/textures/GpuSampler;)"
            + "Lnet/minecraft/client/renderer/texture/TextureResources;", at = @At("RETURN"))
    private static void sbu$loaded(Supplier<String> label, NativeImage image, GpuSampler sampler,
                                   CallbackInfoReturnable<TextureResources> cir) {
        ItemColors.loaded(label, image);
        UnseenWork.textureLoaded(label, image, sampler, cir.getReturnValue());
    }
}
