package io.github.maltenn.skyblockultimate.domain.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.profile.ProfileState;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarPatterns;
import io.github.maltenn.skyblockultimate.domain.tab.TabPatterns;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PatternCatalogTest {
    private static final TextPattern COINS = TextPattern.of("test.coins", "Coins: (?<n>\\d+)", "Coins: 5");

    @Test
    void anOverrideReplacesTheExpressionAndAnInvalidOneIsRejected() {
        PatternCatalog catalog = new PatternCatalog();
        catalog.add(COINS, Confidence.UNVERIFIED, "test");
        assertSame(COINS, catalog.get(COINS));

        Map<Id, String> rejected = catalog.setOverrides(Map.of(Id.of("test.coins"), "Coins?: (?<n>\\d+)"));
        assertTrue(rejected.isEmpty());
        assertTrue(catalog.get(COINS).compiled().matcher("Coin: 7").matches());

        rejected = catalog.setOverrides(Map.of(Id.of("test.coins"), "Coins: (?<other>\\d+)"));
        assertEquals(1, rejected.size(), "named groups must stay the same");
        assertSame(COINS, catalog.get(COINS));

        rejected = catalog.setOverrides(Map.of(Id.of("test.coins"), "Gold: (?<n>\\d+)"));
        assertEquals(1, rejected.size(), "the override must still match the examples");
        assertSame(COINS, catalog.get(COINS));
    }

    @Test
    void anOverrideThatArrivedFirstAppliesWhenThePatternIsAdded() {
        PatternCatalog catalog = new PatternCatalog();
        catalog.setOverrides(Map.of(Id.of("test.coins"), "Coins?: (?<n>\\d+)"));
        catalog.add(COINS, Confidence.UNVERIFIED, "test");
        assertTrue(catalog.get(COINS).compiled().matcher("Coin: 7").matches());
    }

    @Test
    void keysAreUniqueAcrossAllBuiltInReaders() {
        PatternCatalog catalog = new PatternCatalog();
        SidebarPatterns.register(catalog);
        TabPatterns.register(catalog);
        MenuTypes.register(catalog);
        ProfileState.register(catalog);
        assertTrue(catalog.entries().size() > 50);
        assertThrows(IllegalArgumentException.class,
                () -> catalog.add(SidebarPatterns.PURSE, Confidence.UNVERIFIED, "twice"));
    }
}
