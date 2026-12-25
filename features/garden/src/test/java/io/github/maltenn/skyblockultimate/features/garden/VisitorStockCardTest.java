package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.VisitorStockBook.*;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class VisitorStockCardTest {
    private final Row flour = new Row("Fine Flour", 28, 12, "", "Duke", 3200);
    private final Row wheat = new Row("Wheat", 3, 2, VisitorStockCard.NO_SACKS, "", -1);
    private final Visitor visitor = new Visitor("Sam", List.of(flour, wheat), false, false);

    @Test void panelLimitsRowsAndShowsOneHint() {
        assertEquals(Element.EMPTY, VisitorStockCard.panel(null, 1));
        assertEquals(Ui.card(Ui.header("What you have", Ui.chip("Missing 17", Tone.DANGER)), List.of(
                Ui.row("Fine Flour", "12/28", Tone.DANGER), Ui.hint("Shared with Duke"))),
                VisitorStockCard.panel(visitor, 1));
        var ready = new Visitor("Duke", List.of(new Row("Wheat", 3, 4, "", "", 0)), false, false);
        assertEquals(Ui.card(Ui.header("What you have", Ui.chip("Ready", Tone.SUCCESS)),
                List.of(Ui.row("Wheat", "4/3", Tone.SUCCESS))), VisitorStockCard.panel(ready, 1));
        assertEquals(Ui.card(Ui.header("What you have", Ui.chip("Missing 1", Tone.DANGER)),
                List.of(Ui.row("Wheat", "2/3", Tone.WARNING), Ui.hint(VisitorStockCard.NO_SACKS))),
                VisitorStockCard.panel(new Visitor("Sam", List.of(wheat), false, false), 1));
    }

    @Test void craftChipsAndNoZeroOrUnknownTotals() {
        var now = flour.planned(new io.github.maltenn.skyblockultimate.api.item.RecipePlan(
                Map.of("recipe", 16L), Map.of(), Map.of(), 3200, 0));
        var later = flour.planned(new io.github.maltenn.skyblockultimate.api.item.RecipePlan(
                Map.of("recipe", 16L), Map.of("WHEAT", 2L), Map.of(), -1, 20));
        var ready = VisitorStockCard.panel(new Visitor("Sam", List.of(now), false, false), 1).toString();
        assertTrue(ready.contains(Ui.chip("You can craft it", Tone.SUCCESS).toString()));
        assertTrue(ready.contains("Craft saves"));
        assertFalse(VisitorStockCard.panel(new Visitor("Sam", List.of(now), false, false), 1, false)
                .toString().contains("saves"));
        var partial = VisitorStockCard.panel(new Visitor("Sam", List.of(later), false, false), 1).toString();
        assertTrue(partial.contains(Ui.chip("Craft 16 after buying 2", Tone.ACCENT).toString()));
        assertFalse(partial.contains("saves"));
        var result = new Result(Map.of(), List.of(wheat), List.of(), 0, List.of(), false, Map.of("Wheat", 2L));
        var hud = VisitorStockCard.hud(result, 2, true).toString();
        assertFalse(hud.contains("Total"));
        assertTrue(hud.contains("Buy for crafting"));
    }

    @Test void partialTotalAndTruncation() {
        var result = new Result(Map.of("Sam", visitor), visitor.rows(), List.of(), 1, List.of(), false);
        String hud = VisitorStockCard.hud(result, 1, true).toString();
        for (String label : List.of("0 of 2 ready", "×16", "+1 more", "Total", "~3", "1 visitor not opened yet", VisitorStockCard.NO_SACKS))
            assertTrue(hud.contains(label), label);
        assertFalse(hud.contains("Wheat"));
        assertNotEquals(Element.EMPTY, VisitorStockCard.preview());
    }
}
