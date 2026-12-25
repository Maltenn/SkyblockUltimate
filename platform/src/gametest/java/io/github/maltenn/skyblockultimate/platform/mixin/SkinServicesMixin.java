package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.authlib.exceptions.MinecraftClientException;
import com.mojang.authlib.services.MinecraftServicesDiscoveryService;
import java.net.URI;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Game test only: when the services that list the allowed skin hosts cannot be reached, the usual host stays allowed, so
 * the game goes on to load the skin and {@link SkinHostMixin} can stand in for it.
 */
@Mixin(value = MinecraftServicesDiscoveryService.class, remap = false)
abstract class SkinServicesMixin {
    @WrapMethod(method = "isAllowedTextureDomain")
    private boolean sbu$usualHost(String url, Operation<Boolean> allowed) {
        try {
            return allowed.call(url);
        } catch (MinecraftClientException e) {
            return "textures.minecraft.net".equals(URI.create(url).getHost());
        }
    }
}
