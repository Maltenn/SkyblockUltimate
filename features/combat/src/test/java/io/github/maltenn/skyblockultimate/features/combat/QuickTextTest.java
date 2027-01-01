package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** The hand-written forms give what the general ones they replaced gave, but what rounds up to 1000k is 1M. */
class QuickTextTest {
    private static String formatted(long n) {
        String unit = n >= 999_950_000_000L ? "T" : n >= 999_950_000 ? "B" : n >= 999_950 ? "M" : n >= 10_000 ? "k" : "";
        if (unit.isEmpty()) return String.format(Locale.ROOT, "%,d", n);
        double value = n / (unit.equals("T") ? 1e12 : unit.equals("B") ? 1e9 : unit.equals("M") ? 1e6 : 1e3);
        String text = String.format(Locale.ROOT, "%.1f", value);
        return (text.endsWith(".0") ? text.substring(0, text.length() - 2) : text) + unit;
    }

    @Test
    void shortNumbers() {
        for (long n = -1_100; n < 120_000; n++) assertEquals(formatted(n), SlayerTracker.shortNumber(n));
        for (long unit : new long[] {1_000, 1_000_000, 1_000_000_000}) {
            // Every half, where rounding could go the other way, and its neighbours.
            for (long half = unit / 20; half < 1_200 * unit; half += unit / 10) {
                for (long n = half - 1; n <= half + 1; n++) assertEquals(formatted(n), SlayerTracker.shortNumber(n));
            }
        }
        var random = new Random(1);
        for (int i = 0; i < 20_000; i++) {
            long n = random.nextLong(1L << random.nextInt(1, 50));
            assertEquals(formatted(n), SlayerTracker.shortNumber(n));
            assertEquals(String.format(Locale.ROOT, "%,d", -n), SlayerTracker.grouped(-n));
        }
        assertEquals("-9,223,372,036,854,775,808", SlayerTracker.grouped(Long.MIN_VALUE));
    }

    @Test
    void familyKeys() {
        for (String name : new String[] {"", " ", "Cave Spider", "  Mushroom -- Cow! ", "_a_", "Ender'man 2", "É Zombie É",
                "İ", "___", "7", "A\nB\n", "!Ghost"}) {
            assertEquals(name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", ""),
                    Family.key(name), name);
        }
    }

    @Test
    void bestiaryCounts() {
        for (String text : new String[] {"0", "9", "1,234", "9,876,543", "999,999,999,999", "1.5k", "12.0", "2M", "007",
                "123456789012345678", "1234567890123456789"}) {
            int scale = text.endsWith("k") ? 3 : text.endsWith("M") ? 6 : 0;
            var value = new BigDecimal(text.replaceAll("[,kM]", "")).movePointRight(scale);
            var amount = BestiaryNumber.amount(text);
            assertEquals(value.setScale(0, java.math.RoundingMode.HALF_UP).longValueExact(), amount.value(), text);
            assertEquals(scale == 0 && value.stripTrailingZeros().scale() <= 0, amount.exact(), text);
        }
    }
}
