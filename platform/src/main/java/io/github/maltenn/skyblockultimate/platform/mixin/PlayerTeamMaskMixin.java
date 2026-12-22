package io.github.maltenn.skyblockultimate.platform.mixin;

import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Surface;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.PlayerTeam;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerTeam.class)
abstract class PlayerTeamMaskMixin implements DisplayMaskHook.Team {
    @Inject(method = "formatNameForTeam", at = @At("RETURN"), cancellable = true, require = 0)
    private static void sbu$team(CallbackInfoReturnable<MutableComponent> cir) {
        if (!DisplayMaskHook.sidebar()) return;
        var original = cir.getReturnValue();
        var masked = DisplayMaskHook.apply(Surface.SIDEBAR, original);
        if (masked != original) cir.setReturnValue((MutableComponent) masked);
    }
}
