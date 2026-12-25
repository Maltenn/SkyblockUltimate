package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.maltenn.skyblockultimate.platform.render.ArmorFade;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Armor of other players in crowds, see-through instead of gone. Nothing changes outside {@link ArmorFade}. */
@Mixin(EquipmentLayerRenderer.class)
abstract class ArmorFadeMixin {
    private static final String LAYERS = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;"
            + "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
            + "Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)I";
    private static final String TYPES = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;";
    private static final String TYPE = "Lnet/minecraft/client/renderer/rendertype/RenderType;";

    @WrapOperation(method = LAYERS, require = 0, at = {
            @At(value = "INVOKE", target = TYPES + "armorCutoutNoCull(Lnet/minecraft/resources/Identifier;)" + TYPE),
            @At(value = "INVOKE", target = TYPES + "armorCutoutNoCullGlint(Lnet/minecraft/resources/Identifier;)" + TYPE)})
    private RenderType sbu$fade(Identifier texture, Operation<RenderType> original) {
        return ArmorFade.type(texture, original.call(texture));
    }

    @WrapOperation(method = LAYERS, require = 0,
            at = @At(value = "INVOKE", target = TYPES + "armorTrim(Lnet/minecraft/resources/Identifier;Z)" + TYPE))
    private RenderType sbu$fadeTrim(Identifier texture, boolean decal, Operation<RenderType> original) {
        return ArmorFade.type(texture, original.call(texture, decal));
    }

    @WrapOperation(method = LAYERS, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel("
                    + "Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/rendertype/RenderType;III"
                    + "Lnet/minecraft/client/renderer/texture/UvMapping;I)V"))
    private <S> void sbu$fadeModel(OrderedSubmitNodeCollector nodes, Model<? super S> model, S state, PoseStack pose,
            RenderType type, int light, int overlay, int color, UvMapping uv, int outline, Operation<Void> original) {
        // The glint over trims is drawn whole whatever its colour, so it goes.
        if (ArmorFade.active() && type == RenderTypes.trimmedArmorGlint()) return;
        original.call(nodes, model, state, pose, type, light, overlay, ArmorFade.color(color), uv, outline);
    }
}
