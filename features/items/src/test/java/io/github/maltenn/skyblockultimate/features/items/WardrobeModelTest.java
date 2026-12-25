package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.WardrobeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.WornLooks;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import java.util.*;
import org.junit.jupiter.api.Test;

/** The set on the player's model in the comparison card. */
class WardrobeModelTest extends WardrobeSession {
    private record Seen(int slot, String id) implements WornPiece.Look {}

    private void looks() {
        game.services().setWornLooks(new WornLooks() {
            @Override public boolean available() { return true; }
            @Override public Optional<WornPiece.Look> menuSlot(int slot, String id) { return Optional.of(new Seen(slot, id)); }
        });
    }

    private static Optional<Element.WornSet> worn(Element element) {
        return switch (element) {
            case Element.WornSet set -> Optional.of(set);
            case Element.Box box -> worn(box.child());
            case Element.Flex flex -> worn(flex.child());
            case Element.Flow flow -> flow.children().stream().flatMap(c -> worn(c).stream()).findFirst();
            default -> Optional.empty();
        };
    }

    private Element card(int number, boolean shift) {
        var menu = page(1, 3);
        return feature.hover(menu, menu.item(number - 1).orElseThrow(), shift);
    }

    @Test void theHoveredSetIsWornAsItWasSent() {
        looks();
        var first = page(1, 3);
        open(first);
        feature.panel(contents(first));
        var pieces = worn(card(5, false)).orElseThrow().pieces();
        assertEquals(List.of("GEAR_5_0", "GEAR_5_1", "GEAR_5_2", "GEAR_5_3"), pieces.stream().map(WornPiece::itemId).toList());
        assertEquals(Optional.of(new Seen(13, "GEAR_5_1")), pieces.get(1).look());
        assertFalse(card(5, false).toString().contains("text=?"));
        assertEquals(card(5, false), card(5, false), "an unchanged set must not be prepared again");
    }

    /** On a page turn the frames until the next tick have the old menu with an empty or already new chest. */
    @Test void aPageTurnKeepsTheLooksAndPricesOfThePageBefore() {
        looks();
        game.prices().npc("GEAR_5_1", 100);
        var first = page(1, 3);
        open(first);
        feature.panel(contents(first));
        var before = card(5, false);
        assertTrue(before.toString().contains("100"), before.toString());
        game.services().setWornLooks(new WornLooks() {
            @Override public boolean available() { return true; }
        });
        for (var early : List.of(List.<io.github.maltenn.skyblockultimate.api.item.SkyblockItem>of(), contents(page(2, 3)).items())) {
            var panel = feature.panel(new io.github.maltenn.skyblockultimate.api.item.MenuContents(Optional.of(first), early));
            assertTrue(panel.toString().contains("Armor sets"), "the list stays");
            assertEquals(before, card(5, false));
        }
    }

    @Test void theStarsOfALonePieceAreNotItsName() {
        for (String stars : List.of("", " ✪✪✪✪✪", " ✪✪✪✪✪➎")) {
            var alone = List.of(WardrobeBook.Piece.EMPTY, piece("Ancient Necron's Chestplate" + stars),
                    WardrobeBook.Piece.EMPTY, WardrobeBook.Piece.EMPTY);
            assertEquals("Ancient Necron's", WardrobePanel.family(alone));
            assertTrue(WardrobePanel.hover(new WardrobeBook.StoredSet(1, 1, SetBook.State.READY, alone), Optional.empty(), false,
                    game.kernel().settings(), List.of()).toString().contains("text=Chestplate,"));
        }
    }

    @Test void iconsWithoutAModel() {
        var first = page(1, 3);
        open(first);
        feature.panel(contents(first));
        assertTrue(worn(card(5, false)).isEmpty());
        assertTrue(card(5, false).toString().contains("ItemIcon"));
        looks();
        game.kernel().settings().set(Wardrobe.MODEL, false);
        assertTrue(worn(card(5, false)).isEmpty());
        game.kernel().settings().set(Wardrobe.MODEL, true);
        assertTrue(worn(card(5, false)).isPresent());
    }

    @Test void rowsShowSetsOfOtherPagesAlsoAfterAWarp() {
        looks();
        game.kernel().settings().set(Wardrobe.PANEL_ROWS, 27L);
        game.kernel().settings().set(Wardrobe.VIEW, "all");
        var first = page(1, 3);
        open(first);
        feature.panel(contents(first));
        game.accept(new io.github.maltenn.skyblockultimate.domain.fact.Facts.MenuClosed(1));
        location("garden");
        location("hub");
        var second = page(2, 3);
        open(second);
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer());
        var theme = io.github.maltenn.skyblockultimate.core.ui.Themes.MODERN;
        var size = panels.update(contents(second), theme, layout);
        var cards = new LinkedHashSet<io.github.maltenn.skyblockultimate.api.item.PanelPart>();
        for (float y = 0; y < size.height(); y++) panels.partAt(size.width() / 2, y).ifPresent(cards::add);
        assertTrue(cards.getFirst().local().isPresent(), "the switch stands first");
        cards.removeFirst();
        assertEquals(18, cards.size());
        var shown = cards.getFirst();
        assertTrue(panels.card(shown, false, theme, layout).width() > 0);
        var pieces = worn(shown.card().orElseThrow().show(false)).orElseThrow().pieces();
        assertEquals(new WornPiece("GEAR_1_0", Optional.of(new Seen(0, "GEAR_1_0"))), pieces.getFirst());
        game.kernel().settings().set(Wardrobe.HOVER, false);
        panels.refresh();
        panels.update(contents(second), theme, layout);
        assertTrue(panels.partAt(size.width() / 2, size.height() / 2).isEmpty());
    }

    @Test void thisPageStandsSideBySideOnModels() {
        looks();
        var first = page(1, 3);
        open(first);
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer());
        var theme = io.github.maltenn.skyblockultimate.core.ui.Themes.MODERN;
        var size = panels.update(contents(first), theme, layout);
        assertTrue(size.width() <= 146 && size.height() <= 232, size.toString());
        var cards = new LinkedHashSet<io.github.maltenn.skyblockultimate.api.item.PanelPart>();
        for (float y = 0; y < size.height(); y++) {
            for (float x = 0; x < size.width(); x += 4) panels.partAt(x, y).ifPresent(cards::add);
        }
        var sets = cards.stream().filter(p -> p.card().isPresent()).toList();
        assertEquals(9, sets.size());
        assertEquals(List.of(4, 13, 22, 31, 40), sets.get(4).slots(), "the set's own column lights up");
        var toggle = cards.stream().flatMap(p -> p.local().stream()).findFirst().orElseThrow();
        toggle.run();
        assertEquals("all", game.kernel().settings().get(Wardrobe.VIEW));
        assertTrue(feature.panel(contents(first)).toString().contains("ItemIcon"));
        toggle.run();
        assertTrue(worn(feature.panel(contents(first))).isPresent());
        game.kernel().settings().set(Wardrobe.MODEL, false);
        assertTrue(worn(feature.panel(contents(first))).isEmpty(), "without the model only the list is left");
        assertFalse(feature.panel(contents(first)).toString().contains("text=Page"));
    }

    @Test void theSetsNameStandsOnceAndMixedPiecesKeepTheirs() {
        var pieces = List.of(piece("Hot Crimson Helmet ✪✪"), piece("Hot Crimson Chestplate"), WardrobeBook.Piece.EMPTY,
                piece("Hot Crimson Boots"));
        assertEquals("Hot Crimson", WardrobePanel.family(pieces));
        assertEquals("", WardrobePanel.family(List.of(piece("Crown of Avarice"), piece("Hot Crimson Boots"))));
        assertEquals("", WardrobePanel.family(List.of(WardrobeBook.Piece.EMPTY)));
        var settings = game.kernel().settings();
        var worn = Collections.nCopies(4, WornPiece.NONE);
        var same = WardrobePanel.hover(new WardrobeBook.StoredSet(1, 1, SetBook.State.READY, pieces), Optional.empty(), false,
                settings, worn).toString();
        assertTrue(same.contains("text=Hot Crimson,") && same.contains("text=Helmet,") && same.contains("text=Boots,"), same);
        var mixed = WardrobePanel.hover(new WardrobeBook.StoredSet(1, 1, SetBook.State.READY, List.of(piece("Crown of Avarice"),
                piece("Hot Crimson Boots"), WardrobeBook.Piece.EMPTY, WardrobeBook.Piece.EMPTY)), Optional.empty(), false,
                settings, worn).toString();
        assertTrue(mixed.contains("text=Crown of Avarice"), mixed);
    }

    private static WardrobeBook.Piece piece(String name) {
        return new WardrobeBook.Piece("ID", Optional.empty(), name, Optional.empty(), OptionalDouble.of(1_250_000), Map.of());
    }
}
