package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Map;
import java.util.Optional;

/** Which warps the Fast Travel pages showed as unlocked, by the word after {@code /warp}. */
@Experimental
public record WarpAccess(Map<String, Boolean> warps) {
    public WarpAccess {
        warps = Map.copyOf(warps);
    }

    /** Empty when the warp was not seen, or when its button said neither (an event warp out of season). */
    public Optional<Boolean> unlocked(String warp) {
        return Optional.ofNullable(warps.get(warp));
    }
}
