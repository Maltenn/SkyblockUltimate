package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.command.PromptClicks.Choice;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class PromptClicksTest {
    private static final String YES = "/chatprompt 1b2c YES", NO = "/chatprompt 1b2c NO";

    private static List<Choice> read(String... pairs) {
        String[] texts = new String[pairs.length / 2], commands = new String[pairs.length / 2];
        for (int i = 0; i < texts.length; i++) {
            texts[i] = pairs[2 * i];
            commands[i] = pairs[2 * i + 1];
        }
        return PromptClicks.read(Arrays.asList(texts), Arrays.asList(commands));
    }

    @Test
    void readsEachChoice() {
        assertEquals(List.of(new Choice("YES", YES), new Choice("NO", NO)),
                read("Click an option: ", null, "[YES]", YES, " - ", null, "[NO]", NO));
        // Hypixel may split a bracket in pieces or leave its spaces outside.
        assertEquals(List.of(new Choice("PICK UP", "/cb abc-1")),
                read("✆ RING...  ", null, "[", "/cb abc-1", "PICK", "/cb abc-1", " ", null, "UP]", "/cb abc-1"));
        assertEquals(List.of(new Choice("Aye sure do!", "/selectnpcoption pirate r_2_1")),
                read("[Aye sure do!]", "/selectnpcoption pirate r_2_1", " [Tell me more]", null));
    }

    @Test
    void aChoiceMayAnswerWithTheGamesClickPacket() {
        String yes = PromptClicks.custom(1), no = PromptClicks.custom(2);
        assertEquals(List.of(new Choice("YES", yes), new Choice("NO", no)), read("[YES]", yes, " ", null, "[NO]", no));
        assertEquals(List.of(), read("[YES]", "/sbu-click x"));
        assertEquals(List.of(), read("[YES]", "/sbu-click 1 2"));
    }

    @Test
    void onlyKnownCommandsOnTheWholeBracket() {
        for (String bad : List.of("/pay Steve 1000", "/p accept Steve", "chatprompt a YES", "/chatprompt", "/chatprompt ",
                "/chatprompts a", "/chatprompt a\nb", "/chatprompt §a", "/cb " + "x".repeat(231), " /cb a")) {
            assertEquals(List.of(), read("[YES]", bad), bad);
        }
        assertEquals(List.of(), read("[Y", YES, "ES]", NO));
        assertEquals(List.of(), read("[Y", YES, "ES]", null));
        assertEquals(List.of(), read("YES", YES));
        assertEquals(List.of(), read("[ ]", YES));
        assertEquals(List.of(), read());
    }

    @Test
    void anAnswerIsKnownWithoutItsSlash() {
        assertTrue(PromptClicks.isAnswer("selectnpcoption pirate r_2_1"));
        assertTrue(PromptClicks.isAnswer("cb 0f8fad5b"));
        assertFalse(PromptClicks.isAnswer("tptodonexpresso"));
    }

    @Test
    void aLabelThatOccursTwiceIsNobodys() {
        assertEquals(List.of(new Choice("NO", NO)), read("[YES]", YES, "[YES]", NO, "[NO]", NO));
        assertEquals(List.of(), read("[YES]", YES, "[YES]", null));
    }
}
