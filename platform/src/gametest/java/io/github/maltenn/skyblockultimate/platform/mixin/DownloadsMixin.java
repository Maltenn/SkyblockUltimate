package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import io.github.maltenn.skyblockultimate.core.data.HttpDataFetcher;
import io.github.maltenn.skyblockultimate.platform.FixedDownloads;
import java.io.IOException;
import java.net.URI;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;

/** Game test only: the mod's downloads come from {@link FixedDownloads}, never from the network. */
@Mixin(value = HttpDataFetcher.class, remap = false)
abstract class DownloadsMixin {
    @WrapMethod(method = "fetch")
    private DataFetcher.Response sbu$fixed(URI uri, Optional<String> etag, int maxBytes,
                                           Operation<DataFetcher.Response> live) throws IOException {
        return FixedDownloads.answer(uri);
    }
}
