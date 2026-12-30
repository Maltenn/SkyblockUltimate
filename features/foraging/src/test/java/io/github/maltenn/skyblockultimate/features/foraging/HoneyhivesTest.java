package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import io.github.maltenn.skyblockultimate.api.ui.Element;

class HoneyhivesTest {
    private static final String LOOT = HivePatterns.LOOT.examples().getFirst();
    private static final String QUEEN = HivePatterns.QUEEN.examples().getFirst();
    private final List<Object> output = new ArrayList<>();
    private final List<Map<String, Object>> loot = new ArrayList<>(), ready = new ArrayList<>();
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private long now;
    private final FakeSurvey sight = new FakeSurvey();
    private Vec3 feet = new Vec3(0, 64, 0);

    @BeforeEach void start() { open(null); }

    private void open(String saved) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("foraging.honeyhive"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(Honeyhives.MARK, "both");
        if (saved != null) game.kernel().settings().loadJson(saved);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        game.services().setVisibleBlocks(sight);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("foraging_3");
        game.services().alerts().setOutput(new ClientOutput() {
            @Override public void notice(String text) { output.add(text); }
            @Override public void chat(String text) { output.add(text); }
            @Override public void sound(Alerts.Sound sound) { output.add(sound); }
        });
        game.services().triggers().listen(Id.of("foraging.honeyhive_looted"), loot::add);
        game.services().triggers().listen(Id.of("foraging.honeyhive_ready"), ready::add);
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(output::add));
        values.observe(Id.of("sbu.alert.title"), v -> v.ifPresent(output::add));
        profile(1);
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(entities)));
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Pear"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private SeenEntity nest(int x, String above) {
        return new SeenEntity(0, SeenEntity.BLOCK, Honeyhives.NEST, x, 64, 0, 1, 1, above, null);
    }

    private void click(int x) {
        game.kernel().events().post(new BlockUsed(Honeyhives.NEST, new Vec3(x, 64, 0), now));
    }

    private void collect(int x) {
        click(x);
        chat(LOOT);
    }

    private void advance(int minutes) {
        now += minutes * 60_000L;
        game.ticks(20);
    }

    @Test void rotatingPerkHintReplacesRefill() {
        read(nest(1, "minecraft:air"));
        collect(1);
        chat("New buff: Honeyhives refill 20% faster.");
        var label = values.publish(Lottery.BEE);
        values.publish(Lottery.BEE_STATE).set("active");
        var examples = LotteryPatterns.BEEKEEPER.examples();
        var expected = List.of("Beekeeper +20%", "Critters 20% faster", "2x Honeycomb", "25% second Critter");
        for (int i = 0; i < examples.size(); i++) {
            var roll = LotteryPatterns.parse(examples.get(i), 1);
            label.set(roll.text());
            game.ticks(20);
            String card = HiveCard.render(values).toString();
            assertTrue(card.contains(expected.get(i)), card);
            assertEquals(roll.kind().equals("refill"), card.contains("Beekeeper +20%"));
        }
        game.kernel().settings().set(Lottery.BEEKEEPER, false);
        game.ticks(20);
        assertFalse(HiveCard.render(values).toString().contains("second Critter"));
    }

    @Test void scanAndCard() {
        assertEquals(Element.EMPTY, HiveCard.render(values));
        assertEquals(Set.of(Honeyhives.NEST), game.session().mobs().watchedBlocks());
        read(nest(1, "minecraft:air"), nest(4, "minecraft:air"), nest(7, Honeyhives.FENCE));
        assertEquals(2L, values.get(Honeyhives.KNOWN).orElseThrow());
        assertEquals(2L, values.get(Honeyhives.UNKNOWN).orElseThrow());
        assertEquals("ok", values.get(Honeyhives.SCAN).orElseThrow());
        assertTrue(marks().isEmpty());
        collect(4);
        assertEquals("click", loot.getFirst().get("matched"));
        assertEquals(4, loot.getFirst().get("x"));
        assertTrue(marks().contains(new Shape.Outline(Box.block(4, 64, 0), 0xFFAAAAAA, false, false)));
        assertTrue(marks().stream().anyMatch(s -> s instanceof Shape.Label l && !l.throughWalls() && l.text().equals("60m")));
        assertEquals(0L, values.get(Honeyhives.READY).orElseThrow());
        assertEquals(3600L, values.get(Honeyhives.NEXT).orElseThrow());
        String card = HiveCard.render(values).toString();
        for (String part : List.of("Honeyhives", "0/2 ready", "Next", "All ready", "Looted 1")) {
            assertTrue(card.contains(part), part);
        }
    }

    @Test void limitedScanNeedsLoot() {
        read(nest(3, null));
        assertEquals(0L, values.get(Honeyhives.KNOWN).orElseThrow());
        assertEquals("scan_limited", values.get(Honeyhives.SCAN).orElseThrow());
        chat(LOOT);
        assertEquals("scan", loot.getFirst().get("matched"));
        chat(LOOT);
        assertEquals("nearest", loot.getLast().get("matched"));
        feet = new Vec3(100, 64, 0);
        chat(LOOT);
        assertEquals("none", loot.getLast().get("matched"));
        assertEquals(-1, loot.getLast().get("x"));
        assertEquals(3L, values.get(Honeyhives.LOOTED).orElseThrow());
    }

    @Test void readyOnce() {
        collect(2);
        advance(60);
        assertEquals(1L, values.get(Honeyhives.READY).orElseThrow());
        assertTrue(values.get(Honeyhives.NEXT).isEmpty());
        assertTrue(marks().contains(new Shape.Outline(Box.block(2, 64, 0), 0xFF55FF55, false, false)));
        assertTrue(marks().stream().anyMatch(s -> s instanceof Shape.Label l && l.throughWalls() && l.text().equals("Ready")));
        assertTrue(marks().stream().anyMatch(Shape.Beam.class::isInstance));
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS);
        game.kernel().settings().set(Honeyhives.LABELS, false);
        game.ticks(20);
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS, "Ready");
        assertTrue(HiveCard.render(values).toString().contains("Nearest"));
        game.ticks(20);
        assertEquals(1, ready.size());
        assertEquals(List.of("Honeyhive ready · 1", Alerts.Sound.PING), output);
    }

    @Test void allReadyAndPersistentThrottle() {
        collect(2);
        collect(5);
        advance(60);
        assertTrue(output.contains("Honeyhives ready"));
        assertEquals(1, marks().stream().filter(Shape.Beam.class::isInstance).count());
        collect(5);
        game.ticks(60);
        game.services().flush();
        healthy();
        output.clear();
        open(game.kernel().settings().toJson());
        assertEquals(2L, values.get(Honeyhives.KNOWN).orElseThrow());
        assertTrue(output.isEmpty());
        int before = ready.size();
        now += 60_000;
        collect(2);
        chat(QUEEN);
        assertTrue(ready.size() > before);
        assertFalse(output.contains(Alerts.Sound.PING));
    }

    @Test void emptyClickAndReset() {
        collect(2);
        advance(30);
        click(2);
        now += 3000;
        game.ticks(60);
        assertEquals(1L, values.get(Honeyhives.LOOTED).orElseThrow());
        now = 3_000_000;
        collect(2);
        assertEquals(3000L, values.get(Honeyhives.REFILL).orElseThrow());
        game.kernel().settings().set(Honeyhives.REFILL_MINUTES, 90L);
        assertEquals(5400L, values.get(Honeyhives.REFILL).orElseThrow());
    }

    @Test void instantRefillSkipsNextInterval() {
        collect(2);
        chat(QUEEN);
        assertEquals(1L, values.get(Honeyhives.READY).orElseThrow());
        assertTrue(output.contains("Queen Bee · honeyhive full again"));
        assertEquals(1L, values.get(Honeyhives.QUEENS).orElseThrow());
        advance(10);
        collect(2);
        advance(5);
        click(2);
        game.ticks(60);
        assertEquals(3600L, values.get(Honeyhives.REFILL).orElseThrow());
    }

    @Test void buffRotationAndProfile() {
        chat(HivePatterns.BUFF.examples().getFirst());
        collect(2);
        assertEquals(2880L, values.get(Honeyhives.NEXT).orElseThrow());
        profile(2);
        assertEquals(0L, values.get(Honeyhives.KNOWN).orElseThrow());
        assertTrue(marks().isEmpty());
        profile(1);
        assertEquals(1L, values.get(Honeyhives.KNOWN).orElseThrow());
        assertTrue(values.get(Honeyhives.FAST).orElseThrow());
        chat(HivePatterns.DAY.examples().getFirst());
        assertFalse(values.get(Honeyhives.FAST).orElseThrow());
        assertEquals(2880L, values.get(Honeyhives.NEXT).orElseThrow());
    }

    @Test void elsewhereOffByDefault() {
        collect(2);
        collect(5);
        location("hub");
        advance(60);
        assertTrue(output.isEmpty());
        assertTrue(marks().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        assertEquals("off_island", values.get(Honeyhives.SCAN).orElseThrow());
        assertEquals(Element.EMPTY, HiveCard.render(values));
    }

    @Test void elsewhereOnlyWhenCompleteAndOutsideQuietAreas() {
        game.kernel().settings().set(Honeyhives.REMIND_ELSEWHERE, true);
        collect(2);
        advance(10);
        collect(5);
        location("hub");
        advance(50);
        assertTrue(output.isEmpty());
        advance(10);
        assertEquals(List.of("[SBU] Honeyhives ready in Torrhus Canyon (/warp torrhus)"), output);
        assertTrue(values.get(Honeyhives.NEAREST).isEmpty());
        assertNotEquals(Element.EMPTY, HiveCard.render(values));
        location("torrhus_canyon");
        collect(2);
        location("dungeon");
        advance(60);
        assertEquals(1, output.size());
        assertTrue(marks().isEmpty());
    }

    @Test void separateReadyTransitionsDespiteThrottle() {
        collect(2);
        advance(1);
        collect(5);
        advance(59);
        assertEquals(false, ready.getFirst().get("all"));
        advance(1);
        assertEquals(true, ready.getLast().get("all"));
        assertEquals(2, ready.size());
        assertEquals(List.of("Honeyhive ready · 1", Alerts.Sound.PING), output);
    }

    @Test void unknownMarkersAndMissingAboveService() {
        game.kernel().settings().set(Honeyhives.SHOW_UNKNOWN, true);
        game.kernel().settings().set(Honeyhives.WAITING_COLOR, "123abc");
        read(nest(3, "minecraft:air"), nest(6, Honeyhives.FENCE));
        assertEquals(2, marks().size());
        assertTrue(marks().contains(new Shape.Outline(Box.block(3, 64, 0), 0xFF123ABC, false, false)));
        assertTrue(marks().stream().anyMatch(s -> s instanceof Shape.Label l && !l.throughWalls() && l.text().equals("Not checked")));
        game.session().mobs().blockAboveAvailable(false);
        read(nest(9, "minecraft:air"));
        assertEquals(1L, values.get(Honeyhives.KNOWN).orElseThrow());
        assertEquals("scan_limited", values.get(Honeyhives.SCAN).orElseThrow());
    }

    private void look(int honey, int... xs) {
        sight.see(Honeyhives.NEST, "minecraft:air", honey,
                Arrays.stream(xs).mapToObj(x -> new Vec3(x, 64, 0)).toArray(Vec3[]::new));
        now += 1000;
        game.ticks(20);
    }

    @Test void fullHivesInSightAreReadyWithoutNews() {
        look(5, 40, 70);
        assertEquals(2L, values.get(Honeyhives.READY).orElseThrow());
        assertEquals(40.0, values.get(Honeyhives.NEAREST).orElseThrow());
        assertTrue(marks().contains(new Shape.Outline(Box.block(40, 64, 0), 0xFF55FF55, false, false)));
        assertTrue(output.isEmpty());
        assertTrue(ready.isEmpty());
        sight.see(Honeyhives.NEST, Honeyhives.FENCE, 5, new Vec3(90, 64, 0));
        game.ticks(20);
        assertEquals(2L, values.get(Honeyhives.KNOWN).orElseThrow());
        // Out of sight and unloaded, but still full as far as anyone saw.
        sight.sighted = List.of();
        advance(1);
        assertEquals(2L, values.get(Honeyhives.READY).orElseThrow());
        location("hub");
        assertEquals(0, sight.open);
    }

    @Test void liveStateCorrectsTheTimer() {
        collect(2);
        // Still the block from before the loot.
        sight.age = 60;
        look(5, 2);
        assertEquals(0L, values.get(Honeyhives.READY).orElseThrow());
        sight.age = 0;
        now += 40 * 60_000L;
        look(5, 2);
        assertEquals(1L, values.get(Honeyhives.READY).orElseThrow());
        assertEquals(2402L, values.get(Honeyhives.REFILL).orElseThrow());
        assertEquals(List.of("Honeyhive ready · 1", Alerts.Sound.PING), output);
        collect(2);
        now += 30 * 60_000L;
        look(3, 2);
        assertEquals(0L, values.get(Honeyhives.READY).orElseThrow());
        assertEquals(601L, values.get(Honeyhives.NEXT).orElseThrow());
    }

    @Test void emptyInSightOutlastsTheEstimate() {
        collect(2);
        now += 60 * 60_000L;
        look(2, 2);
        assertEquals(0L, values.get(Honeyhives.READY).orElseThrow());
        assertEquals(60L, values.get(Honeyhives.NEXT).orElseThrow());
        assertEquals(3661L, values.get(Honeyhives.REFILL).orElseThrow());
        assertTrue(output.isEmpty());
        // Too long ago to say anything about now.
        sight.age = 1200;
        advance(5);
        assertEquals(1L, values.get(Honeyhives.READY).orElseThrow());
    }

    @Test void emptiedWithoutALootLine() {
        look(5, 2);
        look(0, 2);
        assertEquals(0L, values.get(Honeyhives.READY).orElseThrow());
        assertEquals(3600L, values.get(Honeyhives.NEXT).orElseThrow());
        look(5, 2);
        assertEquals(3600L, values.get(Honeyhives.REFILL).orElseThrow());
        game.kernel().settings().set(Honeyhives.SHOW_UNKNOWN, true);
        look(0, 2, 6);
        assertTrue(marks().stream().noneMatch(s -> s instanceof Shape.Label l && l.text().equals("Empty")),
                "a hive that never showed honey may always say zero");
        look(1, 6);
        assertTrue(marks().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Empty")));
    }

    private SeenEntity text(int x, String words) {
        return new SeenEntity(90 + x, SeenEntity.NAME_TAG, words, x + .5, 63.2, .5, .5, 2);
    }

    private long next() { return values.get(Honeyhives.NEXT).orElse(-1L); }

    private long full() { return values.get(Honeyhives.READY).orElseThrow(); }

    /** Some hives keep a honey level of zero whatever they hold (#1454). */
    @Test void aHiveThatAlwaysShowsZeroFollowsItsTimer() {
        read(nest(2, "minecraft:air"));
        collect(2);
        now += 61 * 60_000L;
        look(0, 2);
        assertEquals(1L, full(), "zero is no proof that it is still empty");
        assertEquals(3600L, values.get(Honeyhives.REFILL).orElseThrow(), "and teaches nothing about the refill time");
        assertEquals(List.of("Honeyhive ready · 1", Alerts.Sound.PING), output);
    }

    @Test void theTextOverAHiveWins() {
        String profile = "00000000-0000-0000-0000-000000000001";
        read(nest(2, "minecraft:air"), nest(8, "minecraft:air"));
        collect(2);
        // The text of the loot before is still there for a moment.
        read(nest(2, "minecraft:air"), text(2, "Click to loot!"));
        assertEquals(0L, full());
        now += 5000;
        read(nest(2, "minecraft:air"), text(2, "Refill in: 23m 10s"), text(30, "Refill in: 5s"));
        assertEquals(1390L, next());
        now += 60_000;
        game.warp("mini2", "foraging_3", "Apple", profile);
        read();
        assertEquals(1330L, next(), "kept through a warp");
        look(0, 2);
        assertEquals(1330L, next() + 1);
        read(nest(2, "minecraft:air"), text(2, "Click to loot!"));
        look(0, 2);
        assertEquals(1L, full());
        assertEquals(1, ready.size());
        // Its block showed honey before, and still the text is right.
        look(5, 2);
        read(nest(2, "minecraft:air"), text(2, "Click to loot!"));
        look(0, 2);
        assertEquals(1L, full());
        now += 60 * 60_000;
        collect(2);
        assertEquals(0L, full());
        assertEquals(3600L, next(), "a new loot starts the timer again");
    }

    @Test void aTextReadInPassingIsNoNews() {
        read(nest(2, "minecraft:air"), text(2, "Refill in: 45s"));
        assertEquals(45L, next());
        advance(2);
        read(nest(2, "minecraft:air"), text(2, "Click to loot!"));
        assertEquals(1L, full());
        assertTrue(output.isEmpty() && ready.isEmpty(), "nobody looted a hive yet");
        assertTrue(guide().isEmpty());
        // A text with no hive under it, such as over a chest.
        read(text(40, "Click to loot!"));
        assertEquals(1L, values.get(Honeyhives.KNOWN).orElseThrow());
    }

    private static final Vec3 PLACE = HuntPlaces.of("honeyhive").getFirst();

    private SeenEntity nest(Vec3 at) {
        return new SeenEntity(0, SeenEntity.BLOCK, Honeyhives.NEST, at.x(), at.y(), at.z(), 1, 1, "minecraft:air", null);
    }

    private void loot(Vec3 at) {
        game.kernel().events().post(new BlockUsed(Honeyhives.NEST, at, now));
        chat(LOOT);
    }

    private Optional<Vec3> guide() {
        return marks().stream().filter(s -> s instanceof Shape.Label l && l.text().equals("Honeyhive?"))
                .map(s -> ((Shape.Label) s).position().add(-.5, -1.5, -.5)).findFirst();
    }

    @Test void listedPlacesAreQuietAndCountForNothing() {
        feet = PLACE.add(30, 0, 0);
        read();
        advance(120);
        assertTrue(marks().isEmpty());
        assertEquals(Element.EMPTY, HiveCard.render(values));
        for (var key : List.of(Honeyhives.KNOWN, Honeyhives.READY, Honeyhives.UNKNOWN, Honeyhives.ALL)) {
            assertEquals(0L, values.get(key).orElseThrow());
        }
        assertTrue(values.get(Honeyhives.NEAREST).isEmpty() && values.get(Honeyhives.NEXT).isEmpty());
        assertTrue(output.isEmpty() && ready.isEmpty());
        game.kernel().settings().set(Honeyhives.SHOW_UNKNOWN, true);
        game.kernel().settings().set(Honeyhives.MARK, "name");
        game.ticks(20);
        assertTrue(marks().contains(new Shape.Outline(Box.block((int) PLACE.x(), (int) PLACE.y(), (int) PLACE.z()), 0xFFAAAAAA, false, false)));
        assertTrue(marks().stream().noneMatch(s -> s instanceof Shape.Label l && (l.throughWalls() || !l.text().equals("Not checked"))));
        assertEquals(Element.EMPTY, HiveCard.render(values));
    }

    @Test void aLootLeadsToTheOtherPlacesAndReadyStaysOwn() {
        feet = PLACE;
        var hive = PLACE.add(4, 2, 3);
        read(nest(hive));
        assertTrue(guide().isEmpty());
        loot(hive);
        var second = guide().orElseThrow();
        assertTrue(second.distanceTo(PLACE) > HivePlaces.SAME, "the nest replaced the place beside it");
        assertTrue(HiveCard.render(values).toString().contains("Look at"));
        assertEquals(1L, values.get(Honeyhives.KNOWN).orElseThrow());
        assertEquals(0L, values.get(Honeyhives.UNKNOWN).orElseThrow());
        // Nothing there: on to the next one, also after a warp.
        feet = second;
        for (int i = 0; i < 9; i++) read();
        assertEquals(second, guide().orElseThrow());
        read();
        var third = guide().orElseThrow();
        assertNotEquals(second, third);
        String profile = "00000000-0000-0000-0000-000000000001";
        game.warp("mini2", "foraging_3", "Apple", profile);
        read();
        assertEquals(third, guide().orElseThrow());
        advance(31);
        assertTrue(guide().isEmpty(), "rests after the round");
        advance(29);
        assertEquals(1L, values.get(Honeyhives.READY).orElseThrow());
        assertEquals(true, ready.getLast().get("all"), "every hive with evidence");
        game.services().flush();
        healthy();
        open(game.kernel().settings().toJson());
        assertEquals(1L, values.get(Honeyhives.KNOWN).orElseThrow());
    }

    @Test void everyListedPlaceInVain() {
        feet = PLACE;
        loot(PLACE.add(1, 0, 0));
        int stops = 0;
        for (var next = guide(); next.isPresent(); next = guide()) {
            assertTrue(++stops <= 7);
            feet = next.get();
            for (int i = 0; i < 10; i++) read();
        }
        assertEquals(7, stops);
        assertFalse(HiveCard.render(values).toString().contains("Look at"));
    }

    @Test void customRateAndOtherPerks() {
        var buffs = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.beekeeper_buff"), buffs::add);
        chat("New buff: Honeyhives refill 25% faster.");
        collect(2);
        chat(HivePatterns.BUFF.examples().get(1));
        assertEquals(false, buffs.getLast().get("refill_fast"));
        assertEquals(2700L, values.get(Honeyhives.NEXT).orElseThrow());
        assertEquals(3600L, values.get(Honeyhives.REFILL).orElseThrow());
    }

    @Test void yesterdaysPerkDoesNotSpeedUpTodaysHives() {
        chat(HivePatterns.BUFF.examples().getFirst());
        assertTrue(values.get(Honeyhives.FAST).orElseThrow());
        // Logged out for an hour, which is three SkyBlock days: nobody said what the perk is now.
        now += 3_600_000;
        location("hub");
        location("foraging_3");
        assertFalse(values.get(Honeyhives.FAST).orElseThrow());
        collect(2);
        assertEquals(false, loot.getLast().get("fast"));
        assertEquals(3600L, values.get(Honeyhives.NEXT).orElseThrow());
        chat(HivePatterns.BUFF.examples().getFirst());
        assertTrue(values.get(Honeyhives.FAST).orElseThrow());
    }
}
