package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Kind;
import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Prompt;
import java.util.List;
import org.junit.jupiter.api.Test;

class PromptLineTest {
    private Prompt parse(String line, String... history) {
        return PromptLine.read(line, List.of(), List.of(history), TextPattern::compiled).orElseThrow();
    }

    @Test
    void choicesAndSubjects() {
        var yes = parse("[NPC] Trevor: Take a hunt? [ no ] - [YES]", "[NPC] Other: Hello");
        assertEquals(Kind.YES_NO, yes.kind());
        assertEquals("Take a hunt?", yes.subject());
        assertEquals(List.of("no", "YES"), yes.choices());
        var options = parse("Select an option: [First] [Second] - [Third]", "[NPC] Bob: Hi",
                "[NPC] Alice: Choose a path", "Some noise");
        assertEquals(Kind.OPTIONS, options.kind());
        assertEquals("Alice: Choose a path", options.subject());
        assertEquals(List.of("First", "Second", "Third"), options.choices());
        var call = parse("[Abiphone] Trevor is calling! [Pick Up]");
        assertEquals(Kind.CALL, call.kind());
        assertEquals("Trevor", call.subject());
        assertEquals(List.of("Pick Up"), call.choices());
        assertEquals("Maddox", parse("Incoming Abiphone call from Maddox! [Answer]").subject());
        var queue = parse("Requeue for The Catacombs? [Click here]");
        assertEquals(Kind.REQUEUE, queue.kind());
        assertEquals("Requeue", queue.subject());
        assertEquals(List.of("Click here"), queue.choices());
        assertEquals("Bob: " + "x".repeat(42) + "…", parse("[YES] [NO]", "[NPC] Bob: " + "x".repeat(90)).subject());
    }

    @Test
    void onlyUnnamedCallsBorrowTheLatestWholeHeader() {
        String ring = "✆ RING... RING...  [PICK UP] ";
        String header = "✆ Hoppity ✆ ";
        assertEquals("Hoppity", parse(ring, "✆ Maddox ✆", header, "noise").subject());
        assertEquals("Maddox", parse(ring, header, "✆ Maddox ✆").subject());
        assertEquals("Call", parse(ring, "[NPC] Fred: ✆ hello", "Bob: " + header).subject());
        assertEquals("Trevor", parse("[Abiphone] Trevor is calling! [Pick Up]", header).subject());
        assertEquals("Yes / No", parse("[YES] [NO]", header).subject());
    }

    @Test
    void channelsCannotImitatePrompts() {
        for (String prefix : List.of("Party > Bob: ", "Guild > Bob: ", "Co-op > Bob: ", "From Bob: ", "To Bob: ",
                "Bob: ", "[MVP+] Bob: ", "[245] [VIP] Bob: ", "  Party > ")) {
            assertTrue(PromptLine.read(prefix + "Ready? [YES] [NO]", List.of("Click to answer"), List.of(),
                    TextPattern::compiled).isEmpty(), prefix);
        }
    }

    @Test
    void hoverCanIdentifyAnInviteButCannotTurnChatIntoAPrompt() {
        assertTrue(PromptLine.read("[YES] [NO]", List.of("Accept party invitation"), List.of(),
                TextPattern::compiled).isEmpty());
        assertTrue(PromptLine.read("Bob: [YES] [NO]", List.of("Click to confirm"), List.of(),
                TextPattern::compiled).isEmpty());
    }

    @Test
    void malformedOrManyChoices() {
        for (String line : List.of("", "[] []", "[".repeat(20), "[YES]".repeat(20), "Click an option: [ ] [ ]")) {
            assertTrue(PromptLine.read(line, List.of(), List.of(), TextPattern::compiled).isEmpty());
        }
        assertEquals(6, parse("Select an option: " + "[Next] ".repeat(20)).choices().size());
    }
}
