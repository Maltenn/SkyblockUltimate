package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode.BadCode;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode.Style;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StyleCodeTest {
    private static final Map<String, Setting<?>> KNOWN = Map.of(
            "a.font", Setting.choice("a.font", "smooth", "smooth", "game"),
            "a.ours", Setting.toggle("a.ours", true),
            "a.width", Setting.wholeNumber("a.width", 236, 160, 400),
            "a.edge", Setting.choice("a.edge", "none", "none", "both"));
    private static final String TABLE = """
            {"code": {"looks": ["full", "plain"], "settings": [
              {"setting": "a.font", "bits": 3, "values": ["smooth", "game"]},
              {"setting": "a.ours", "bits": 1},
              {"setting": "a.width", "bits": 9}%s]}}""";
    private static final String MORE = ", {\"setting\": \"a.edge\", \"bits\": 2, \"values\": [\"none\", \"both\"]}";
    private static final Map<String, JsonElement> START = Map.of("a.font", new JsonPrimitive("smooth"),
            "a.ours", new JsonPrimitive(true), "a.width", new JsonPrimitive(236), "a.edge", new JsonPrimitive("both"));

    private final StyleCode table = StyleCode.parse(TABLE.formatted(""));
    private final StyleCode longer = StyleCode.parse(TABLE.formatted(MORE));
    private final Style style = new Style("plain", Map.of("a.font", new JsonPrimitive("game"),
            "a.ours", new JsonPrimitive(false), "a.width", new JsonPrimitive(400L)));

    private Style read(StyleCode from, String text) throws BadCode {
        return from.read(text, KNOWN, look -> START);
    }

    private String refused(StyleCode from, String text) {
        return assertThrows(BadCode.class, () -> read(from, text)).getMessage();
    }

    @Test
    void comesBackTheSame() throws BadCode {
        String code = table.write(style);
        assertEquals(style, read(table, code));
        assertEquals(style, read(table, "try mine: **" + code + "** !"));
        assertTrue(code.length() < 20, code);
        assertEquals(List.of(), longer.check(KNOWN));
    }

    @Test
    void anOldCodeReadsAfterTheTableGrew() throws BadCode {
        Style read = read(longer, table.write(style));
        assertEquals(new JsonPrimitive("game"), read.values().get("a.font"));
        assertEquals(new JsonPrimitive("both"), read.values().get("a.edge"), "what the code does not say is the look's");
    }

    @Test
    void refusesWhatIsNotExactlyRight() {
        String code = table.write(style);
        assertEquals("No style code there", refused(table, "hello"));
        assertEquals("Made with a newer version", refused(table, code.replace("SBU1", "SBU2")));
        assertEquals("Made with a newer version", refused(table, longer.write(new Style("full", START))));
        for (int i = 5; i < code.length(); i++) {
            char other = code.charAt(i) == 'A' ? 'B' : 'A';
            String broken = code.substring(0, i) + other + code.substring(i + 1);
            assertTrue(refused(table, broken).startsWith("That code") || refused(table, broken).startsWith("Made"), broken);
            assertEquals("That code is not complete", refused(table, code.substring(0, i) + (i == 5 ? "A" : "")));
        }
        assertEquals("That code is not complete", refused(table, "SBU1-" + "A".repeat(3000)));
    }

    @Test
    void aValueTheSettingDoesNotTakeIsRefused() {
        Style narrow = new Style("full", Map.of("a.font", new JsonPrimitive("smooth"), "a.ours", new JsonPrimitive(true),
                "a.width", new JsonPrimitive(12L)));
        assertEquals("That code is not complete", refused(table, table.write(narrow)));
    }

    @Test
    void aValueWithoutAPlaceNeverStopsAStyleFromBeingWritten() throws BadCode {
        Style odd = new Style("next year", Map.of("a.font", new JsonPrimitive("runes"), "a.ours", new JsonPrimitive(true),
                "a.width", new JsonPrimitive(9000L)));
        Style tall = new Style("plain", Map.of("a.font", new JsonPrimitive("game"), "a.ours", new JsonPrimitive(true),
                "a.width", new JsonPrimitive(-4L)));
        // The rest of the style is right; what the table does not know is the first of its row.
        var wide = Map.<String, Setting<?>>of("a.font", KNOWN.get("a.font"), "a.ours", KNOWN.get("a.ours"),
                "a.width", Setting.wholeNumber("a.width", 236, 0, 511));
        assertEquals(new Style("full", Map.of("a.font", new JsonPrimitive("smooth"), "a.ours", new JsonPrimitive(true),
                "a.width", new JsonPrimitive(511L))), table.read(table.write(odd), wide, look -> START));
        assertEquals(new JsonPrimitive(0L), table.read(table.write(tall), wide, look -> START).values().get("a.width"));
    }

    @Test
    void theTableIsChecked() {
        assertEquals(1, StyleCode.parse(TABLE.formatted("").replace("\"bits\": 9", "\"bits\": 8")).check(KNOWN).size());
        assertEquals(1, StyleCode.parse(TABLE.formatted("").replace("a.ours", "a.theirs")).check(KNOWN).size());
        assertThrows(IllegalArgumentException.class, () -> StyleCode.parse("{}"));
        assertThrows(IllegalArgumentException.class, () -> table.write(new Style("full", Map.of())));
    }
}
