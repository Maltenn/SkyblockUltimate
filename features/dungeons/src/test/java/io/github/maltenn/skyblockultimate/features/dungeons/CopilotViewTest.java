package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class CopilotViewTest {
    private static CopilotView view(String style, String text, String done, String coming, int turn, long meters, boolean words, boolean away) {
        return new CopilotView(style, new CopilotStep("x", text, "", Tone.NEUTRAL), done, coming, "Blood rush", turn, meters, words, away);
    }

    private static String words(Element e) {
        var out = new StringBuilder();
        read(e, out);
        return out.toString().strip();
    }

    private static void read(Element e, StringBuilder out) {
        switch (e) {
            case Element.Text t -> {
                t.spans().forEach(s -> out.append(s.text()));
                out.append('|');
            }
            case Element.Flow f -> f.children().forEach(c -> read(c, out));
            case Element.Stack s -> s.children().forEach(c -> read(c, out));
            case Element.Box b -> read(b.child(), out);
            case Element.Flex f -> read(f.child(), out);
            default -> { }
        }
    }

    @Test void aDistanceStandsApartFromTheWords() {
        assertEquals("Open the Wither door", CopilotView.words("Open the Wither door \u00b7 14 m"));
        assertEquals(14, CopilotView.meters("Open the Wither door \u00b7 14 m"));
        assertEquals("Clear Blood \u00b7 3 left", CopilotView.words("Clear Blood \u00b7 3 left"));
        assertEquals(-1, CopilotView.meters("Clear Blood \u00b7 3 left"));
    }

    @Test void theLadderSaysDoneNowAndComing() {
        assertEquals("Pick up the key|Open the Wither door|14 m|Solve Water Board|",
                words(view("waypoint", "Open the Wither door \u00b7 14 m", "Pick up the key", "Solve Water Board", 3, 14, false, false).top()));
        assertEquals("Enter the boss|", words(view("waypoint", "Enter the boss", "", "", -1, -1, false, false).top()));
        var folded = (Element.Box) view("waypoint", "A", "B", "C", -1, -1, false, false).top();
        assertEquals(1, ((Element.Flow) folded.child()).children().size(), "one HUD row");
    }

    @Test void underTheCrosshairOnlyWhatHelpsNow() {
        assertEquals("Go to Blood|", words(view("waypoint", "Go to Blood", "", "", 0, 30, true, false).aim()));
        assertEquals("30 m|", words(view("waypoint", "Go to Blood", "", "", 6, 30, false, true).aim()));
        assertEquals("Go to Blood|30 m|", words(view("waypoint", "Go to Blood", "", "", 6, 30, true, true).aim()));
        assertSame(Element.EMPTY, view("waypoint", "Go to Blood", "", "", 0, 30, false, false).aim());
        for (String style : List.of("role_strip", "arrow_block", "card")) assertSame(Element.EMPTY, view(style, "A", "", "", 6, 30, true, true).aim());
    }

    @Test void theOtherStyles() {
        assertEquals("Blood rush|Go to Blood|30 m|", words(view("role_strip", "Go to Blood", "", "", 6, 30, true, true).top()));
        assertEquals("Go to Blood|Blood rush, 30 m|", words(view("arrow_block", "Go to Blood", "", "", 6, 30, true, true).top()));
        assertEquals("Next|Go to Blood \u00b7 30 m|", words(view("card", "Go to Blood \u00b7 30 m", "", "", 6, 30, true, true).top()));
    }

    /** A key out of sight is not a key picked up. */
    @Test void doneIsOnlyWhatIsProven() {
        assertEquals("Kill crypts", CopilotTrail.past("Kill 1 more crypt"));
        assertEquals("Find secrets", CopilotTrail.past("Find 15 more secrets"));
        assertEquals("Pick up the Wither key", CopilotTrail.past("Pick up the Wither key"));
        var trail = new CopilotTrail();
        var key = rule("pick_up_key");
        var find = rule("find_key");
        var door = rule("open_wither_door");
        trail.update(key, CopilotRulesTest.keys("pick_up_key", 0), null);
        trail.update(find, CopilotRulesTest.keys("find_key", 0), null);
        assertEquals("", trail.done());
        trail.update(key, CopilotRulesTest.keys("pick_up_key", 0), null);
        trail.update(door, CopilotRulesTest.keys("open_wither_door", 1), null);
        assertEquals("Pick up the key", trail.done());
        trail.update(find, CopilotRulesTest.keys("find_key", 0), null);
        assertEquals("Open the Wither door", trail.done());
        assertEquals("Open the Wither door", CopilotTrail.coming(find, CopilotRulesTest.keys("find_key", 0)));
    }

    private static CopilotRules.Rule rule(String id) {
        return CopilotRules.RULES.stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
    }
}
