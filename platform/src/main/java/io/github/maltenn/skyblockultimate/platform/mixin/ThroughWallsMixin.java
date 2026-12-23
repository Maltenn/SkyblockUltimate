package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.world.ThroughWalls;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Gives marks that show through walls a depth of their own while a shader pack needs the world's. */
@Mixin(LevelRenderer.class)
abstract class ThroughWallsMixin implements ThroughWalls.Applied {
    // The second flag: the world's depth must survive the frame. The game reads it only where such marks are drawn.
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean sbu$ownDepth(boolean consistentDepthRequired) {
        return ThroughWalls.ownDepth(consistentDepthRequired);
    }
}
