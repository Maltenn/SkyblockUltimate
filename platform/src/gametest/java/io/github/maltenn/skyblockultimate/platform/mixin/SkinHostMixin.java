package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.maltenn.skyblockultimate.platform.StandInSkins;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import org.spongepowered.asm.mixin.Mixin;

/** Game test only: a skin comes from {@link StandInSkins} when Minecraft's skin host cannot be reached. */
@Mixin(SkinTextureDownloader.class)
abstract class SkinHostMixin {
    @WrapMethod(method = "downloadSkin")
    private NativeImage sbu$standIn(Path cache, String url, Operation<NativeImage> download) throws IOException {
        return StandInSkins.load(url, () -> download.call(cache, url));
    }
}
