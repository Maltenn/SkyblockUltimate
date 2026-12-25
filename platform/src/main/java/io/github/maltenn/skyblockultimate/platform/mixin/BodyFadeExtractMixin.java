package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.BodyFadeHook;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only bodies in the world: the ones in menus are made elsewhere and stay solid. */
@Mixin(LevelExtractor.class)
abstract class BodyFadeExtractMixin implements BodyFadeHook.Extracted {
    @ModifyReturnValue(method = "extractEntity", at = @At("RETURN"), require = 0)
    private EntityRenderState sbu$fade(EntityRenderState state, Entity entity, float partial) {
        BodyFadeHook.extract(entity, state);
        return state;
    }
}
