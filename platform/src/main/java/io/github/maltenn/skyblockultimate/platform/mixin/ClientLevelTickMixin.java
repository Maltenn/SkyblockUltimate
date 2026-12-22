package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** One look for minecarts per tick instead of one per armor stand. */
@Mixin(ClientLevel.class)
abstract class ClientLevelTickMixin implements UnseenWork.TickApplied {
    @Inject(method = "tickEntities", at = @At("HEAD"))
    private void sbu$beforeEntities(CallbackInfo ci) {
        UnseenWork.beforeEntities((ClientLevel) (Object) this);
    }
}
