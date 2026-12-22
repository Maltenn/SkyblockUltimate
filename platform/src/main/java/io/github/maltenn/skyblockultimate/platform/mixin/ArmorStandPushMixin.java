package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** On the client only: no search for minecarts to push while the world has none. */
@Mixin(ArmorStand.class)
abstract class ArmorStandPushMixin implements UnseenWork.PushApplied {
    @Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
    private void sbu$push(CallbackInfo ci) {
        if (UnseenWork.nothingToPush((ArmorStand) (Object) this)) ci.cancel();
    }
}
