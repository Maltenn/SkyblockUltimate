package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Range;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChatLayoutPlanTest {
    static String shown(String line, List<Range> ranges) {
        if (ranges.isEmpty()) return line;
        var out = new StringBuilder();
        for (var range : ranges) out.append(range.before()).append(line, range.start(), range.end());
        return out.toString();
    }

    @Test
    void omittedNameReturnsOnceAndPrivateDirectionStays() {
        var style = new ChatLayoutPlan.Style(ChatLayoutPlan.order(" rank, RANK, , unknown"), true, "hidden", "gray", true);
        String line = "From [MVP+] Eisengolem: Boop!";
        var ranges = ChatLayoutPlan.plan(ChatParts.split(line, "hub").orElseThrow(), style).orElseThrow();
        assertEquals(line, shown(line, ranges));
        assertEquals(0xAAAAAA, ranges.get(2).rgb());
    }

    @Test
    void onlyChangedLinesHaveLayouts() {
        var style = new ChatLayoutPlan.Style(ChatLayoutPlan.DEFAULT, false, "full", "level", true);
        assertTrue(ChatLayoutPlan.plan(ChatParts.split("Party > nea89o: peee", "hub").orElseThrow(), style).isEmpty());
        String line = "[266] ♫ [MVP+] lrg89: a";
        var ranges = ChatLayoutPlan.plan(ChatParts.split(line, "hub").orElseThrow(), style).orElseThrow();
        assertEquals("266 ♫ [MVP+] lrg89: a", shown(line, ranges));
        assertEquals(1, ranges.get(3).colourOf());
    }
}
