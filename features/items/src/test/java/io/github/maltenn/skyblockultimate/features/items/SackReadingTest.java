package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SackReadingTest {
    @Test
    void amountsTiersAndIdentity() {
        var menu = new Menu("unknown", "Mining Sack (1/2)", Optional.empty(), 54, List.of(
                new MenuItem(1, "coal", Optional.of("COAL"), 1, "Coal", List.of("Stored: 20,160/20.1k")),
                new MenuItem(2, "gold", Optional.empty(), 1, "Gold", List.of("Stored: 0/40.3k")),
                new MenuItem(3, "ore", Optional.empty(), 1, "New Ore", List.of("Stored: 1,501/17.5k")),
                new MenuItem(4, "glass_pane", Optional.empty(), 1, "Filler", List.of("Stored: 12/72")),
                new MenuItem(5, "arrow", Optional.empty(), 1, "Next Page", List.of("Stored: 12/72"))));
        var reading = SackReading.read(menu, n -> n.equals("New Ore") ? Optional.empty() : Optional.of("GOLD"))
                .orElseThrow();
        assertEquals("mining_sack", reading.slug());
        assertEquals(1, reading.page());
        var lines = reading.lines();
        assertEquals(List.of("COAL", "GOLD", "name:new ore"), lines.stream().map(SackReading.Line::key).toList());
        assertEquals(List.of(20160L, 0L, 1501L), lines.stream().map(SackReading.Line::amount).toList());
        assertEquals(List.of(20160L, 40320L, 17500L), lines.stream().map(l -> l.capacity().orElseThrow()).toList());
        assertEquals(List.of(false, false, true), lines.stream().map(SackReading.Line::approx).toList());
    }

    @Test
    void gems() {
        var menu = new Menu("sack", "Gemstone Sack", Optional.empty(), 54, List.of(
                new MenuItem(1, "red", Optional.of("ICON"), 1, "Ruby Gemstones",
                        List.of("Rough: 1,234 (1.2k)", "Fine: 43", "Stored: 1,277/2.56M")),
                new MenuItem(2, "green", Optional.empty(), 1, "Jade Gemstone", List.of("Flawless: 1"))));
        var lines = SackReading.read(menu, n -> Optional.empty()).orElseThrow().lines();
        assertEquals(List.of("ROUGH_RUBY_GEM", "FINE_RUBY_GEM", "FLAWLESS_JADE_GEM"),
                lines.stream().map(SackReading.Line::key).toList());
        assertEquals(1234, lines.getFirst().amount());
        assertEquals(2560000, lines.getFirst().capacity().orElseThrow());
        assertTrue(lines.getLast().capacity().isEmpty());
    }

    @Test
    void roundedGemCounts() {
        // SkyHanni SackApi.kt gemstone.count.colorless also accepts k/M counts; they read as approximate.
        var menu = new Menu("sack", "Gemstone Sack", Optional.empty(), 54, List.of(
                new MenuItem(1, "red", Optional.of("ICON"), 1, "Ruby Gemstones", List.of(" Rough: 1.2k (1.2k)", " Fine: 35 (224,000)"))));
        var lines = SackReading.read(menu, n -> Optional.empty()).orElseThrow().lines();
        assertEquals(List.of(1200L, 35L), lines.stream().map(SackReading.Line::amount).toList());
        assertEquals(List.of(true, false), lines.stream().map(SackReading.Line::approx).toList());
    }
}
