package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.features.everyday.BridgeRewrite.Bridged;
import java.util.List;
import org.junit.jupiter.api.Test;

class BridgeLookTest {
    private static Bridged read(String line, String style, String label) {
        return BridgeRewrite.rewrite(line, BridgeRewrite.Rules.parse("Bot", true, style, label)).orElseThrow();
    }

    private static Span span(String text, int rgb) {
        return new Span(text, rgb, false);
    }

    @Test
    void coloursEachPart() {
        assertEquals(List.of(span("Guild > ", BridgeLook.GUILD), span("Discord", BridgeLook.DISCORD),
                        span(" [", BridgeLook.QUIET), span("Alex", BridgeLook.colour("alex")), span("]: ", BridgeLook.QUIET),
                        span("see ", BridgeLook.TEXT), span("https://a.b/c", BridgeLook.LINK), span(" now", BridgeLook.TEXT)),
                BridgeLook.spans(read("Guild > Bot: Alex: see https://a.b/c now", "guild", "Discord"), true));
        assertEquals(List.of(span("Discord", BridgeLook.DISCORD), span(" > ", BridgeLook.QUIET),
                        span("Alex", BridgeLook.NAME), span(": ", BridgeLook.QUIET), span("hi", BridgeLook.TEXT)),
                BridgeLook.spans(read("Officer > Bot: Alex: hi", "short", "Discord"), false));
        assertEquals(BridgeLook.OFFICER,
                BridgeLook.spans(read("Officer > Bot: Alex: hi", "guild", "Discord"), false).getFirst().rgb());
    }

    @Test
    void theTextNeverChanges() {
        for (String label : List.of("Discord", "G", "Guild", "Alex")) {
            for (String style : List.of("guild", "short")) {
                for (String body : List.of("Alex: hi", "Guild: Guild: Guild", "a] b: x", "Discord: Discord [Discord]: x",
                        "G > G > G", "Alex » https://x.y https://x.y")) {
                    var line = read("Guild > Bot: " + body, style, label);
                    var spans = BridgeLook.spans(line, true);
                    assertEquals(line.text(), String.join("", spans.stream().map(Span::text).toList()));
                    assertEquals(1, spans.stream().filter(s -> s.rgb() == BridgeLook.DISCORD).count());
                }
            }
        }
    }

    @Test
    void anAuthorKeepsOneColour() {
        assertEquals(BridgeLook.colour("Alex"), BridgeLook.colour("ALEX"));
        assertNotEquals(1, List.of("Alex", "Sam", "Kim", "Jo", "Robin").stream().map(BridgeLook::colour).distinct().count());
    }
}
