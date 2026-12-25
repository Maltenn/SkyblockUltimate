package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DianaHistoryCardTest {
    private final Map<String, String> data = new HashMap<>();

    private DianaHistoryCard card() {
        var archive = new DianaArchive.Reader(k -> Optional.ofNullable(data.get(k)),
                k -> k.equals("t418.all") ? 9 : 0, id -> OptionalDouble.empty(), false)
                .read(DianaArchiveTest.NOW, false, 0);
        return new DianaHistoryCard(archive, archive.events().getFirst(), "profit", 20, Valuation.MARKET);
    }

    private static List<Element> body(Element rendered) {
        return ((Element.Flow) ((Element.Box) rendered).child()).children();
    }

    @Test
    void foldedAndExpanded() {
        var card = DianaHistoryCard.preview();
        var rows = body(card.render(false));
        assertEquals(2, rows.size());
        assertTrue(rows.getFirst().toString().contains("Now"));
        assertEquals(card.chart(), rows.getLast());
        String text = card.render(true).toString();
        assertTrue(text.contains("Per hour"));
        assertTrue(text.contains("avg "));
        assertFalse(text.contains("Average"));
        assertTrue(text.contains("7h 2m"));
        assertTrue(text.contains("1,204"));
        assertFalse(text.contains("Manticore"));
    }

    @Test
    void onlyCreatures() {
        String text = card().render(true).toString();
        assertTrue(text.contains("Mobs dug up"));
        for (String hidden : List.of("Per hour", "Today", "Back then", "Average", "Burrows", "Time played",
                "Sphinx", "King Minos", "Minos Inquisitor", "Manticore", "No price known", "nothing"))
            assertFalse(text.contains(hidden), hidden);
    }

    @Test
    void singleBurrowRowAndNamedMissingPrice() {
        var one = new DianaArchive.Reader(k -> k.equals("t421.loot")
                ? Optional.of("v1,1,10,0,59999,+ANCIENT_CLAW,2") : Optional.empty(),
                k -> 0, id -> OptionalDouble.empty(), false)
                .read(DianaArchiveTest.NOW, false, 0);
        var card = new DianaHistoryCard(one, one.events().getFirst(), "rate", 12, Valuation.NPC);
        assertTrue(body(card.render(false)).getLast().toString().contains("Burrows"));
        String details = card.render(true).toString();
        assertTrue(details.contains("Ancient Claw (shared)"));
        assertTrue(details.contains("No price known"));
        assertTrue(details.contains("10 NPC"));
        assertFalse(details.contains("Per hour"));
    }

    @Test
    void chartWindowAndGap() {
        for (int i = 0; i < 23; i++) {
            if (i != 3) data.put("t" + (421 - i) + ".loot", "v1,1," + (10 + i) + ",0,600000");
        }
        var chart = card().chart();
        var bars = chart.children();
        assertEquals(20, bars.size());
        assertInstanceOf(Element.Spacer.class, bars.get(16));
        assertEquals(Tone.ACCENT.color(), ((Element.Bar) bars.getLast()).fill());
        double width = bars.stream().mapToDouble(e -> e instanceof Element.Bar b ? b.width()
                : ((Element.Spacer) e).width()).sum() + 19 * chart.gap();
        assertEquals(160, width);
        assertEquals(28, ((Element.Bar) bars.getFirst()).height());
        var archive = card().archive();
        var oldest = new DianaHistoryCard(archive, archive.events().getLast(), "profit", 20, Valuation.MARKET);
        assertEquals(Tone.ACCENT.color(), ((Element.Bar) oldest.chart().children().getFirst()).fill());
    }

    @Test
    void historicalAverageDoesNotClaimOneValuationForMixedTerms() {
        data.put("t420.loot", "v1,1,50,0,60000");
        data.put("t419.loot", "v1,1,70,0,60000");
        data.put("t419.worth", "v1,30,npc,0");
        var archive = new DianaArchive(card().archive().events(), true, 0);
        var view = new DianaHistoryCard(archive, archive.events().getFirst(), "profit", 12, Valuation.MARKET);
        String details = view.render(true).toString();
        assertTrue(details.contains("40 mixed"));
        assertFalse(details.contains("%"));
        assertEquals(Tone.SUCCESS.color(), ((Element.Bar) card().chart().children().get(1)).fill());
    }

    @Test
    void differentValuations() {
        data.put("t420.loot", "v1,1,50,0,60000");
        data.put("t420.worth", "v1,25,npc,0");
        String details = card().render(true).toString();
        assertTrue(details.contains("25 NPC"));
        assertTrue(details.contains("today 50"));
        assertFalse(details.contains("%"));
        data.put("t420.worth", "v1,25,market,0");
        assertTrue(card().render(true).toString().contains("%"));
    }
}
