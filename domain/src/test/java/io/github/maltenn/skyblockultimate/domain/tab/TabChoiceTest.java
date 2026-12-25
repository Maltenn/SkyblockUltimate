package io.github.maltenn.skyblockultimate.domain.tab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.tab.TabSheet.Block;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet.Group;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet.Part;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet.Plan;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TabChoiceTest {
    private static final Plan PLAN = new Plan(
            List.of(new Group(Part.PLAYERS, "Players", "6", List.of(1, 2))),
            List.of(new Block("Garden", "mini12AB"), new Block("Kiwi", "Level 246")),
            List.of(new Group(Part.HERE, TabSheet.HERE, "", List.of(9)),
                    new Group(Part.HERE, "Visitors", "5", List.of(27)),
                    new Group(Part.HERE, "Jacob's Contest", "", List.of(28)),
                    new Group(Part.YOU, "Skills", "", List.of(22)),
                    new Group(Part.SOON, "Election", "3d", List.of(30))));

    private static List<String> titles(Plan plan) {
        return plan.groups().stream().map(Group::title).toList();
    }

    @Test
    void withNothingChosenThePlanIsTheOneHypixelsListGave() {
        assertSame(PLAN, TabChoice.NONE.apply(PLAN));
        assertSame(PLAN, TabChoice.of("").apply(PLAN));
        assertSame(PLAN, TabChoice.of("  \n ").apply(PLAN));
        assertSame(TabChoice.NONE, TabChoice.of("hide\nnonsense row\norder"));
        assertTrue(TabChoice.NONE.isEmpty());
    }

    @Test
    void aSectionGoesByTheNameTheTabCardsUse() {
        assertEquals("area", TabChoice.key(PLAN.groups().get(0)));
        assertEquals("jacobs_contest", TabChoice.key(PLAN.groups().get(2)));
        assertEquals("players", TabChoice.key(PLAN.players().get(0)));
    }

    @Test
    void hiddenSectionsListsAndTheStripAreLeftOut() {
        var plan = TabChoice.of("hide skills jacobs_contest").apply(PLAN);
        assertEquals(List.of(TabSheet.HERE, "Visitors", "Election"), titles(plan));
        assertEquals(PLAN.players(), plan.players());
        assertEquals(PLAN.strip(), plan.strip());
        plan = TabChoice.of("hide players strip").apply(PLAN);
        assertEquals(List.of(), plan.players());
        assertEquals(List.of(), plan.strip());
        assertEquals(PLAN.groups(), plan.groups());
    }

    @Test
    void onlySectionsWithAWishTradePlaces() {
        var plan = TabChoice.of("order election visitors").apply(PLAN);
        assertEquals(List.of(TabSheet.HERE, "Election", "Jacob's Contest", "Skills", "Visitors"), titles(plan));
        // A section Hypixel does not send here changes nothing.
        plan = TabChoice.of("order pests election commissions visitors").apply(PLAN);
        assertEquals(List.of(TabSheet.HERE, "Election", "Jacob's Contest", "Skills", "Visitors"), titles(plan));
    }

    @Test
    void movingOneSectionKeepsThePlaceOfThoseThatAreElsewhere() {
        var choice = TabChoice.of("order pests election");
        var now = choice.arranged(PLAN.groups()).stream().map(TabChoice::key).toList();
        assertEquals(List.of("area", "visitors", "jacobs_contest", "skills", "election"), now);
        choice = choice.moved(now, "skills", -1);
        assertEquals(List.of("pests", "area", "visitors", "skills", "jacobs_contest", "election"), choice.order());
        assertEquals(List.of(TabSheet.HERE, "Visitors", "Skills", "Jacob's Contest", "Election"), titles(choice.apply(PLAN)));
        // The first and the last cannot go further.
        assertSame(choice, choice.moved(now, "area", -1));
        assertSame(choice, choice.moved(now, "election", 1));
        assertSame(choice, choice.moved(now, "commissions", 1));
    }

    @Test
    void aChoiceSurvivesSavingAndDamage() {
        var choice = TabChoice.NONE.shown("skills", false).shown("strip", false).moved(List.of("a", "b"), "b", -1);
        assertEquals("hide skills strip\norder b a", choice.save());
        assertEquals(choice, TabChoice.of(choice.save()));
        assertEquals(new TabChoice(Set.of("skills"), List.of("a")),
                TabChoice.of("hide skills Not-A-Key\norder a a ../x\nown 1 on text\n\u0000"));
        assertSame(choice, choice.shown("skills", false));
        assertEquals("order b a", choice.shown("skills", true).shown("strip", true).save());
    }
}
