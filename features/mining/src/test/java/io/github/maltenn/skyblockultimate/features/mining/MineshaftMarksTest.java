package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MineshaftMarks.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class MineshaftMarksTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("mining.mineshaft_marks.enabled", true);
    private static final ValueKey<String> ALERT = ValueKey.of("sbu.alert.line", String.class);
    private static final Vec3 LANDING = new Vec3(0, 80, 0);
    private static final SeenEntity TUNGSTEN = helmet(1, "MINERAL_HELMET", true);
    private static final SeenEntity LAPIS = helmet(2, "LAPIS_ARMOR_HELMET", true);
    private final List<Map<String, Object>> found = new ArrayList<>(), completed = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private Vec3 feet = LANDING;
    private PlayerPosition.Arrival arrival;
    private ReplayHarness game;
    private Values values;
    private long now;
    private final Set<Vec3> clear = new HashSet<>();
    private final Set<String> watches = new HashSet<>();
    private SoundHeard stopped;

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Arrival> arrival() { return Optional.ofNullable(arrival); }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
            @Override public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public boolean figureInSight(Vec3 at) { return clear.contains(at); }
        });
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public boolean quietAvailable() { return true; }
            @Override public io.github.maltenn.skyblockultimate.api.event.Subscription watch(Set<String> ids) {
                watches.addAll(ids);
                return () -> watches.removeAll(ids);
            }
            @Override public void quietCurrent(SoundHeard play) { stopped = play; }
        });
        game.services().triggers().listen(Id.of("mining.mineshaft_corpse_found"), found::add);
        game.services().triggers().listen(Id.of("mining.mineshaft_corpses_complete"), completed::add);
        values.observe(ALERT, line -> line.ifPresent(lines::add));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "mining_3", null));
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void shaft(String server) {
        game.accept(new Facts.Location("mini" + server, "SKYBLOCK", null, "mineshaft", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/22/26 m" + server))));
    }

    private void tab(String... rows) {
        var entries = new ArrayList<>(List.of("               Info", "Area: Glacite Mineshaft"));
        if (rows.length > 0) entries.add("Frozen Corpses:");
        entries.addAll(List.of(rows));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList()));
    }

    private static SeenEntity helmet(int id, String item, boolean sight) {
        return new SeenEntity(id, SeenEntity.WORN_ITEM, item, id, 80, 0, 1, 2, sight ? "sight" : null, 1L);
    }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(entities)));
    }

    private List<String> labels() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).map(Shape.Label::text).toList();
    }

    private void loot() {
        game.accept(new Facts.Chat(GameText.of("  TUNGSTEN CORPSE LOOT!"), false));
    }

    @Test
    void liveFindLootCompletionAndQuietRestore() {
        assertTrue(game.session().mobs().watchedWorn().isEmpty());
        assertTrue(values.get(FOUND).isEmpty());
        shaft("1A");
        read(TUNGSTEN);
        assertFalse(labels().contains("Tungsten corpse · needs a key"));
        read(TUNGSTEN);
        assertTrue(labels().contains("Tungsten corpse · needs a key"));
        assertEquals("Tungsten", values.get(NEXT).orElseThrow());
        assertEquals(1L, values.get(DISTANCE).orElseThrow());
        assertEquals(List.of(Map.of("type", "Tungsten", "x", 1L, "y", 81L, "z", 0L,
                "found", 1L, "total", 0L)), found);
        assertTrue(lines.isEmpty());
        assertTrue(game.alerts().isEmpty());
        loot();
        assertTrue(labels().contains("Tungsten · looted"));
        assertEquals(1L, values.get(LOOT_COUNT).orElseThrow());
        assertTrue(values.get(NEXT).isEmpty());
        tab(" Lapis: NOT LOOTED", " Tungsten: LOOTED");
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        assertEquals(1L, values.get(LEFT).orElseThrow());
        read(LAPIS);
        read(LAPIS);
        assertEquals(0L, values.get(LEFT).orElseThrow());
        assertEquals(List.of("All 2 corpses found · 1 to loot"), lines);
        assertEquals(List.of(Map.of("total", 2L, "unlooted", 1L)), completed);
        assertEquals(2, found.size());
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.session().mobs().watchedWorn().isEmpty());
        for (var key : List.of(FOUND, LOOT_COUNT, TOTAL, LEFT, NEXT, DISTANCE, EXIT_DISTANCE, CONFIRMED)) {
            assertTrue(values.get(key).isEmpty());
        }
        game.kernel().settings().set(ENABLED, true);
        game.kernel().features().refresh();
        assertTrue(labels().containsAll(List.of("Tungsten · looted", "Lapis corpse")));
        read(TUNGSTEN, LAPIS);
        read(TUNGSTEN, LAPIS);
        assertEquals(2, found.size());
        assertEquals(1, completed.size());
        assertEquals(1, lines.size());
        shaft("2B");
        assertEquals(0L, values.get(FOUND).orElseThrow());
        assertTrue(values.get(TOTAL).isEmpty());
        tab(" Lapis: NOT LOOTED", " Tungsten: LOOTED");
        assertEquals(2L, values.get(LEFT).orElseThrow());
    }

    @Test
    void noSightNoDisclosureEvenWithTabAndLootDoesNotFireFind() {
        shaft("1A");
        game.kernel().settings().set(LADDER, false);
        var hidden = helmet(1, "MINERAL_HELMET", false);
        tab(" Tungsten: LOOTED", " Future: NOT LOOTED");
        read(hidden);
        read(hidden);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertEquals(2L, values.get(LEFT).orElseThrow());
        loot();
        assertTrue(labels().contains("Tungsten · looted"));
        assertTrue(found.isEmpty());
        game.kernel().settings().set(LOOTED, "show");
        assertTrue(labels().contains("Tungsten corpse · needs a key · looted"));
        game.kernel().settings().set(LOOTED, "hide");
        assertTrue(labels().isEmpty());
        tab();
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(LEFT).isEmpty());
    }

    @Test
    void missedChatAndNoZeroSuffix() {
        shaft("1A");
        tab(" Tungsten: NOT LOOTED", " Lapis: LOOTED");
        read(TUNGSTEN);
        read(TUNGSTEN);
        tab(" Tungsten: LOOTED", " Lapis: LOOTED");
        assertTrue(labels().contains("Tungsten · looted"));
        read(LAPIS);
        read(LAPIS);
        assertEquals(List.of("All 2 corpses found"), lines);
    }

    private ShaftState saved(String id) {
        return ShaftState.restore(game.kernel().settings().get(STATE), id).orElseThrow();
    }

    @Test
    void walkedSixBlocksAndTurnedBeforeLocationThenTeleported() {
        arrival = new PlayerPosition.Arrival(LANDING, new Look(90, 0));
        feet = LANDING.add(6, 0, 0);
        shaft("1A");
        assertEquals(6L, values.get(EXIT_DISTANCE).orElseThrow());
        var first = saved("m1A");
        assertEquals(LANDING, first.exit().position());
        assertEquals(new Vec3(-7, 65, -2), first.ladder().position());
        feet = LANDING.add(30, 0, 0);
        read();
        assertEquals(30L, values.get(EXIT_DISTANCE).orElseThrow());
        assertEquals(first, saved("m1A"));

        arrival = new PlayerPosition.Arrival(LANDING.add(20, 0, 0), new Look(-90, 0));
        shaft("2B");
        read();
        assertEquals(10L, values.get(EXIT_DISTANCE).orElseThrow());
        assertEquals(new Vec3(27, 65, 2), saved("m2B").ladder().position());
    }

    @Test
    void transferWithoutFreshArrivalFallsBackToCurrentFeetAndLook() {
        arrival = new PlayerPosition.Arrival(LANDING, new Look(90, 0));
        shaft("1A");
        feet = LANDING.add(12, 0, 0);
        shaft("2B");
        read();
        assertEquals(ShaftEntrance.exit(feet, 0), saved("m2B").exit());
    }

    @Test
    void savedEntranceBeatsReconnectArrivalEvenWhenSidebarIsLate() {
        var exit = ShaftEntrance.exit(LANDING, 180);
        var old = new ShaftState("m1A", exit, ShaftEntrance.ladderGuess(exit), List.of(), false);
        game.kernel().settings().set(STATE, old.encode());
        feet = LANDING.add(12, 0, 0);
        arrival = new PlayerPosition.Arrival(feet, new Look(90, 0));
        shaft("1A");
        read();
        assertEquals(12L, values.get(EXIT_DISTANCE).orElseThrow());
        assertEquals(old, saved("m1A"));
    }

    @Test
    void firstFeetLadderConfirmationAndServerReset() {
        shaft("1A");
        assertFalse(labels().contains("Exit"));
        feet = LANDING.add(10, 0, 0);
        read(new SeenEntity(0, SeenEntity.BLOCK, "minecraft:ladder", -2, 64, 7, 1, 1));
        assertEquals(10L, values.get(EXIT_DISTANCE).orElseThrow());
        assertTrue(labels().containsAll(List.of("Exit", "Ladder")));
        assertTrue(values.get(CONFIRMED).orElseThrow());
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        game.kernel().settings().set(ENABLED, true);
        game.kernel().features().refresh();
        read();
        assertEquals(10L, values.get(EXIT_DISTANCE).orElseThrow());
        assertTrue(labels().contains("Ladder"));
        feet = new Vec3(-2, 64, 7);
        read();
        assertTrue(labels().stream().noneMatch(l -> l.startsWith("Ladder")));
        shaft("2B");
        read();
        assertEquals(0L, values.get(EXIT_DISTANCE).orElseThrow());
        assertFalse(values.get(CONFIRMED).orElseThrow());
    }

    @Test
    void lateSidebarResumesSavedExitAndCompletedShaftSilently() {
        var old = ShaftEntrance.exit(LANDING, 0);
        var spot = new ShaftCorpses.Spot(CorpseType.TUNGSTEN, new Vec3(1, 80, 0));
        game.kernel().settings().set(STATE, new ShaftState("m1A", old, ShaftEntrance.ladderGuess(old),
                List.of(new ShaftCorpses.Saved(spot, true, true)), true).encode());
        feet = LANDING.add(15, 0, 0);
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "mineshaft", null));
        tab(" Tungsten: NOT LOOTED");
        read(TUNGSTEN);
        read(TUNGSTEN);
        shaft("1A");
        read(TUNGSTEN);
        read(TUNGSTEN);
        assertEquals(15L, values.get(EXIT_DISTANCE).orElseThrow());
        assertTrue(labels().contains("Tungsten · looted"));
        assertTrue(found.isEmpty());
        assertTrue(completed.isEmpty());
        assertTrue(lines.isEmpty());
    }

    @Test
    void markerSummaryAndLiveSettings() {
        shaft("1A");
        tab(" Lapis: NOT LOOTED", " Tungsten: NOT LOOTED");
        feet = LANDING.add(9, 0, 0);
        read(LAPIS);
        read(LAPIS);
        assertTrue(labels().contains("1 of 2 corpses not found"));
        game.kernel().settings().set(EXIT, false);
        assertFalse(labels().contains("Exit"));
        game.kernel().settings().set(MARK, "name");
        assertTrue(game.services().worldShapes().shapes().stream()
                .anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Lapis corpse") && !l.throughWalls()));
        game.kernel().settings().set(LINE, false);
        read(TUNGSTEN);
        read(TUNGSTEN);
        assertTrue(lines.isEmpty());
        assertEquals(1, completed.size());
    }

    @Test
    void neverUseALatePosition() {
        feet = null;
        shaft("1A");
        now = 5001;
        feet = LANDING;
        game.ticks(2);
        read();
        assertTrue(values.get(EXIT_DISTANCE).isEmpty());
        assertTrue(labels().isEmpty());
    }

    private void click(Vec3 at) {
        game.kernel().events().post(new EntityUsed(1, at, List.of(), now));
    }

    @Test
    void aClickFindsACorpseAtOnceAndGetsItsLoot() {
        shaft("1A");
        var near = new SeenEntity(1, SeenEntity.WORN_ITEM, "MINERAL_HELMET", 1, 80, 0, 1, 2, "sight", 1L);
        var other = new SeenEntity(3, SeenEntity.WORN_ITEM, "MINERAL_HELMET", 4, 80, 0, 1, 2, "sight", 1L);
        read(near, other);
        assertTrue(found.isEmpty());
        click(new Vec3(9, 80, 0));
        assertTrue(found.isEmpty(), "nothing stands there");
        click(new Vec3(4, 80, 0));
        assertEquals(1, found.size());
        assertEquals(4L, found.getFirst().get("x"));
        click(new Vec3(4, 80, 0));
        read(near, other);
        assertEquals(2, found.size(), "each corpse is found once");
        loot();
        assertEquals(1L, values.get(LOOT_COUNT).orElseThrow());
        assertEquals(1L, values.get(DISTANCE).orElseThrow(), "the clicked one is done, the nearer one is left");
        assertEquals("Tungsten", values.get(NEXT).orElseThrow());
    }

    @Test
    void aFoundCorpseIsOfferedToTheShareKeyInAPartyOnly() {
        shaft("1A");
        var shares = game.services().shareOffers();
        shares.setKey("G");
        game.accept(new Facts.PartyInfo(false, List.of()));
        read(TUNGSTEN);
        read(TUNGSTEN);
        assertTrue(shares.next().isEmpty(), "alone nobody reads it");
        game.accept(new Facts.PartyInfo(true, List.of()));
        assertEquals("x: 1, y: 81, z: 0 | (Tungsten Corpse)", shares.next().orElseThrow().text());
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(SHARE, false);
        assertTrue(shares.next().isEmpty());
    }

    private void layout(String server, String code) {
        game.accept(new Facts.Location("mini" + server, "SKYBLOCK", null, "mineshaft", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/22/26 m" + server + " " + code))));
    }

    private boolean muted(String id, double pitch, Vec3 at) {
        stopped = null;
        var play = new SoundHeard(id, (float) pitch, 1, at, false, now);
        game.kernel().events().post(play);
        return stopped == play;
    }

    /** The five places of Umber 1, one block below the corpse. */
    private static final Vec3 PLACE = new Vec3(-125.5, 20, -190.5);

    @Test
    void placesOfTheLayoutStayUntilLookedAtAndTheCorpseIsMarkedWhereItLies() {
        layout("1A", "UMBE_1");
        assertEquals(5L, values.get(PLACES_LEFT).orElseThrow());
        assertEquals(5, labels().stream().filter("Corpse?"::equals).count());
        feet = PLACE.add(5, 0, 0);
        clear.add(PLACE);
        for (int i = 0; i < CorpseHunt.LOOKS; i++) read();
        assertEquals(4L, values.get(PLACES_LEFT).orElseThrow(), "nobody lies there");
        // A stand off the middle of its block: the box is around the corpse, not around a rounded corner.
        var stand = new SeenEntity(7, SeenEntity.WORN_ITEM, "ARMOR_OF_YOG_HELMET", -163.5, 21, -180.5, .5, 1.975, "sight", 1L);
        read(stand);
        read(stand);
        assertEquals(3L, values.get(PLACES_LEFT).orElseThrow());
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s -> s instanceof Shape.Outline o
                && o.box().equals(Box.block(-164, 22, -181))));
        tab(" Umber: NOT LOOTED");
        assertFalse(labels().contains("Corpse?"), "all are found");
        tab(" Umber: NOT LOOTED", " Lapis: NOT LOOTED");
        assertEquals(4, labels().stream().filter("Corpse?"::equals).count(), "one more, and it can lie where nobody lay");
        game.kernel().settings().set(PLACES, false);
        assertFalse(labels().contains("Corpse?"));
    }

    @Test
    void theDingIsMutedAndStillPointsAtTheCorpse() {
        assertTrue(watches.isEmpty());
        layout("1A", "UMBE_1");
        for (int i = 0; i < 3; i++) {
            now += 600;
            feet = PLACE.add(10 - i, 0, 0);
            read();
            assertTrue(muted(NOTE, 2 - Math.pow((10 - i + .4) / 20, 2), feet));
        }
        assertTrue(labels().contains("Corpse here"));
        assertEquals(4, labels().stream().filter("Corpse?"::equals).count());
        assertEquals(8L, values.get(DING_DISTANCE).orElseThrow());
        assertFalse(muted(NOTE, 1.5, feet.add(20, 0, 0)), "somebody else's harp");
        assertFalse(muted("minecraft:block.note_block.pling", 1.5, feet));
        game.kernel().settings().set(DING, true);
        assertFalse(muted(NOTE, 1.84, feet));
        assertTrue(labels().contains("Corpse here"));
        now += 3000;
        read();
        assertFalse(labels().contains("Corpse here"));
        assertTrue(values.get(DING_DISTANCE).isEmpty());
    }

    @Test
    void aNewPlaceIsKeptForTheNextShaftOfThatKind() {
        layout("1A", "TOPA_2");
        assertEquals(0L, values.get(PLACES_LEFT).orElseThrow());
        read(TUNGSTEN);
        read(TUNGSTEN);
        assertEquals("TOPA_2,1,81,0", game.kernel().settings().get(LEARNED));
        layout("2B", "TOPA_2");
        assertEquals(1L, values.get(PLACES_LEFT).orElseThrow());
    }
}
