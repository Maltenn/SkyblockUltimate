package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import java.util.List;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A floating name is a whole armor stand to the game: do not pose it for armor it does not wear. */
@Mixin(LivingEntityRenderer.class)
abstract class StandLayersMixin implements UnseenWork.LayersApplied {
    @Shadow @Final protected List<? extends RenderLayer<?, ?>> layers;

    @ModifyReturnValue(method = "shouldRenderLayers", at = @At("RETURN"))
    private boolean sbu$bare(boolean render, LivingEntityRenderState state) {
        return render && !UnseenWork.bareLayers(state, layers);
    }
}
