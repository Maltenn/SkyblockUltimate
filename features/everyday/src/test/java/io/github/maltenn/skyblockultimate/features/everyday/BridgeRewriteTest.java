package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.everyday.BridgeRewrite.Rules;
import java.util.List;
import org.junit.jupiter.api.Test;

class BridgeRewriteTest {
    private static final Rules RULES = Rules.parse("guildbot,Relay Other", true, "guild", "Discord");
    private static final String PREFIX = "Guild > GuildBot: ";

    private static String show(String line, Rules rules) {
        return BridgeRewrite.rewrite(line, rules).orElseThrow().text();
    }

    @Test
    void handlesRanksEmblemsAndSeveralBots() {
        assertEquals("Guild > Discord [Alex]: hello", show("Guild > [VIP] GuildBot [Bot]: Alex: hello", RULES));
        assertEquals("Guild > Discord [Alex]: gg", show("Guild > ⚔ [MVP++] GuildBot: Alex » gg", RULES));
        assertEquals("Guild > Discord [Big Alex]: hi", show("Guild > GuildBot [IRON]: Big Alex > hi", RULES));
        assertEquals("Guild > Discord [Alex]: a: b", show("Guild > [MVP+] Relay [Iron]: Alex: a: b", RULES));
        assertEquals("Guild > Discord [Alex]: hi", show("Guild > [MVP++] OTHER [Em]: Alex: hi", RULES));
    }

    @Test
    void officerIsOptional() {
        String line = "Officer > GuildBot: Alex: hello";
        assertEquals("Officer > Discord [Alex]: hello", show(line, RULES));
        assertTrue(BridgeRewrite.rewrite(line, Rules.parse("GuildBot", false, "short", "Discord")).isEmpty());
    }

    @Test
    void stripsOneLabelAndEscapesOnlyDisplayBrackets() {
        var shortRules = Rules.parse("GuildBot", true, "short", "  DC_2 ");
        assertEquals("DC_2 > Alex: hi", show(PREFIX + "DC_2 > Alex: hi", shortRules));
        assertEquals("DC_2 > Alex: hi", show(PREFIX + "[DC_2] Alex » hi", shortRules));
        var result = BridgeRewrite.rewrite(PREFIX + "Discord > A]b > hi » there", RULES).orElseThrow();
        assertEquals("A]b", result.name());
        assertEquals("Guild > Discord [A)b]: hi » there", result.text());
        for (String invalid : List.of(" ", "My Bot", "D!", "a".repeat(17))) {
            assertEquals("Discord", Rules.parse("Relay", true, "guild", invalid).label());
        }
    }

    @Test
    void keepsUnrelatedOrIncompleteLines() {
        for (String body : List.of("Bridge online", "hello", "https://example.com", " : hi", "Alex:  ",
                "x".repeat(33) + ": hi", "Discord > Bridge online")) {
            assertTrue(BridgeRewrite.rewrite(PREFIX + body, RULES).isEmpty(), body);
        }
        assertTrue(BridgeRewrite.rewrite("Guild > GuildBot2: Alex: hi", RULES).isEmpty());
        assertTrue(BridgeRewrite.rewrite(PREFIX + "Alex: hi", Rules.parse("", true, "guild", "Discord")).isEmpty());
    }
}
