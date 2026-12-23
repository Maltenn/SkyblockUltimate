package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.platform.render.SocialPlayersHook;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.gui.screens.social.PlayerEntry;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SocialInteractionsPlayerList.class)
abstract class SocialPlayersMixin implements SocialPlayersHook.Applied {
    @Shadow @Final private List<PlayerEntry> players;

    @ModifyArg(method = "updatePlayerList", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/social/SocialInteractionsPlayerList;updateFiltersAndScroll(Ljava/util/Collection;)V"),
            index = 0, require = 0)
    private Collection<PlayerEntry> sbu$rows(Collection<PlayerEntry> rows) {
        return SocialPlayersHook.rows(rows);
    }

    @Inject(method = "addPlayer", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$join(PlayerInfo info, SocialInteractionsScreen.Page page, CallbackInfo callback) {
        if (page == SocialInteractionsScreen.Page.ALL && SocialPlayersHook.join(info, players)) callback.cancel();
    }

    @WrapOperation(method = "countAllPlayersExceptMe", at = @At(value = "INVOKE",
            target = "Ljava/util/Set;size()I"), require = 0)
    private int sbu$count(Set<UUID> ids, Operation<Integer> original) {
        return original.call(ids) - SocialPlayersHook.hiddenCount(ids);
    }
}
