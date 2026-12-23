package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Entity Culling draws only the name of a mob behind a wall, and takes that name from the mob itself instead of
 * its renderer. Such a name still has to become the one we would draw.
 */
@Mixin(LevelExtractor.class)
abstract class CulledNameMixin {
    @WrapOperation(method = "extractVisibleEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity"
                    + "(Lnet/minecraft/world/entity/Entity;F)"
                    + "Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"))
    private EntityRenderState sbu$name(LevelExtractor extractor, Entity entity, float partialTick,
                                       Operation<EntityRenderState> extract) {
        NameTagTextHook.extracting();
        EntityRenderState state = extract.call(extractor, entity, partialTick);
        NameTagTextHook.culled(entity, state);
        return state;
    }
}
