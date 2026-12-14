package io.github.maltenn.skyblockultimate.domain.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.profile.ProfileState;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarPatterns;
import io.github.maltenn.skyblockultimate.domain.tab.TabPatterns;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PatternCatalogTest {
    private static final TextPattern COINS = TextPattern.of("test.coins", "Coins: (?<n>\\d+)", "Coins: 5");

    @Test
    void anOverrideReplacesTheExpressionAndAnInvalidOneIsRejected() {
        PatternCatalog catalog = new PatternCatalog();
        catalog.add(COINS, Confidence.UNVERIFIED, "test");
        assertSame(COINS, catalog.get(COINS));

        Map<Id, String> rejected = catalog.setRemote(Map.of(Id.of("test.coins"), PatternOverride.of("Coins?: (?<n>\\d+)")), key -> false);
        assertTrue(rejected.isEmpty());
        assertTrue(catalog.get(COINS).compiled().matcher("Coin: 7").matches());

        rejected = catalog.setRemote(Map.of(Id.of("test.coins"), PatternOverride.of("Coins: (?<other>\\d+)")), key -> false);
        assertEquals(1, rejected.size(), "named groups must stay the same");
        assertSame(COINS, catalog.get(COINS));

        rejected = catalog.setRemote(Map.of(Id.of("test.coins"), PatternOverride.of("Gold: (?<n>\\d+)")), key -> false);
        assertEquals(1, rejected.size(), "without new examples the override must match the declared ones");
        assertSame(COINS, catalog.get(COINS));

        rejected = catalog.setRemote(Map.of(Id.of("test.coins"),
                new PatternOverride("Gold: (?<n>\\d+)", List.of("Gold: 12"))), key -> false);
        assertTrue(rejected.isEmpty(), "new wording ships with its own examples");
        assertTrue(catalog.compiled(COINS).matcher("Gold: 12").matches());
    }

    @Test
    void aPatternTheKillSwitchTurnedOffMatchesNothing() {
        PatternCatalog catalog = new PatternCatalog();
        catalog.add(COINS, Confidence.UNVERIFIED, "test");
        catalog.setRemote(Map.of(), key -> key.value().startsWith("test."));
        assertTrue(catalog.isDisabled(COINS.key()));
        assertTrue(!catalog.compiled(COINS).matcher("Coins: 5").matches());
        catalog.setRemote(Map.of(), key -> false);
        assertTrue(catalog.compiled(COINS).matcher("Coins: 5").matches());
    }

    @Test
    void anOverrideThatArrivedFirstAppliesWhenThePatternIsAdded() {
        PatternCatalog catalog = new PatternCatalog();
        catalog.setRemote(Map.of(Id.of("test.coins"), PatternOverride.of("Coins?: (?<n>\\d+)")), key -> false);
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
