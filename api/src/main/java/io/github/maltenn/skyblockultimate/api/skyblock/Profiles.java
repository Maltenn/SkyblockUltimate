package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Local storage keys for profiles that share a UUID across Hypixel networks. */
@Experimental
public final class Profiles {
    public static final String ALPHA_PREFIX = "alpha-";

    /** Between the profile's id and the account: see {@link #member}. */
    private static final Pattern MEMBER = Pattern.compile("(?<profile>.+)_[0-9a-f]{12}");

    private Profiles() {}

    /** The key of a second account on this computer that plays in the same co-op as the first one. */
    public static String member(String key, UUID account) {
        return key + "_" + account.toString().replace("-", "").substring(0, 12);
    }

    public static boolean isMember(String key) {
        return MEMBER.matcher(key).matches();
    }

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

    /** The key of the account that came first, for any member's key. */
    public static String first(String key) {
        var member = MEMBER.matcher(key);
        return member.matches() ? member.group("profile") : key;
    }

    /** The profile's id as Hypixel names it, without what tells networks and accounts apart. */
    public static String uuid(String key) {
        String profile = first(key);
        return alpha(profile) ? profile.substring(ALPHA_PREFIX.length()) : profile;
    }
}
