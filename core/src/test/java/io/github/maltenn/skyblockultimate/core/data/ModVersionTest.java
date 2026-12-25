package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Which mods a range in the live data means (docs/data-repo.md, "Which mods an entry is for"). */
class ModVersionTest {
    private static final List<String> ORDER = List.of("0.0.9", "0.1.0-SNAPSHOT", "0.1.0-alpha", "0.1.0-alpha.1",
            "0.1.0-alpha.2", "0.1.0-alpha.10", "0.1.0-beta.1", "0.1.0", "0.1.1-alpha.1", "0.1.1", "0.2.0-alpha.1", "0.2.0");

    private static VersionRange range(String since, String until) {
        return new VersionRange(Optional.ofNullable(since).map(ModVersion::parse),
                Optional.ofNullable(until).map(ModVersion::parse));
    }

    private static List<String> in(String since, String until) {
        var range = range(since, until);
        return ORDER.stream().filter(v -> range.contains(ModVersion.installed(v))).toList();
    }

    private static List<String> from(String first, String last) {
        return ORDER.subList(ORDER.indexOf(first), ORDER.indexOf(last) + 1);
    }

    @Test
    void ordersPreReleasesAsSemVerDoes() {
        var shuffled = ORDER.reversed().stream().map(ModVersion::parse).sorted().map(ModVersion::toString).toList();
        assertEquals(ORDER, shuffled);
    }

    @Test
    void aRangeCanMeanOneAlpha() {
        assertEquals(List.of("0.1.0-alpha.2"), in("0.1.0-alpha.2", "0.1.0-alpha.3"));
        assertEquals(from("0.0.9", "0.1.0-alpha.2"), in(null, "0.1.0-alpha.10"), "10 is above 2");
        assertEquals(from("0.1.0-alpha.10", "0.2.0"), in("0.1.0-alpha.10", null));
        assertEquals(from("0.1.0-SNAPSHOT", "0.1.0-alpha.2"), in("0.1.0", "0.1.0-alpha.10"));
        assertEquals(from("0.1.0-alpha.2", "0.1.1"), in("0.1.0-alpha.2", "0.2.0"));
        assertEquals(List.of("0.1.0"), in("0.1.0-zzz", "0.1.1").stream().filter(v -> !v.contains("0.1.1")).toList(),
                "how to reach only the alphas that ignore suffixes");
    }

    @Test
    void endsWithoutSuffixMeanWhatTheyAlwaysMeant() {
        assertEquals(from("0.1.0-SNAPSHOT", "0.1.0"), in("0.1.0", "0.1.1"));
        assertEquals(from("0.1.0-SNAPSHOT", "0.2.0"), in("0.1.0", null));
        assertEquals(List.of("0.0.9"), in(null, "0.1.0"), "the alphas of 0.1.0 are not below it");
    }

    @Test
    void emptyRangesAreRefused() {
        for (String[] bad : new String[][] {{"0.1.0", "0.1.0"}, {"0.1.0-alpha.3", "0.1.0"}, {"0.1.0-alpha.3", "0.1.0-alpha.3"},
                {"0.1.0-alpha.10", "0.1.0-alpha.9"}, {"0.2.0", "0.1.0-alpha.1"}}) {
            assertThrows(IllegalArgumentException.class, () -> range(bad[0], bad[1]), () -> Arrays.toString(bad));
        }
    }

    @Test
    void anOddSuffixCostsAnEntryButNotTheModItsData() {
        for (String odd : List.of("0.1.0-alpha.05", "0.1.0-my_build", "0.1.0-", "0.1.0-a..b")) {
            assertThrows(IllegalArgumentException.class, () -> ModVersion.parse(odd), odd);
            assertEquals("0.1.0", ModVersion.installed(odd).toString());
        }
        assertEquals("0.1.0-alpha.5", ModVersion.installed("0.1.0-alpha.5+mc26.4_dirty").toString());
        assertThrows(IllegalArgumentException.class, () -> ModVersion.installed("next"));
    }

    @Test
    void aKillForABrokenAlphaSparesTheFixedOne() {
        var data = GameDataParser.parse(Map.of("datasets/killswitch/v1/a.json", JsonParser.parseString("""
                {"schema":1,"entries":[{"id":"k","kind":"feature","target":"garden.timer","reason":"Broken","issued":"2026-12-24",
                "modVersions":{"until":"0.1.0-alpha.7"}}]}""")), 7, GameData.Origin.DOWNLOAD, GameData.EMPTY);
        assertFalse(data.problems().containsKey("killswitch"), data.problems().toString());
        for (int alpha = 1; alpha < 12; alpha++) {
            boolean killed = data.directivesFor(ModVersion.installed("0.1.0-alpha." + alpha), LocalDate.EPOCH)
                    .isFeatureKilled(Id.of("garden.timer"));
            assertEquals(alpha < 7, killed, "alpha " + alpha);
        }
        assertTrue(data.directivesFor(ModVersion.installed("0.1.0"), LocalDate.EPOCH).featureKills().isEmpty());
    }
}
