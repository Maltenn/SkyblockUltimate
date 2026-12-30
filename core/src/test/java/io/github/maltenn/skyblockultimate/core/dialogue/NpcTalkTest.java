package io.github.maltenn.skyblockultimate.core.dialogue;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class NpcTalkTest {
    private static final String DON = "Don Expresso";
    private final NpcTalk talk = new NpcTalk();

    private boolean hears(String who, String text, double now) {
        return talk.hears(who, text, false, "hub", now);
    }

    @Test
    void whatIsSaidToTheWholeLobbyIsNotSaidToThePlayer() {
        assertFalse(hears(DON, "WHAT ARE YOU GUYS WAITING FOR", 0));
        assertFalse(hears("Jacob", "My contest has started!", 100));
        assertFalse(hears("Elle", "The supplies are in the lava!", 200));
        assertFalse(hears("Mort", "Here, I found this map when I first entered the dungeon.", 300));
    }

    @Test
    void theOneThePlayerClickedTalksUntilTheyPause() {
        talk.clicked(() -> List.of("CLICK", DON), true, 0);
        assertTrue(hears(DON, "EWWW WHAT IS THIS?", 2_000));
        assertTrue(hears(DON, "FEED ME", 9_000), "goes on");
        assertFalse(hears("Jacob", "My contest has started!", 9_100), "somebody else, far away");
        assertFalse(hears(DON, "I WANT TO SPEAK TO YOUR MANAGER", 60_000), "to everybody again");
        assertTrue(talk.hears(DON, "FEED ME", true, "hub", 70_000), "while the box still shows him");
    }

    @Test
    void aTagMayBeLongerThanTheNameInChat() {
        talk.clicked(() -> List.of("Maddox the Slayer"), false, 0);
        assertFalse(hears("Mad", "Hello?", 100));
        assertTrue(hears("Maddox", "Hello?", 100));
    }

    @Test
    void somebodyWithoutANameAnswersAtOnceButAFightIsNoTalk() {
        talk.clicked(List::of, true, 0);
        assertTrue(hears("Golden Dragon", "Hello.", 200));
        talk.clicked(List::of, true, 20_000);
        assertFalse(hears(DON, "FEED ME", 22_000), "too late for an answer");
        talk.clicked(() -> List.of("[Lv25] Goblin 800/800"), true, 40_000);
        assertFalse(hears(DON, "FEED ME", 40_100), "a mob");
        talk.clicked(List::of, false, 60_000);
        assertFalse(hears(DON, "FEED ME", 60_100), "a hit");
    }

    @Test
    void anAnswerInChatGoesOnWithTheTalk() {
        talk.clicked(() -> List.of("Trevor"), true, 0);
        assertTrue(hears("Trevor", "Hunt today?", 100));
        talk.answered(40_000);
        assertTrue(hears("Trevor", "You can find your ELUSIVE animal near the Oasis.", 40_300));
        assertFalse(hears("Jacob", "My contest has started!", 50_000));
    }

    @Test
    void aCallIsForThePlayer() {
        assertFalse(hears("Hoppity", "✆ What's up?", 0));
        talk.rang(1_000);
        assertTrue(hears("Hoppity", "✆ What's up?", 40_000), "it rang for a while");
        assertFalse(hears(DON, "FEED ME", 41_000));
        talk.rang(100_000);
        assertTrue(hears("Chuckleton", "Hello adventurer!", 103_000), "not everybody has the sign");
    }

    private boolean clicked(String who, String island) {
        talk.reset();
        talk.clicked(() -> List.of(who), true, 0);
        return talk.hears(who, "Hello Adventurer!", false, island, 100);
    }

    @Test
    void whoeverTakesCommissionsOpensNoBox() {
        assertFalse(clicked("King Thormyr", "dwarven_mines"));
        assertFalse(clicked("Emissary Carlton", "dwarven_mines"));
        assertFalse(clicked("Emissary Braum", "crystal_hollows"));
        assertTrue(clicked("Emissary Carlton", "garden"), "a visitor");
        assertTrue(clicked("King Yolkar", "crystal_hollows"), "wants a Goblin Egg");
        assertTrue(clicked("Queen Mismyla", "dwarven_mines"), "in person");
        talk.rang(1_000);
        assertFalse(talk.hears("Queen Mismyla", "✆ Hello?", false, "hub", 2_000), "called for commissions");
    }

    @Test
    void afterAMenuTheRestStaysInChatUntilTheNextClick() {
        talk.clicked(() -> List.of("Kat"), true, 0);
        assertTrue(hears("Kat", "Hello!", 100));
        talk.over();
        assertFalse(hears("Kat", "I will take good care of it.", 1_000));
        talk.clicked(() -> List.of("Kat"), true, 2_000);
        assertTrue(hears("Kat", "Hello again!", 2_100));
    }

    @Test
    void anotherServerForgets() {
        talk.clicked(() -> List.of(DON), true, 0);
        assertTrue(hears(DON, "FEED ME", 10));
        talk.reset();
        assertFalse(hears(DON, "FEED ME", 20));
    }
}
