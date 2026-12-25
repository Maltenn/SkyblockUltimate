package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.BodyFadeHook;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every part of a faded body passes here, whichever layer or mod draws it. */
@Mixin(SubmitNodeCollection.class)
abstract class BodyFadeCollectMixin implements BodyFadeHook.Collected {
    @Inject(method = "submitModel", at = @At("HEAD"), cancellable = true, require = 0)
    private <S> void sbu$shine(Model<? super S> model, S state, PoseStack poses, RenderType type, int light,
                               int overlay, int tint, UvMapping mapping, int outline, CallbackInfo info) {
        if (BodyFadeHook.shineOnly(type)) info.cancel();
    }

    @ModifyVariable(method = {"submitModel", "submitBlockModel"}, at = @At("HEAD"), argsOnly = true, require = 0)
    private RenderType sbu$material(RenderType type) {
        return BodyFadeHook.material(type);
    }

    // Light, overlay, tint, outline.
    @ModifyVariable(method = "submitModel", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
    private int sbu$tint(int tint) {
        return BodyFadeHook.color(tint);
    }

    @ModifyExpressionValue(method = "submitBlockModel", at = @At(value = "CONSTANT", args = "intValue=-1"), require = 0)
    private int sbu$blockTint(int tint) {
        return BodyFadeHook.color(tint);
    }

    @ModifyVariable(method = "submitItem", at = @At("HEAD"), argsOnly = true, require = 0)
    private ItemQuads sbu$faces(ItemQuads quads) {
        return BodyFadeHook.faces(quads);
    }

    @ModifyVariable(method = "submitItem", at = @At("HEAD"), argsOnly = true, require = 0)
    private int[] sbu$tints(int[] layers) {
        return BodyFadeHook.tints(layers);
    }

    @ModifyVariable(method = "submitItem", at = @At("HEAD"), argsOnly = true, require = 0)
    private ItemStackRenderState.FoilType sbu$foil(ItemStackRenderState.FoilType foil) {
        return BodyFadeHook.fading() ? ItemStackRenderState.FoilType.NONE : foil;
    }
}
