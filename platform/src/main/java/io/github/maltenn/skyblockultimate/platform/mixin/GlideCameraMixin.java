package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.TeleportHook;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Camera.class)
abstract class GlideCameraMixin implements TeleportHook.Movable {
    @Shadow protected abstract void setPosition(Vec3 position);

    @Override
    public void sbu$place(Vec3 position) {
        setPosition(position);
    }
}
