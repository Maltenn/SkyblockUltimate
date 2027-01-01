package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** What the module remembers or works out by hand must say the same as reading it anew. */
class OwnCostTest {
    @AfterEach
    void undo() {
        TextPattern.applyRemote(Map.of(), id -> false);
    }

    private static void correct(TextPattern pattern, String regex, String example) {
        var rejected = TextPattern.applyRemote(Map.of(pattern.key(), new PatternOverride(regex, List.of(example))), id -> false);
        assertTrue(rejected.isEmpty(), rejected.toString());
    }

    @Test
    void aCorrectedPatternRunsWithoutItsAnchor() {
        var lines = new LineMatcher(Cold.LINE);
        assertEquals("15", lines.match("Cold: -15❄").group("level"));
        assertFalse(lines.matches("Frost: 15"));
        correct(Cold.LINE, "Frost: (?<level>\\d+)", "Frost: 3");
        assertEquals("15", lines.match("Frost: 15").group("level"));
        assertFalse(lines.matches("Cold: -15❄"));
    }

    @Test
    void perksAreReadAgainWhenTheirLoreOrTheWordingChanges() {
        var reader = new HotmPerk.Reader();
        var first = reader.read("Mole", List.of("Level 3/50", "ENABLED"));
        assertSame(first, reader.read("Mole", List.of("Level 3/50", "ENABLED")));
        assertEquals(4, reader.read("Mole", List.of("Level 4/50", "ENABLED")).level());
        assertEquals(HotmPerk.State.UNKNOWN, reader.read("Mole", List.of("Rank 5")).state());
        correct(HotmPerk.LEVEL, "Rank (?<level>\\d+)(?:/(?<max>\\d+))?", "Rank 5");
        assertEquals(5, reader.read("Mole", List.of("Rank 5")).level());
    }

    @Test
    void commissionsAreReadAgainWhenTheWidgetOrTheWordingChanges() {
        var lines = List.of("Goblin Slayer: 40%", "Mithril Miner: DONE");
        var open = CommissionTargets.open(lines);
        assertEquals(List.of("Goblin Slayer"), open.stream().map(CommissionTargets.Target::commission).toList());
        assertSame(open, CommissionTargets.open(List.copyOf(lines)));
        assertNotEquals(open, CommissionTargets.open(List.of("Goblin Slayer: 41%")));
        assertEquals(open, CommissionTargets.open(lines));
        correct(MiningPatterns.COMMISSION, "(?<name>[^=]+)=(?<state>DONE|\\d+%)", "Goblin Slayer=40%");
        assertTrue(CommissionTargets.open(lines).isEmpty());
    }

    @Test
    void numbersAreWrittenAsBefore() {
        var random = new Random(3);
        for (int i = 0; i < 200_000; i++) {
            long n = random.nextLong(1L << random.nextInt(1, 45)) * (random.nextBoolean() ? 1 : -1);
            assertEquals(formatted(n).replace('-', '−'), MiningTab.compact(n));
            assertEquals(String.format(Locale.US, "%,d", n).replace('-', '−'), MiningTab.grouped(n));
            assertEquals(String.format(Locale.ROOT, "%,.2f", n / 100.0).replace('-', '−'), WeightCard.format(n));
        }
        for (long n : new long[] {0, 999, 1_000, 1_049, 1_050, 9_949, 9_950, 9_999, 10_000, 999_499, 999_999, 1_000_000,
                1_049_999, 1_050_000, 1_950_000, 12_000_000}) {
            assertEquals(formatted(n).replace('-', '−'), MiningTab.compact(n));
        }
    }

    private static String formatted(long n) {
        long a = Math.abs(n);
        if (a >= 999_950_000) return String.format(Locale.ROOT, "%.1fB", n / 1e9).replace(".0B", "B");
        if (a >= 999_500) return String.format(Locale.ROOT, "%.1fM", n / 1e6).replace(".0M", "M");
        if (a >= 10_000) return Math.round(n / 1e3) + "k";
        return a >= 1_000 ? String.format(Locale.ROOT, "%.1fk", n / 1e3).replace(".0k", "k") : Long.toString(n);
    }

    @Test
    void numbersAreReadAsBefore() {
        for (String text : List.of("0", "12", "1,234", "1,234,567", "5,141,173.2", "2.5k", "2.5K", "1.25M", "1.2345k", "12.3456k",
                "3B", "1.5", "5.", ".", ",", "", "k", "12 k", "1.2.3", "7x", "x7", "999,999,999,999,999", "1,234,567.5M", "0.1k", "1kk")) {
            assertEquals(matched(text), MiningTab.number(text), text);
        }
    }

    private static OptionalLong matched(String text) {
        var m = MiningPatterns.NUMBER.compiled().matcher(text);
        if (!m.find()) return OptionalLong.empty();
        try {
            double unit = switch (m.group(2).toLowerCase(Locale.ROOT)) {
                case "k" -> 1e3;
                case "m" -> 1e6;
                case "b" -> 1e9;
                default -> 1;
            };
            return OptionalLong.of(Math.round(Double.parseDouble(m.group(1).replace(",", "")) * unit));
        } catch (NumberFormatException e) {
            return OptionalLong.empty();
        }
    }
}
