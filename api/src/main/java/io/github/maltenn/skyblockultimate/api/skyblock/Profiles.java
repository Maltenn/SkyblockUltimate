package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Optional;

/** Local storage keys for profiles that share a UUID across Hypixel networks. */
@Experimental
public final class Profiles {
    public static final String ALPHA_PREFIX = "alpha-";

    private Profiles() {}

    /** Prefer the published ID. Until it arrives, scope the profile name to the same network. */
    public static Optional<String> key(Values values) {
        return values.get(SkyblockValues.PROFILE_ID).or(() -> values.get(SkyblockValues.PROFILE)
                .map(name -> nameKey(values, name)));
    }

    /** Scope a name supplied directly by a profile change event, even before values are published. */
    public static String nameKey(Values values, String name) {
        return values.get(SkyblockValues.ALPHA).orElse(false) ? ALPHA_PREFIX + name : name;
    }

    public static boolean alpha(String key) {
        return key.startsWith(ALPHA_PREFIX);
    }

    public static String uuid(String key) {
        return alpha(key) ? key.substring(ALPHA_PREFIX.length()) : key;
    }
}
