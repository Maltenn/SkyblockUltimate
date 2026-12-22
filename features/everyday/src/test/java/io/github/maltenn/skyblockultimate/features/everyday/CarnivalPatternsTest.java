package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.everyday.CarnivalPatterns.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import org.junit.jupiter.api.Test;

class CarnivalPatternsTest {
    @Test void examplesAndNearMisses() {
        assertEquals(24, ALL.size());
        for (var pattern : ALL) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
                if (pattern.key().value().startsWith("chat.")) reject(pattern, "Party > A: " + example);
            }
        }
        reject(AREA, "⏣ Village");
        reject(GAME, "Fruit Digging Goals", "Play 3 games of Fruit Digging.");
        reject(TOKENS, "Carnival Tokens:", "Your Tokens: 129");
        reject(SCORE, "Score:", "Dungeon Score: 300");
        reject(FRUITS, "Fruits: 2");
        reject(STREAK, "Streak: 5");
        reject(ACCURACY, "Accuracy: 81");
        reject(KILLS, "Kills:", "Zealot Kills: 8");
        reject(TIME_LEFT, "Time Left:", "Time: 20s");
        reject(FRUIT_START, "Party > A: [NPC] Carnival Pirateman: Good luck, matey!");
        reject(SHOOTOUT_START, "[NPC] Carnival Cowboy: Good luck, matey!");
        reject(END, "Fruit Digging", "Zombie Shootout game complete", "         Zombie Shootout");
        reject(GAME_COMPLETE, "Zombie Shootout");
        reject(FRUIT_TREASURE, "TREASURE! There is a Durian nearby");
        reject(FRUIT_NONE, "MINES! There are no fruits nearby!");
        reject(FRUIT_MINES, "MINES! There is 1 bomb nearby.");
        reject(FRUIT, "[Lv1] Zombie", "Pomegranate (+)");
        reject(TICKETS_CLAIMED, "You claimed Jacob's Ticket x25!", "    Carnival Ticket x21");
        reject(TICKETS_ALREADY, "Party > [NPC] Carnival Leader: You've already claimed your Carnival Tickets for today, but I'm happy to answer any questions you might have.");
        reject(GOALS, "Carnival Perks", "Souvenir Shop");
        reject(GOAL_LORE, "Play 3 games");
        reject(GOAL_DONE, "INCOMPLETE", "COMPLETE!");
        reject(GOAL, "Play 3 games of Fruit Digging", "[MVP+] A: Play 3 games of Fruit Digging.");
        reject(GOALS_COMPLETE, "Party > CARNIVAL GOALS COMPLETE");
        assertEquals(30, GOAL.examples().size());
        assertEquals(13, GOAL_LORE.examples().size());
    }

    private static void reject(TextPattern pattern, String... lines) {
        for (var line : lines) assertFalse(pattern.compiled().matcher(line).matches(), line);
    }
}
