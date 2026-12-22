package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class CarnivalGoalsTest {
    @Test void distinguishScoreItemsAndReset() {
        var goals = new CarnivalGoals();
        goals.year(301);
        for (var game : CarnivalGame.values()) {
            var item = new MenuItem(1,game.item,Optional.empty(),1,"",
                    List.of("Reach 3,000 score in a single game","COMPLETE"));
            assertTrue(goals.menu(new Menu("unknown","Carnival Goals",Optional.empty(),54,List.of(item))));
            assertTrue(goals.done.contains(CarnivalGoals.Goal.valueOf(game.name()+"_SCORE")));
            assertEquals(game.ordinal()+1,goals.done.size());
        }
        goals.year(302);
        assertTrue(goals.done.isEmpty());
        assertFalse(goals.read);
        var item = new MenuItem(1,"minecraft:paper",Optional.empty(),1,"",
                List.of("Reach 3,000 score in a single game","of Catch a Fish.","COMPLETE"));
        goals.menu(new Menu("unknown","Carnival Goals",Optional.empty(),54,List.of(item)));
        assertTrue(goals.done.contains(CarnivalGoals.Goal.FISH_SCORE));
        assertEquals(CarnivalGoals.Goal.FRUIT_DRAGON,goals.complete("Dig up a Dragonfruit."));
        assertNull(goals.complete("Dig up a Dragonfruit."));
    }

    @Test void menuReopensAGoalThatIsNoLongerComplete() {
        var goals = new CarnivalGoals();
        goals.year(301);
        var done = new MenuItem(1,"minecraft:paper",Optional.empty(),1,"",
                List.of("Dig up a Dragonfruit.","COMPLETE"));
        var open = new MenuItem(1,"minecraft:paper",Optional.empty(),1,"",
                List.of("Dig up a Dragonfruit."));
        goals.menu(new Menu("unknown","Carnival Goals",Optional.empty(),54,List.of(done)));
        assertTrue(goals.done.contains(CarnivalGoals.Goal.FRUIT_DRAGON));
        goals.menu(new Menu("unknown","Carnival Goals",Optional.empty(),54,List.of(open)));
        assertFalse(goals.done.contains(CarnivalGoals.Goal.FRUIT_DRAGON));
        assertEquals(CarnivalGoals.Goal.FRUIT_DRAGON,goals.complete("Dig up a Dragonfruit."));
    }
}
