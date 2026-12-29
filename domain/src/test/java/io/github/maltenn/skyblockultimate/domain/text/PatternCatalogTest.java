package io.github.maltenn.skyblockultimate.domain.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.menu.MenuTypes;
import io.github.maltenn.skyblockultimate.domain.profile.ProfileState;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarPatterns;
import io.github.maltenn.skyblockultimate.domain.tab.TabPatterns;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class PatternCatalogTest {
    @TestFactory
    Stream<DynamicTest> sharedReaderExamples() throws IOException {
        Map<String, List<String>> examples = new HashMap<>();
        try (var input = getClass().getResourceAsStream("/reader-examples.tsv")) {
            for (String line : new String(input.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                String[] row = line.split("\t", 2);
                examples.computeIfAbsent(row[0], ignored -> new ArrayList<>()).add(row[1]);
            }
        }
        var kernel = new Kernel(List.of(), (owner, stage, error) -> { throw new AssertionError(error); });
        var session = new GameSession(kernel, new ChatDispatcher(kernel.clientThread(), kernel.features()));
        var catalog = session.patterns();
        for (String key : examples.keySet()) {
            assertTrue(catalog.contains(Id.of(key)), key);
        }
        return catalog.entries().stream().map(entry -> DynamicTest.dynamicTest(entry.declared().key().value(), () -> {
            var pattern = entry.declared();
            switch (entry.confidence()) {
                case UNVERIFIED -> assertEquals("no reference", entry.source());
                // "live recording": seen in a recording of our own that is not one of the scrubbed test recordings.
                case OBSERVED -> assertTrue(entry.source().matches("live recording 20[0-9-]{8}([_,].+)?|(SkyHanni|Skyblocker|SBO|Odin|Skysoft|Feesh|feesh|Coleweight|SkyblockTweaks|Foraging Planner) .+[.](kt|java|js).*|Catharsis .+[.]json"), entry.source());
                case VERIFIED -> assertTrue(entry.source().contains("live recording"));
            }
            var cases = new ArrayList<>(pattern.examples());
            cases.addAll(examples.getOrDefault(pattern.key().value(), List.of()));
            for (String example : cases) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
            }
        }));
    }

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

    @Test
    void aMatchFollowsCorrectionsAndTheKillSwitch() {
        PatternCatalog catalog = new PatternCatalog();
        catalog.add(COINS, Confidence.UNVERIFIED, "test");
        assertEquals("5", catalog.match(COINS, "Coins: 5").group("n"));
        assertEquals("70", catalog.match(COINS, "Coins: 70").group("n"));
        assertEquals(null, catalog.match(COINS, "Coin: 7"));
        catalog.setRemote(Map.of(COINS.key(), PatternOverride.of("Coins?: (?<n>\\d+)")), key -> false);
        assertEquals("7", catalog.match(COINS, "Coin: 7").group("n"));
        catalog.setRemote(Map.of(), COINS.key()::equals);
        assertEquals(null, catalog.match(COINS, "Coins: 5"));
        catalog.setRemote(Map.of(), key -> false);
        assertEquals("5", catalog.match(COINS, "Coins: 5").group("n"));
    }
}
