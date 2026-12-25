package io.github.maltenn.skyblockultimate.core.custom;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;

class ShareCodeTest {
    private static String packed(String prefix, String json) {
        try {
            var out = new ByteArrayOutputStream();
            try (var zip = new GZIPOutputStream(out)) {
                zip.write(json.getBytes(UTF_8));
            }
            return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private static String rule(String fields) {
        return packed(ShareCode.RULE, "{\"format\":1,\"rule\":{" + fields + "}}");
    }

    private static String why(String code) {
        return assertTimeoutPreemptively(Duration.ofSeconds(10), () -> assertInstanceOf(ShareCode.Read.Failed.class, ShareCode.read(code)).why());
    }

    private static Rule read(String code) {
        return assertInstanceOf(ShareCode.Read.OneRule.class, ShareCode.read(code)).rule();
    }

    @Test
    void aWidgetComesBackAsItWas() {
        var widget = new CustomWidget("purse", List.of(Template.parse("Purse: {skyblock.purse:short} §a"), Template.parse("")),
                Optional.of(Expression.parse("skyblock.purse > 5 and a contains \"x\"")), Optional.of("My purse"));
        String code = ShareCode.of(widget);
        assertTrue(code.startsWith("SBU-WIDGET1:"));
        for (String as : List.of(code, "  " + code + "\n", "`" + code + "`", "```" + code + "```", code.substring(0, 40) + "\n" + code.substring(40))) {
            var back = assertInstanceOf(ShareCode.Read.Widget.class, ShareCode.read(as)).widget();
            assertEquals("My purse", back.title());
            assertEquals(widget.lines().stream().map(Template::source).toList(), back.lines().stream().map(Template::source).toList());
            assertEquals(widget.showIf().map(Expression::source), back.showIf().map(Expression::source));
        }
        assertEquals("old", assertInstanceOf(ShareCode.Read.Widget.class, ShareCode.read(ShareCode.of(
                new CustomWidget("old", List.of(Template.parse("a")), Optional.empty())))).widget().title(), "its id is its name");
    }

    @Test
    void aRuleComesBackAsItWasAndOn() {
        for (String spec : List.of("chat \"RARE DROP!\" do title \"{message}\" sound rare cooldown 60",
                "matches \"^From (?!stash: )(?:\\[[^\\]]+\\] )?(?<who>\\w+): \" if a.b == \"x\" do bar \"{who}\" toast \"t\" chat \"c\" sound game:block.bell.use 0.5 2.0",
                "chat \"x y\" do hide", "chat x do toast t heading \"{message}\" icon minecraft:hopper for 9", "chat \"x y\" do replace \"z\"", "trigger auction.sold do sound file:\"my boo.ogg\"")) {
            var rule = RuleSpec.parse("My rule", spec);
            assertEquals(rule.describe(), read(ShareCode.of(rule)).describe());
            assertEquals(rule.cooldownSeconds(), read(ShareCode.of(rule)).cooldownSeconds());
            assertTrue(read(ShareCode.of(rule.withEnabled(false))).enabled());
        }
    }

    @Test
    void brokenOtherAndNewerCodesSayWhatIsWrong() {
        String code = ShareCode.of(RuleSpec.parse("a", "chat \"boo\" do sound ping"));
        assertEquals("Copy a code first", why(""));
        assertEquals("Copy a code first", why(null));
        assertEquals("This is no widget or rule code", why("hello"));
        assertEquals("This is no widget or rule code", why("/sbu rule add x"));
        for (String part : List.of(code.substring(0, code.length() - 9), code.substring(0, 20), "SBU-RULE1:", "SBU-RULE1:!!!", code + "AAAA====x",
                rule("").replace("RULE", "WIDGET"), rule("\"name\":\"a\""), packed(ShareCode.RULE, "[]"), packed(ShareCode.RULE, "{\"rule\":{}}"),
                packed(ShareCode.RULE, "{\"format\":1,\"rule\":7}"), packed(ShareCode.RULE, "{\"format\":1"),
                rule("\"chatContains\":\"a\",\"trigger\":\"b.c\",\"hide\":true"), rule("\"chatContains\":\"a\",\"hide\":true,\"cooldown\":\"soon\""))) {
            assertEquals("This code is damaged. Copy all of it", why(part), part);
        }
        for (String newer : List.of(code.replace("RULE1", "RULE2"), packed(ShareCode.RULE, "{\"format\":2,\"rule\":{}}"),
                rule("\"name\":\"a\",\"chatContains\":\"a\",\"hide\":true,\"command\":\"/coopadd Alex\""))) {
            assertEquals("This code needs a newer version of the mod", why(newer));
        }
        assertEquals("This is a HUD layout. Import it in /sbu hud", why("SBU-HUD1:abc"));
        assertEquals("This is another kind of code", why("SBU-STYLE1:abc"));
    }

    @Test
    void nothingTooBigIsUnpacked() {
        assertEquals("This is too long for a code", why("SBU-RULE1:" + "A".repeat(200_000)));
        assertEquals("This code holds too much", why(packed(ShareCode.RULE, " ".repeat(50_000_000))));
        assertEquals("text is longer than 500 characters", why(rule("\"chatContains\":\"a\",\"title\":\"" + "x".repeat(501) + "\"")));
        assertEquals("Its chat text is too long", why(rule("\"chatContains\":\"" + "x".repeat(301) + "\",\"hide\":true")));
        assertEquals("chat pattern is longer than 300 characters", why(rule("\"chatMatches\":\"" + "x".repeat(301) + "\",\"hide\":true")));
        assertEquals("a widget has 1 to 20 lines", why(packed(ShareCode.WIDGET, "{\"format\":1,\"widget\":{\"lines\":["
                + "\"a\",".repeat(20) + "\"a\"]}}")));
        why(packed(ShareCode.RULE, "[".repeat(60_000)));
        why(rule("\"chatContains\":\"a\",\"hide\":true,\"if\":\"" + "(".repeat(400) + "\""));
    }

    @Test
    void namesAndTextsHoldNothingUnseen() {
        var rule = read(rule("\"name\":\"§4Ad\\nmin\\u202e\",\"chatContains\":\"a\",\"chat\":\"one\\ntwo\\u202e\""));
        assertEquals("Ad min", rule.name());
        assertEquals("one two ", rule.chat().orElseThrow().source());
        assertEquals("Rule", read(rule("\"name\":\" §k \",\"chatContains\":\"a\",\"hide\":true")).name());
    }

    @Test
    void soundsThatAreNotKnownAreSaid() {
        assertEquals("Its sound is not known here", why(rule("\"chatContains\":\"a\",\"sound\":\"horn\"")));
        assertEquals("Its sound is not known here", why(rule("\"chatContains\":\"a\",\"sound_choice\":\"file:../../x.ogg\"")));
    }

    @Test
    void aPatternThatCouldFreezeTheGameIsRefused() {
        for (String slow : List.of("(.*)(.*)(.*)(.*)(.*)x", "(?:){2000000000}", "(?:(?:){2000000000}){2000000000}", "(?=){2000000000}",
                "^{2000000000}x", "(|)".repeat(60) + "(?!)", "(\\\\s*)?".repeat(40) + "(?!)", "($|\\\\b)".repeat(40) + "(?!)", "(?:$)?".repeat(40) + "(?!)",
                "(a*)*b", "(?x)a {2000000000}", "[]a](?:){2000000000}", "\\\\Q[\\\\E(?:){2000000000}[a]", "[a&&[^b]]", "(?:\\\\b{g}){9}")) {
            assertEquals("Its pattern could freeze the game", why(rule("\"chatMatches\":\"" + slow + "\",\"hide\":true")), slow);
        }
    }

    @Test
    void ordinaryPatternsAreFine() {
        for (String fine : List.of("^From (?!stash: )(?:\\[[^\\]]+\\] )?(?<who>\\w+): ", "RARE DROP! (.+)", "^(?:Party|Guild) > .*: (.*)$",
                "(?i)selling|buying", "\\+(\\d[\\d,.]*) (?<skill>\\w+) \\((\\d+)/(\\d+)\\)", "[^a-z]{2,5}?x*+", "\\x{1F600}|\\p{Lu}{3,}", "a(?i:b)c{0,3}",
                "\\bboo\\b", "^You (?:have )?joined .* lobby!$")) {
            assertTrue(ForeignPattern.isSafe(Pattern.compile(fine)), fine);
        }
    }
}
