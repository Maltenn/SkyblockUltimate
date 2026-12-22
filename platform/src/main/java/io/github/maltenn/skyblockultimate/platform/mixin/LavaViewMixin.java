package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.RenderLimitHook;
import java.util.Map;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FluidStateModelSet.class)
abstract class LavaViewMixin implements RenderLimitHook.LavaApplied {
    @Inject(method = "bake", at = @At("RETURN"), require = 0)
    private static void sbu$bake(MaterialBaker baker, CallbackInfoReturnable<Map<Fluid, FluidModel>> result) {
        try {
            FluidModel water = result.getReturnValue().get(Fluids.WATER);
            RenderLimitHook.installLava(new FluidModel(ChunkSectionLayer.TRANSLUCENT, water.stillMaterial(),
                    water.flowingMaterial(), water.overlayMaterial(), new RenderLimitHook.LavaTint(water.tintSource())));
        } catch (RuntimeException | LinkageError e) {
            RenderLimitHook.fail(e);
        }
    }

    @Inject(method = "get", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$model(FluidState state, CallbackInfoReturnable<FluidModel> result) {
        FluidModel model = RenderLimitHook.lavaModel();
        // Both source and flowing states share one FlowingFluid in 26.4.
        if (model != null && state.getType() == Fluids.LAVA) {
            result.setReturnValue(model);
        }
    }
}
