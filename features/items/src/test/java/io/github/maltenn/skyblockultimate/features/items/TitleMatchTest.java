package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TitleMatchTest {
    @Test
    void followsTheTitle() {
        var title = new TitleMatch(OrderPatterns.MENU);
        for (int i = 0; i < 2; i++) {
            assertTrue(title.test("Your Bazaar Orders"));
            assertTrue(title.test("Your Bazaar Orders"));
            assertFalse(title.test("Bazaar"));
            assertFalse(title.test("Bazaar"));
        }
    }

    @Test
    void followsTheExpressionInForceOnTheSameTitle() {
        var title = new TitleMatch(OrderPatterns.MENU);
        assertTrue(title.test("Your Bazaar Orders"));
        try {
            TextPattern.applyRemote(Map.of(), OrderPatterns.MENU.key()::equals);
            assertFalse(title.test("Your Bazaar Orders"));
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
        assertTrue(title.test("Your Bazaar Orders"));
    }

    @Test
    void anchoredTitlesIgnoreOuterSpaces() {
        var title = new TitleMatch(SlotLabelPatterns.CHOOSE_PET);
        assertTrue(title.anchored(" (1/3) Choose Pet "));
        assertFalse(title.anchored("(1/3) Pets"));
        assertTrue(title.anchored("Choose Pet"));
    }

    @Test
    void everyKindOfBazaarTitleKeepsItsView() {
        for (int i = 0; i < 2; i++) {
            for (String example : BazaarMenus.INSTANT.examples()) {
                var view = BazaarMenus.view(menu(example));
                assertEquals(BazaarMenus.Page.INSTANT, view.page());
                assertEquals(example.substring(0, example.indexOf(' ')), view.product().orElseThrow());
            }
            assertEquals(BazaarMenus.Page.ORDER_AMOUNT, BazaarMenus.view(menu("How many do you want?")).page());
            assertEquals(BazaarMenus.Page.ORDER_PRICE, BazaarMenus.view(menu("How much do you want to pay?")).page());
            assertEquals(BazaarMenus.Page.NONE, BazaarMenus.view(menu("Anvil")).page());
        }
    }

    private static io.github.maltenn.skyblockultimate.api.skyblock.Menu menu(String title) {
        return new io.github.maltenn.skyblockultimate.api.skyblock.Menu("unknown", title, java.util.Optional.empty(), 54,
                java.util.List.of());
    }
}
