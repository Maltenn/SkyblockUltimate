package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.SolidBox;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remembers how a model's box was made, to make the same one with fewer sides. */
@Mixin(ModelPart.Cube.class)
abstract class CubeMakerMixin implements SolidBox.Made {
    @Unique
    private SolidBox.Maker sbu$maker;

    // At the start: the game changes some of these values while it makes the box.
    @Inject(method = "<init>", at = @At("CTOR_HEAD"))
    private void sbu$made(int u, int v, float x, float y, float z, float width, float height, float depth,
                          float growX, float growY, float growZ, boolean mirror, float textureWidth,
                          float textureHeight, Set<Direction> sides, CallbackInfo ci) {
        sbu$maker = fewer -> new ModelPart.Cube(u, v, x, y, z, width, height, depth, growX, growY, growZ, mirror,
                textureWidth, textureHeight, fewer);
    }

    @Override
    public SolidBox.Maker sbu$maker() {
        return sbu$maker;
    }
}
