package io.github.maltenn.skyblockultimate.core.pack;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import io.github.maltenn.skyblockultimate.core.data.GameDataParser;
import io.github.maltenn.skyblockultimate.core.data.ModVersion;
import io.github.maltenn.skyblockultimate.core.data.VersionRange;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * A setup on the Featured page. It comes with the signed live data, and only ever offers itself: it goes through the
 * same checks as a friend's code, and nothing changes until the player presses a button.
 *
 * @param id the word after {@code /sbu pack}
 * @param by whose setup it is, under the name they chose
 * @param activity what it is for, in a word or two
 * @param partner whether its maker gets something from us for it
 * @param sample one of ours, shown only until there are real ones
 * @param updated when its maker last changed it
 */
public record FeaturedPack(String id, String name, String by, String activity, boolean partner, boolean sample, LocalDate updated,
                           VersionRange versions, PackCode.Read.Ok content) {
    /** What {@code /sbu pack} understands itself, so no pack may be called that. */
    public static final List<String> WORDS = List.of("featured", "import");
    static final String SAMPLES = "/skyblockultimate/packs/samples.json";

    /** Holds the samples, read the first time somebody looks. */
    private static final class Ours {
        private static final List<FeaturedPack> ALL = read();

        private static List<FeaturedPack> read() {
            JsonElement file;
            try (var in = FeaturedPack.class.getResourceAsStream(SAMPLES)) {
                if (in == null) return List.of();
                file = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            } catch (IOException e) {
                return List.of();
            }
            return GameDataParser.parse(Map.of("datasets/packs/v1/samples.json", file), 0, GameData.Origin.BUNDLED, GameData.EMPTY).packs();
        }
    }

    /** The samples that come with the mod. */
    public static List<FeaturedPack> samples() {
        return Ours.ALL;
    }

    /** What the Featured page shows to this version of the mod: the real ones, or ours while there are none. */
    public static List<FeaturedPack> shown(GameData data, ModVersion version) {
        var real = data.packs().stream().filter(p -> p.versions().contains(version)).toList();
        return real.isEmpty() ? samples() : real;
    }

    /** Whose it is and what it is for, in one line. */
    public String line() {
        return "By " + by + " \u00b7 " + activity + (sample ? " \u00b7 Sample" : partner ? " \u00b7 Partner" : "");
    }

    Packs.From from() {
        return new Packs.From(name, id, updated.toString());
    }
}
