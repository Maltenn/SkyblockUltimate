package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Test;

class AttributeReadTest {
    static final List<Integer> TICKS = List.of(16874, 16899, 16909, 16918, 16927, 16937,
            16945, 16954, 16963, 16972, 16981, 16990);
    private static final Recording RECORDING = Recording.read(
            Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));
    private final AttributeRead reader = new AttributeRead(TextPattern::compiled);

    static Menu replay(ReplayHarness game, int tick) {
        RECORDING.facts().stream().filter(f -> f.tick() == tick).forEach(f -> game.accept(f.fact()));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    @Test void livePages() {
        var game = new ReplayHarness();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        Map<String, AttributeEntry> entries = new HashMap<>();
        for (int tick : TICKS) {
            var menu = replay(game, tick);
            var p = reader.page(menu).orElseThrow();
            assertEquals(TICKS.indexOf(tick) + 1, p.page());
            assertEquals(12, p.pages());
            assertEquals(AttributeRead.Advanced.ON, p.advanced());
            assertFalse(p.filtered());
            assertEquals(new AttributeRead.Total(317, 325), p.found().orElseThrow());
            assertEquals(new AttributeRead.Total(314, 325), p.maxed().orElseThrow());
            assertEquals(new AttributeRead.Total(3154, 3250), p.xp().orElseThrow());
            assertEquals(0, p.skipped());
            for (var e : p.entries()) {
                assertNull(entries.put(e.name(), e), e.name());
                if (!e.syphonable() || e.maxed()) continue;
                // Prove the recorded line independently of the level-table fallback.
                var line = menu.item(e.slot()).orElseThrow().lore().stream()
                        .map(s -> AttributePatterns.TO_MAX.compiled().matcher(s))
                        .filter(java.util.regex.Matcher::matches).findFirst().orElseThrow();
                assertEquals(e.toMax(), Integer.parseInt(line.group("count")));
            }
        }
        assertEquals(326, entries.size());
        var all = entries.values().stream().filter(AttributeEntry::syphonable).toList();
        assertEquals(325, all.size());
        assertEquals(317, all.stream().filter(e -> e.level() > 0).count());
        assertEquals(314, all.stream().filter(AttributeEntry::maxed).count());
        assertEquals(8, all.stream().filter(e -> e.level() == 0).count());
        assertEquals(3154, all.stream().mapToInt(AttributeEntry::level).sum());
        assertEquals(10, all.stream().map(e -> e.category().orElseThrow()).distinct().count());
        var reptile = entries.get("Reptiloid");
        assertFalse(reptile.syphonable());
        assertEquals("Chameleon", reptile.shard());
        assertEquals("SHARD_CHAMELEON", reptile.id());
        assertEquals("SHARD_SEA_ARCHER", entries.get("Creature Fisher").id());
        var nature = entries.get("Nature Elemental");
        assertEquals(10, nature.level());
        assertEquals("Grove", nature.shard());
        assertEquals("SHARD_GROVE", nature.id());
        assertEquals(1, nature.number());
        assertEquals(ShardLevels.Rarity.COMMON, nature.rarity().orElseThrow());
        assertEquals("Global", nature.category().orElseThrow());
        assertTrue(nature.enabled().orElseThrow());
        check(entries.get("Cookie Eater"), 6, 1, 27);
        check(entries.get("Almighty Echo"), 5, 2, 17);
        check(entries.get("Echo of Elemental"), 3, 2, 21);
        check(entries.get("Fiesta Fortune"), 0, 1, 64);
        check(entries.get("Mythic Rabbit Luck"), 0, 1, 48);
        check(entries.get("Pickaxe Cooldown"), 0, 1, 32);
        for (String name : List.of("Egg Finder", "Queenly Echo", "Treasure Fisher", "Groovy Radar", "Fragment Extract"))
            check(entries.get(name), 0, 1, 24);
        var filtered = reader.page(replay(game, 17127)).orElseThrow();
        assertTrue(filtered.filtered());
        assertEquals(1, filtered.page());
        assertEquals(3, filtered.pages());
    }

    private void check(AttributeEntry e, int level, int need, int max) {
        assertEquals(level, e.level());
        assertEquals(need, e.need());
        assertEquals(max, e.toMax());
        assertEquals(max, ShardLevels.toMax(e.rarity().orElseThrow(), level, need).orElseThrow());
    }

    private MenuItem item(int slot, String name, String... lines) {
        return new MenuItem(slot, "dye", Optional.empty(), 1, name, List.of(lines));
    }

    private AttributeRead.Page page(String mode) {
        String source = "Source: Grove Shard (C1)";
        return reader.page(new Menu("", "Attribute Menu", Optional.empty(), 54, List.of(
                item(1, "Advanced Mode", mode), item(3, "Odd X", "Other", "Mining", source, "Rarity: RARE",
                        "Attribute Level: 3", "Enabled: No", "Syphon 2 shards to level up!", "Syphon 9 more to max!"),
                item(9, "Unknown", source), item(17, "Attribute Menu", "Attributes Found: 5/4", source),
                item(6, "Filter", "▶ None"), item(11, "Search", "Query: hey"),
                item(52, "Alpha V", source, "Syphon 1 shard to unlock!"),
                item(53, "Beta V", source, "Enabled: Yes"), item(54, "Outside X", source)))).orElseThrow();
    }

    @Test void readByContent() {
        var page = page("Toggled: OFF");
        assertEquals(AttributeRead.Advanced.OFF, page.advanced());
        assertEquals(AttributeRead.Advanced.LOCKED, page("Advanced Mode unlocked at 30").advanced());
        assertEquals(1, page.pages());
        assertTrue(page.filtered());
        assertTrue(page.found().isEmpty());
        assertEquals(1, page.skipped());
        assertEquals(3, page.entries().size());
        var e = page.entries().getFirst();
        assertEquals("Odd X", e.name());
        assertEquals(3, e.level());
        assertFalse(e.enabled().orElseThrow());
        assertTrue(e.rarity().isEmpty());
        assertTrue(e.category().isEmpty());
        assertEquals(9, e.toMax());
        assertEquals("Alpha V", page.entries().get(1).name());
        assertEquals(0, page.entries().get(1).level());
        assertEquals("Beta", page.entries().getLast().name());
        assertEquals(5, page.entries().getLast().level());
    }
}
