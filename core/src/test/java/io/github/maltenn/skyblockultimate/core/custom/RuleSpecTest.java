package io.github.maltenn.skyblockultimate.core.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RuleSpecTest {
    @Test
    void hudActions() {
        assertEquals("x", RuleSpec.parse("bar", "chat \"a\" do bar \"x\"").line().orElseThrow().source());
        assertEquals("x", RuleSpec.parse("t", "trigger a.b do toast \"x\"").toast().orElseThrow().source());
        assertEquals("both: when chat contains \"a\", hide, bar \"x\", toast \"y\"",
                RuleSpec.parse("both", "chat \"a\" do hide bar \"x\" toast \"y\"").describe());
        for (String action : java.util.List.of("bar", "toast")) {
            assertEquals("'" + action + "' needs a value after it", assertThrows(IllegalArgumentException.class,
                    () -> RuleSpec.parse("x", "chat \"a\" do " + action)).getMessage());
        }
    }

    @Test
    void readsWhenIfAndDo() {
        assertEquals("drop: when chat contains \"RARE DROP\", title \"{message}\", sound bell",
                RuleSpec.parse("drop", "chat \"RARE DROP\" do title \"{message}\" sound bell").describe());
        assertEquals("fish: when chat matches /^You caught a (?<fish>.+)!$/ if skyblock.area == \"Crimson Isle\","
                        + " chat \"Fish: {fish}\"",
                RuleSpec.parse("fish", "when matches \"^You caught a (?<fish>.+)!$\" if skyblock.area == \"Crimson Isle\""
                        + " do chat \"Fish: {fish}\"").describe());
        CustomContent.Rule jacob = RuleSpec.parse("jacob",
                "trigger event.starting_soon if event == \"jacobs_contest\" do title \"Jacob in {seconds:time}\" cooldown 60");
        assertEquals(60, jacob.cooldownSeconds());
        assertEquals("event == \"jacobs_contest\"", jacob.condition().orElseThrow().source());
        assertEquals("say \"hi\"", RuleSpec.parse("q", "chat \"x\" do chat \"say \\\"hi\\\"\"").chat().orElseThrow().source());
    }

    @Test
    void explainsMistakes() {
        assertEquals("write 'do' and then the actions: title, chat, sound, bar, toast, heading, icon, for, hide, replace, cooldown",
                assertThrows(IllegalArgumentException.class, () -> RuleSpec.parse("x", "chat \"a\" title \"b\""))
                        .getMessage());
        assertThrows(IllegalArgumentException.class, () -> RuleSpec.parse("x", "chat \"a\" do sound kazoo"));
        assertThrows(IllegalArgumentException.class, () -> RuleSpec.parse("x", "whisper \"a\" do title \"b\""));
        assertThrows(IllegalArgumentException.class, () -> RuleSpec.parse("x", "chat \"a\" if a > 1 title \"b\""));
        assertThrows(IllegalArgumentException.class, () -> RuleSpec.parse("x", "chat \"a\" do"));
    }

    @Test
    void howACardLooks() {
        var rule = RuleSpec.parse("r", "chat x do toast \"got\" heading \"{message}\" icon hopper for 8s sound bell");
        assertEquals(8, rule.look().seconds());
        assertEquals("hopper", rule.look().icon());
        assertEquals("{message}", rule.look().heading().orElseThrow().source());
        assertTrue(rule.describe().endsWith("toast \"got\", heading \"{message}\", icon hopper, for 8 s"), rule.describe());
        for (String wrong : java.util.List.of("title a for 0", "title a for 31", "title a for long", "title a icon hopper",
                "toast a icon \"two words\"", "title a heading b")) {
            assertThrows(IllegalArgumentException.class, () -> RuleSpec.parse("r", "chat x do " + wrong), wrong);
        }
    }
}
