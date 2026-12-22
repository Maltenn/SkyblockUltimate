package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Measures an unchanged name tag once instead of every frame. */
@Mixin(SubmitNodeCollection.class)
abstract class NameTagWidthMixin implements UnseenWork.WidthApplied {
    @WrapOperation(method = "submitNameTag", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;width(Lnet/minecraft/network/chat/FormattedText;)I"))
    private int sbu$width(Font font, FormattedText text, Operation<Integer> measure) {
        int known = UnseenWork.width(text);
        if (known >= 0) return known;
        int width = measure.call(font, text);
        UnseenWork.measured(text, width);
        return width;
    }
}
