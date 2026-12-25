package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What the Kuudra, Crimson and Bestiary features keep between two updates must follow every change. */
class KeptReadingsTest {
    private static final Vec3 PLAYER = new Vec3(0, 78, 0);

    private static Optional<BestiaryPage> page(BestiaryPage.Reader reader, String title, long now, MenuItem... items) {
        return reader.read(new Menu("unknown", title, Optional.empty(), 54, List.of(items)), now);
    }

    @Test
    void bestiaryItemsAreReadAgainWhenAnythingChanged() {
        var reader = new BestiaryPage.Reader();
        var bat = BestiaryPageTest.item(10, "Bat V", "Kills: 20", "Overall Progress: 50%", "20/40");
        Family first = page(reader, "Bestiary ➜ End", 1, bat).orElseThrow().families().getFirst();
        Family again = page(reader, "Bestiary ➜ End", 5, bat).orElseThrow().families().getFirst();
        assertEquals(5, again.readAt());
        assertEquals(first.readAt(5), again);
        var more = BestiaryPageTest.item(10, "Bat V", "Kills: 21", "Overall Progress: 52%", "21/40");
        assertEquals(21, page(reader, "Bestiary ➜ End", 6, more).orElseThrow().families().getFirst().kills());
        assertEquals("Hub", page(reader, "Bestiary ➜ Hub", 7, more).orElseThrow().families().getFirst().area());
        // The same item in another slot, on a page of one mob.
        var single = page(reader, "Fishing ➜ Bat", 8, BestiaryPageTest.item(4, "Bat V", more.lore().toArray(String[]::new)),
                BestiaryPageTest.item(12, "[Lv40] Bat", "Kills: 10")).orElseThrow();
        assertEquals("", single.families().getFirst().area());
        assertEquals(Map.of(4, "bat"), single.slots());
        try {
            TextPattern.applyRemote(Map.of(BestiaryPatterns.KILLS.key(),
                    new PatternOverride("Slain: (?<kills>\\d+)", List.of("Slain: 4"))), ignored -> false);
            var slain = BestiaryPageTest.item(10, "Bat V", "Kills: 21", "Slain: 33");
            assertEquals(33, page(reader, "Bestiary ➜ End", 9, slain).orElseThrow().families().getFirst().kills());
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
        var slain = BestiaryPageTest.item(10, "Bat V", "Kills: 21", "Slain: 33");
        assertEquals(21, page(reader, "Bestiary ➜ End", 10, slain).orElseThrow().families().getFirst().kills());
    }

    @Test
    void bestiarySavesNewsAtOnceAndTheTimeAloneOncePerHour(@TempDir Path folder) {
        var store = ReplayHarness.withServices(folder, () -> Instant.EPOCH).services().trackers();
        var memory = new BestiaryMemory(store.tracker(Id.of("bestiary")));
        var bat = BestiaryPageTest.page("Bestiary ➜ End", BestiaryPageTest.item(5, "Bat V", "Kills: 20",
                "Overall Progress: 50%", "20/40")).orElseThrow().families().getFirst();
        memory.merge(bat, true);
        assertEquals(1000, memory.merge(bat.readAt(1000), true).readAt());
        assertEquals(1000, memory.get("bat").readAt());
        assertEquals(1, saved(store.tracker(Id.of("bestiary"))).readAt());
        long later = 1 + BestiaryMemory.SAVED_WITHIN;
        memory.merge(bat.readAt(later), true);
        assertEquals(later, saved(store.tracker(Id.of("bestiary"))).readAt());
        var more = BestiaryPageTest.page("Bestiary ➜ End", BestiaryPageTest.item(5, "Bat V", "Kills: 21",
                "Overall Progress: 52%", "21/40")).orElseThrow().families().getFirst().readAt(later + 1);
        memory.merge(more, true);
        assertEquals(more, saved(store.tracker(Id.of("bestiary"))));
    }

    private static Family saved(io.github.maltenn.skyblockultimate.api.track.Tracker tracker) {
        return BestiaryMemory.decode("bat", tracker.label("family.bat").orElseThrow());
    }

    @Test
    void theFirstFewRankAsTheWholeListDoes() {
        var random = new Random(4);
        var all = new ArrayList<Family>();
        for (int i = 0; i < 150; i++) {
            long kills = random.nextInt(-1, 40);
            all.add(new Family("mob_" + i, "Mob " + random.nextInt(60), "", OptionalInt.of(1), kills, true,
                    random.nextInt(5) == 0 ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(40 + random.nextInt(9)),
                    random.nextInt(5) == 0 ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(90 + random.nextInt(9)),
                    OptionalInt.empty(), java.util.OptionalLong.empty(), random.nextInt(9) == 0, random.nextInt(6) == 0, i));
        }
        var rates = Map.of("mob_3", 10d, "mob_70", 20d);
        for (String order : List.of("next", "max", "share", "time")) {
            for (boolean hide : new boolean[]{true, false}) {
                Comparator<Family> metric = switch (order) {
                    case "max" -> Comparator.comparingLong(f -> f.leftToMax().orElse(Long.MAX_VALUE));
                    case "share" -> Comparator.comparingDouble(f -> -f.nextShare().orElse(-1));
                    case "time" -> Comparator.comparingDouble(f -> rates.containsKey(f.key()) && f.leftToNext().isPresent()
                            ? f.leftToNext().getAsLong() / rates.get(f.key()) : Double.POSITIVE_INFINITY);
                    default -> Comparator.comparingLong(f -> f.leftToNext().orElse(Long.MAX_VALUE));
                };
                var expected = all.stream().filter(f -> !f.complete() && !(hide && f.locked()))
                        .sorted(Comparator.comparing(Family::locked).thenComparing(metric).thenComparing(Family::name)).toList();
                assertEquals(expected, BestiaryRank.sorted(all, order, rates, hide), order);
                for (int limit : new int[]{0, 1, 5, 10}) {
                    assertEquals(expected.subList(0, limit), BestiaryRank.first(limit, all, order, rates, hide), order);
                }
                if (order.equals("next") && hide) {
                    assertEquals(expected.stream().filter(f -> f.leftToNext().isPresent()).findFirst().orElseThrow(),
                            BestiaryRank.closest(all));
                }
            }
        }
        assertNull(BestiaryRank.closest(List.of()));
    }

    @Test
    void tagsAreReadOnceUntilAPatternChanges() {
        int[] reads = {0};
        var memo = new TagMemo<>(text -> text + ++reads[0]);
        var first = Pattern.compile("a");
        memo.begin(first, null);
        assertEquals("x1", memo.get("x"));
        memo.begin(first, null);
        assertEquals("x1", memo.get("x"));
        memo.begin(Pattern.compile("a"), null);
        assertEquals("x2", memo.get("x"));
        for (int i = 0; i < TagMemo.LIMIT; i++) memo.get("tag " + i);
        memo.begin(first, null);
        memo.begin(first, null);
        assertEquals("x" + (TagMemo.LIMIT + 3), memo.get("x"));
    }

    private static NameTag supply(boolean filled, double x) {
        return new NameTag(1, filled ? "✓ SUPPLIES RECEIVED ✓" : "Place a supply chest here!", new Vec3(x, 79, 0));
    }

    private static BlockSeen crate(double x) {
        return new BlockSeen("minecraft:chest", new Vec3(x, 78, 0), BlockSeen.Holder.CARRIED, OptionalInt.of(7));
    }

    @Test
    void theSupplySnapshotFollowsCratesAndSpots() {
        var run = new SupplyRun(new SupplyRun.Arena());
        var now = Instant.EPOCH;
        run.elle("The supplies fell into the lava!");
        run.scan(List.of(), List.of(supply(false, 20)), PLAYER, now);
        var state = run.snapshot();
        assertEquals(List.of(new Vec3(20, 79, 0)), state.open());
        run.scan(List.of(), List.of(supply(false, 20)), PLAYER, now);
        assertSame(state, run.snapshot());
        run.scan(List.of(), List.of(supply(true, 20)), PLAYER, now);
        assertTrue(run.snapshot().open().isEmpty());
        run.scan(List.of(crate(10)), List.of(supply(false, 20)), PLAYER, now);
        assertEquals(1, run.snapshot().open().size());
        assertEquals(List.of(new Vec3(10, 78, 0)), run.snapshot().piles());
        run.scan(List.of(crate(11)), List.of(), PLAYER, now);
        assertEquals(List.of(new Vec3(11, 78, 0)), run.snapshot().piles());
        run.picked(now);
        assertTrue(run.snapshot().carrying());
        run.recovered("Me", 2, 6, "Me");
        assertFalse(run.snapshot().carrying());
        assertEquals(2, run.snapshot().delivered());
        run.scan(List.of(), List.of(), PLAYER.add(90, 0, 0), now);
        assertTrue(run.snapshot().piles().isEmpty());
        run.scan(List.of(), List.of(new NameTag(3, "SNEAK + PUNCH", PLAYER)), PLAYER, now);
        assertEquals(PLAYER, run.snapshot().ballista().orElseThrow());
    }

    @Test
    void theSpotBookSaysWhenItsTextMayDiffer() {
        var book = new SpotBook();
        assertTrue(book.takeChanged());
        String text = book.encode();
        var random = new Random(8);
        for (int i = 0; i < 400; i++) {
            switch (random.nextInt(8)) {
                case 0 -> book.learn(List.of(supply(random.nextBoolean(), random.nextInt(6) * 10)));
                case 1 -> book.visit(new Vec3(random.nextInt(4) * 30, 79, 0));
                case 2 -> book.newRun();
                default -> { }
            }
            String next = book.encode();
            boolean changed = book.takeChanged();
            assertTrue(changed || next.equals(text), "step " + i);
            text = next;
        }
        assertFalse(book.takeChanged());
        book.learn(List.of(supply(false, 300)));
        book.takeChanged();
        book.learn(List.of(supply(false, 300)));
        assertFalse(book.takeChanged());
    }

    @Test
    void theQuestCardKeepsNoOldRows() {
        var kept = new FactionQuestCard();
        var book = new FactionQuestBook();
        book.faction = KeyFaction.MAGE;
        for (int step = 0; step < 60; step++) {
            book.reputation.put(KeyFaction.MAGE, 900L + step * 10);
            switch (step) {
                case 5 -> book.tab(List.of(" ✖ Digested Mushrooms x20", " ✖ Rescue Mission", " ✖ Kill Kuudra Basic Tier",
                        " ✖ Bladesoul"), ignored -> { });
                case 10 -> book.kill(CrimsonBoss.BLADESOUL);
                case 15 -> book.finish(KeyTier.BASIC);
                case 50 -> book.completed("Rescue");
                case 55 -> book.board("Rescue", List.of("COMPLETE"));
                default -> { }
            }
            int progress = step;
            if (step > 15) book.quests.computeIfPresent("Digested Mushrooms", (name, q) -> q.advance(progress / 3, 20));
            boolean stock = step % 7 != 0;
            assertEquals(FactionQuestCard.render(book, step % 2 == 0, step % 11 != 0, false, stock),
                    kept.draw(book, step % 2 == 0, step % 11 != 0, false, stock), "step " + step);
        }
    }

    @Test
    void coinsReadAsBefore() {
        for (double value : new double[]{0, 1, 999, 1_000, 1_001, 1_010, 1_100, 9_999, 10_001, 154_340, 999_990, 999_991,
                999_999, 1_000_000, 1_000_001, 1_050_000, 1_500_000, 2_999_999, 12_345_678, 1_234_567_890d, 12.5, 1234.5}) {
            int scale = value >= 1_000_000 ? 6 : value >= 1_000 ? 3 : 0;
            assertEquals(BigDecimal.valueOf(value).movePointLeft(scale).setScale(2, RoundingMode.CEILING)
                    .stripTrailingZeros().toPlainString() + (scale == 6 ? "M" : scale == 3 ? "k" : ""),
                    KeyCard.compact(value));
        }
    }

    @Test
    void aWrongColorIsTheUsualOne() {
        var key = KuudraSpots.COLOR_AIM;
        assertEquals(0xFF55FFFF, ColorCode.of("ff55FFFF", key));
        assertEquals(0xFF55FFFF, ColorCode.of("55FFFF", key));
        for (String bad : List.of("", "GG55FFFF", "#F55FFFF", "FF55FFFF0")) {
            assertEquals(0xE0FFCB62, ColorCode.of(bad, key));
        }
    }
}
