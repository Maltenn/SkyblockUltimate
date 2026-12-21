package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Select the nearest marker that belongs unambiguously to our hook. */
public final class BiteMarker {
    /**
     * The countdown stand over the bobber ("1.2", yellow) and the bite alert ("!!!", red). The name arrives without
     * colours, so a two-digit whole number (SkyHanni's REGEX-FAIL "§736", "§772": grey stands near the hook) is
     * refused; only a single digit may come without decimals. Source: SkyHanni FishingHookDisplay.kt; OBSERVED
     */
    public static final TextPattern MARKER = TextPattern.of("world.fishing.bite_marker",
            "(?<alert>!!!)|(?<seconds>\\d{1,2}\\.\\d+|\\d)", "!!!", "1.2", "0.5", "1", "0.55", "12.5");

    public record Candidate(int id, double x, double y, double z, String name) {}
    public record Match(int id, long tenths) {}

    private BiteMarker() {}

    public static void register(PatternCatalog catalog) {
        catalog.observed("SkyHanni FishingHookDisplay.kt", MARKER);
    }

    public static OptionalLong parse(String name) {
        return parse(name, MARKER.compiled());
    }

    private static OptionalLong parse(String name, Pattern pattern) {
        Matcher match = pattern.matcher(CleanText.clean(name));
        if (!match.matches()) {
            return OptionalLong.empty();
        }
        if (match.group("alert") != null) {
            return OptionalLong.of(0);
        }
        String seconds = match.group("seconds");
        try {
            return seconds == null ? OptionalLong.empty() : OptionalLong.of(Math.round(Double.parseDouble(seconds) * 10));
        } catch (NumberFormatException ignored) {
            return OptionalLong.empty();
        }
    }

    public static OptionalInt pick(Vec3 own, List<Vec3> otherHooks, List<Candidate> stands) {
        return pick(own, otherHooks, stands, MARKER.compiled())
                .map(m -> OptionalInt.of(m.id())).orElseGet(OptionalInt::empty);
    }

    /** Keep the time with the id so the platform can use the effective pattern once per candidate. */
    public static Optional<Match> pick(Vec3 own, List<Vec3> otherHooks, List<Candidate> stands, Pattern pattern) {
        double nearest = Double.POSITIVE_INFINITY;
        Match result = null;
        for (Candidate stand : stands) {
            double dx = stand.x() - own.x();
            double dy = stand.y() - own.y();
            double dz = stand.z() - own.z();
            if (dy < 0 || dy > 3 || dx * dx + dz * dz > 1.5 * 1.5) {
                continue;
            }
            Vec3 position = new Vec3(stand.x(), stand.y(), stand.z());
            double distance = position.distanceTo(own);
            if (distance >= nearest || otherHooks.stream().anyMatch(h -> position.distanceTo(h) <= distance)) {
                continue;
            }
            OptionalLong time = parse(stand.name(), pattern);
            if (time.isPresent()) {
                nearest = distance;
                result = new Match(stand.id(), time.getAsLong());
            }
        }
        return Optional.ofNullable(result);
    }
}
