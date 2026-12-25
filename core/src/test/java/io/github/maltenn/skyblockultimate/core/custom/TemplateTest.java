package io.github.maltenn.skyblockultimate.core.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TemplateTest {
    private static final Map<String, Object> VALUES = Map.of("skyblock.purse", 1_234_567L, "rate", 0.4231,
            "secs", 760L, "skyblock.date", new SkyblockDate(SkyblockDate.Season.LATE_WINTER, 14), "name", "Farming",
            "xp", 12.0);

    private static String render(String source) {
        return Template.parse(source).render(VALUES::get);
    }

    @Test
    void fillsValuesInEachFormat() {
        assertEquals("Purse: 1.2M", render("Purse: {skyblock.purse:short}"));
        assertEquals("1,234,567", render("{skyblock.purse:comma}"));
        assertEquals("1234567", render("{skyblock.purse}"));
        assertEquals("42.3%", render("{rate:percent}"));
        assertEquals("0.42", render("{rate:2dp}"));
        assertEquals("12m 40s", render("{secs:time}"));
        assertEquals("Late Winter 14th", render("{skyblock.date}"));
        assertEquals("FARMING 12", render("{name:upper} {xp}"));
        assertEquals("Missing: -", render("Missing: {nothing.here}"));
        assertEquals("{literal}", render("{{}literal}"));
    }

    @Test
    void shortNumbers() {
        assertEquals("999", Template.shortNumber(999));
        assertEquals("1k", Template.shortNumber(1_000));
        assertEquals("1.5k", Template.shortNumber(1_500));
        assertEquals("1M", Template.shortNumber(999_960));
        assertEquals("−2.5B", Template.shortNumber(-2_500_000_000.0));
    }

    @Test
    void listsNamesAndRejectsMistakes() {
        assertEquals(List.of("a", "b"), Template.parse("{a} and {b:short}").names());
        assertThrows(IllegalArgumentException.class, () -> Template.parse("{a"));
        assertThrows(IllegalArgumentException.class, () -> Template.parse("{}"));
        assertThrows(IllegalArgumentException.class, () -> Template.parse("{a:shout}"));
    }
}
