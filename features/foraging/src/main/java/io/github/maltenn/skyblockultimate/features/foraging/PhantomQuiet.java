package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Sound ids: vanilla 26.4 assets (subtitles.entity.phantom.*); both references match the
 * entity.phantom prefix (SkyHanni MutePhantom.kt, Skyblocker SilencePhantoms.java). */
final class PhantomQuiet {
    enum Mode { KEEP, THIN, MUTE }

    enum Group {
        FLAPS(Mode.MUTE, "minecraft:entity.phantom.flap"),
        CRIES(Mode.THIN, "minecraft:entity.phantom.ambient", "minecraft:entity.phantom.swoop"),
        HITS(Mode.KEEP, "minecraft:entity.phantom.bite", "minecraft:entity.phantom.hurt",
                "minecraft:entity.phantom.death");

        final Set<String> ids;
        final Mode fallback;

        Group(Mode fallback, String... ids) {
            this.fallback = fallback;
            this.ids = Set.of(ids);
        }

        Mode parse(String text) {
            return switch (text) {
                case "keep" -> Mode.KEEP;
                case "thin" -> Mode.THIN;
                case "mute" -> Mode.MUTE;
                default -> fallback;
            };
        }
    }

    static final Set<String> ALL_IDS = Arrays.stream(Group.values())
            .flatMap(group -> group.ids.stream()).collect(Collectors.toUnmodifiableSet());

    static Map<String, Integer> rules(Map<Group, Mode> modes, int gapSeconds) {
        Map<String, Integer> result = new HashMap<>();
        modes.forEach((group, mode) -> {
            if (mode != Mode.KEEP) {
                int gap = mode == Mode.MUTE ? 0 : gapSeconds * 1000;
                group.ids.forEach(id -> result.put(id, gap));
            }
        });
        return Map.copyOf(result);
    }

    static boolean placeOn(String island, boolean galatea, boolean safari) {
        return switch (island) {
            case "galatea", "foraging_2" -> galatea;
            case "safari" -> safari;
            default -> false;
        };
    }

    private PhantomQuiet() {}
}
