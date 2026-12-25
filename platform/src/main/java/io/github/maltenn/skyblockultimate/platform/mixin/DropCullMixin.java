package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.maltenn.skyblockultimate.platform.render.DropSizeHook;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
abstract class DropCullMixin {
    @ModifyReturnValue(method = "getBoundingBoxForCulling", at = @At("RETURN"), require = 0)
    private AABB sbu$seen(AABB box, Entity entity) {
        return entity instanceof ItemEntity item ? DropSizeHook.seen(item, box) : box;
    }
}
