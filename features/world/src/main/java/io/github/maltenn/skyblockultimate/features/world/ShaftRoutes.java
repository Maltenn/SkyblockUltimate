package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.world.RouteBook.Route;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * All Mineshafts are one island to waypoints, but each kind is another map. A route with the kind's name in front,
 * {@code TOPA_1} or {@code TOPA_1 left}, belongs to that kind only.
 */
final class ShaftRoutes {
    static final String ISLAND = "mineshaft";
    /** OBSERVED SkyHanni MineshaftDetection.kt: the kind is the last word of one sidebar line. Which line is not known. */
    static final TextPattern KIND = TextPattern.of("sidebar.mineshaft_kind", "(?:.*\\s)?(?<kind>[A-Z]{4}_[12CL])",
            "TOPA_1", "12/24/26 m12AB RUBY_C", "12/24/26 m12AB LITT_L");
    private static final Pattern NAMED = Pattern.compile("[a-z]{4}_[12cl](?= |$)");

    private ShaftRoutes() {}

    static String kind(List<String> sidebar) {
        for (String line : sidebar) {
            var match = KIND.compiled().matcher(line);
            if (match.matches()) return match.group("kind");
        }
        return "";
    }

    /** Whether a route may start here by itself. */
    static boolean fits(Route route, String kind) {
        var named = NAMED.matcher(route.key());
        return !named.lookingAt() || named.group().equals(kind.toLowerCase(Locale.ROOT));
    }
}
