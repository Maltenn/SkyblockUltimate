package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.TreasureChests.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TreasureChestsTest {
    private static final String FOUND = "You uncovered a treasure chest!";
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, MiningTab.CRYSTAL_HOLLOWS, null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Map<String, Object>> listen(String suffix) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("mining.chest_" + suffix), events::add);
        return events;
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void read(int... positions) {
        var blocks = new ArrayList<SeenEntity>();
        for (int x : positions) blocks.add(new SeenEntity(x, SeenEntity.BLOCK, "minecraft:chest", x, 70, 9, 1, 1));
        game.accept(new Facts.Entities("Me", 0, 70, 9, blocks));
    }

    private void discover(int x) {
        game.kernel().events().post(new BlockBroken("minecraft:stone", new Vec3(x, 70, 9), now));
        chat(FOUND);
        assertTrue(game.session().mobs().watchedBlocks().contains("minecraft:chest"));
        read(x);
    }

    private void advance(int seconds) {
        now += seconds * 1000L;
        game.ticks(20);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private boolean walls(Shape shape) {
        return shape instanceof Shape.Outline o ? o.throughWalls() : ((Shape.Label) shape).throughWalls();
    }

    private void idle() {
        assertTrue(shapes().isEmpty());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        assertTrue(values.get(NEAREST).isEmpty());
    }

    /** The chest keeps its mark and its timer; only the counts stand still. */
    @Test
    void aPauseOfTheTrackersCountsNoChest() {
        game.services().trackers().setPaused(true);
        discover(2);
        assertEquals(1L, values.get(OPEN).orElseThrow());
        assertEquals(2, shapes().size());
        assertEquals(0L, values.get(FOUND_SESSION).orElse(0L));
        game.services().trackers().setPaused(false);
        discover(5);
        assertEquals(1L, values.get(FOUND_SESSION).orElseThrow());
    }

    @Test
    void timedFromDiscoveryWarnsOnceAndAttributesPowder() {
        var found = listen("found");
        var ending = listen("ending");
        var opened = listen("opened");
        discover(2);
        assertEquals(1L, values.get(OPEN).orElseThrow());
        assertEquals(Map.of("x", 2L, "y", 70L, "z", 9L, "guessed", false, "lifetime", 60L), found.getFirst());
        assertEquals(2, shapes().size());
        SafeMarks.words(game);
        settings.set(MARK, "outline");
        SafeMarks.words(game, "60s");
        settings.set(MARK, "name");
        assertTrue(shapes().stream().noneMatch(this::walls));
        assertEquals(2.0, values.get(NEAREST).orElseThrow());
        advance(50);
        assertEquals("Treasure chest · 10s left", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        read(2);
        advance(1);
        assertEquals(1, ending.size());
        assertEquals(List.of("sound PING"), game.alerts());
        read();
        chat("TREASURE CHEST LOCKPICKED!");
        idle();
        chat("+1,234 Mithril Powder");
        chat("Gemstone Powder x6");
        chat("------------");
        assertEquals(Map.of("powder", 1240L, "kinds", "mithril,gemstone", "seconds_left", 9L), opened.getFirst());
        assertEquals(1240L, values.get(POWDER_PER_CHEST).orElseThrow());
        assertEquals(1L, values.get(SESSION).orElseThrow());
        assertEquals(0L, values.get(OPEN).orElseThrow());
        game.services().triggers().fire(Id.of("mining.chests_reset"), Map.of());
        assertTrue(values.get(POWDER_PER_CHEST).isEmpty());
        assertEquals(0L, values.get(SESSION).orElseThrow());
    }

    @Test
    void discoveryOnlyConsumesOneLocalMatchingNoteEvenWithQueuedChat() {
        capture();
        discover(2);
        assertFalse(muted(ChestSounds.FOUND, 1, 1));
        settings.set(QUIET_DISCOVERY, true);
        assertFalse(muted(ChestSounds.FOUND, 1, 1));
        game.services().chatFilter().decide(FOUND);
        assertFalse(muted(ChestSounds.FOUND, 0.5f, 1));
        assertFalse(muted(ChestSounds.FOUND, 1, 0.5f));
        assertFalse(muted(ChestSounds.FOUND, 1, 1, 20, false));
        assertFalse(muted(ChestSounds.FOUND, 1, 1, 0, true));
        assertTrue(muted(ChestSounds.FOUND, 1, 1));
        chat(FOUND);
        assertFalse(muted(ChestSounds.FOUND, 1, 1));
        discover(3);
        now += 301;
        assertFalse(muted(ChestSounds.FOUND, 1, 1));
        chat("TREASURE CHEST LOCKPICKED!");
        assertFalse(muted(ChestSounds.OPEN, 1, 1));
    }

    @Test
    void openingRequiresNearbyTrackedChestAndExactNotesOnce() {
        capture();
        settings.set(QUIET_OPENING, true);
        chat("TREASURE CHEST LOCKPICKED!");
        assertFalse(muted(ChestSounds.ORB, 1, 1));
        discover(2);
        assertFalse(muted(ChestSounds.OPEN, 1, 1));
        assertFalse(muted(ChestSounds.FOUND, 1, 1));
        chat("TREASURE CHEST LOCKPICKED!");
        assertFalse(muted(ChestSounds.OPEN, 1, 0.9f));
        assertFalse(muted(ChestSounds.OPEN, 0.99f, 1));
        assertFalse(muted(ChestSounds.ORB, 0.5f, 1));
        assertFalse(muted(ChestSounds.ORB, 1, 1, 20, false));
        assertTrue(muted(ChestSounds.OPEN, 1, 1));
        for (float pitch : new float[]{1.4920635f, 0, 0.4920635f, 1}) {
            assertTrue(muted(ChestSounds.ORB, pitch, 1));
            assertFalse(muted(ChestSounds.ORB, pitch, 1));
        }
        discover(3);
        chat("TREASURE CHEST LOCKPICKED!");
        now += 751;
        assertFalse(muted(ChestSounds.ORB, 1, 1));
    }

    @Test
    void distantOldAndDwarvenChestsStayAudible() {
        capture();
        settings.set(QUIET_DISCOVERY, true);
        settings.set(QUIET_OPENING, true);
        discover(9);
        chat("TREASURE CHEST LOCKPICKED!");
        assertFalse(muted(ChestSounds.OPEN, 1, 1));
        discover(2);
        now += 60_001;
        chat("TREASURE CHEST LOCKPICKED!");
        assertFalse(muted(ChestSounds.OPEN, 1, 1));
        game.accept(new Facts.Location("mini13B", "SKYBLOCK", null, "mining_3", null));
        discover(2);
        assertFalse(muted(ChestSounds.FOUND, 1, 1));
        chat("TREASURE CHEST LOCKPICKED!");
        assertFalse(muted(ChestSounds.ORB, 1, 1));
    }

    @Test
    void theLidOfATimedChestStartsTheChordBeforeTheChatLine() {
        capture();
        settings.set(QUIET_OPENING, true);
        discover(2);
        assertFalse(heard(ChestSounds.OPEN, 1, 4.5));
        assertTrue(heard(ChestSounds.OPEN, 1, 2.5));
        assertTrue(muted(ChestSounds.ORB, 1.4920635f, 1));
        chat("TREASURE CHEST LOCKPICKED!");
        assertFalse(muted(ChestSounds.ORB, 1.4920635f, 1), "the chat line of the same chest does not start it again");
        assertTrue(muted(ChestSounds.ORB, 1, 1));
        now += 5_000;
        assertFalse(heard(ChestSounds.OPEN, 1, 2.5), "the chest is no longer timed");
    }

    @Test
    void aChestThatAppearsWhereThePlayerMinedMutesItsChimeOnce() {
        capture();
        read();
        settings.set(QUIET_DISCOVERY, true);
        game.kernel().events().post(new BlockChanged("minecraft:stone", "minecraft:chest", new Vec3(2, 70, 9), now));
        assertFalse(muted(ChestSounds.FOUND, 1, 1), "someone else's chest");
        game.kernel().events().post(new BlockBroken("minecraft:stone", new Vec3(2, 70, 9), now));
        now += 200;
        game.kernel().events().post(new BlockChanged("minecraft:air", "minecraft:chest", new Vec3(2, 70, 9), now));
        assertTrue(muted(ChestSounds.FOUND, 1, 1));
        game.services().chatFilter().decide(FOUND);
        chat(FOUND);
        assertFalse(muted(ChestSounds.FOUND, 1, 1), "a level up right after stays audible");
    }

    private boolean heard(String id, float pitch, double x) {
        var play = new SoundHeard(id, pitch, 1, new Vec3(x, 70.5, 9.5), false, now);
        game.kernel().events().post(play);
        return stopped == play;
    }

    private SoundHeard stopped;

    private void capture() {
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) { return () -> {}; }
            @Override public void quietCurrent(SoundHeard play) { stopped = play; }
        });
    }

    private boolean muted(String id, float pitch, float volume) {
        return muted(id, pitch, volume, 0, false);
    }

    private boolean muted(String id, float pitch, float volume, int x, boolean relative) {
        var play = new SoundHeard(id, pitch, volume, new Vec3(x, 70, 9), relative, now);
        game.kernel().events().post(play);
        return stopped == play;
    }

    @Test
    void guessedNeverDrawsThroughWallsAndOffReleasesEverything() {
        discover(1);
        settings.set(MARK, "both");
        chat(FOUND);
        read(1, 5);
        assertEquals(4, shapes().size());
        assertTrue(shapes().subList(0, 2).stream().allMatch(this::walls));
        assertTrue(shapes().subList(2, 4).stream().noneMatch(this::walls));
        settings.set(MAX_MARKED, 1L);
        assertEquals(2, shapes().size());
        settings.set(Setting.toggle("mining.treasure_chests.enabled", true), false);
        game.kernel().features().refresh();
        idle();
        assertTrue(values.get(OPEN).isEmpty());
        assertTrue(values.get(LIFETIME).isEmpty());
    }

    @Test
    void learnsOnlyFromNearbyExpiry() {
        var expired = listen("expired");
        for (int i = 1; i <= 3; i++) {
            discover(i);
            now += 40000;
            read();
            advance(4);
            idle();
            assertEquals(i, expired.size());
            assertEquals(Map.of("age", 40L, "learned", true), expired.getLast());
        }
        assertEquals(40L, values.get(LIFETIME).orElseThrow());
        assertTrue(values.get(LIFETIME_LEARNED).orElseThrow());
        settings.set(LEARN, false);
        assertEquals(60L, values.get(LIFETIME).orElseThrow());
    }

    @Test
    void ignoresBlocksOnBothIslandsAndKeepsLootSeparate() {
        read(1);
        idle();
        game.accept(new Facts.Location("mini13B", "SKYBLOCK", null, MiningTab.DWARVEN_MINES, null));
        read(2);
        idle();
        var loot = listen("loot");
        chat("LOOT CHEST COLLECTED!");
        chat("42 Glacite Powder");
        advance(4);
        assertEquals(Map.of("powder", 42L), loot.getFirst());
        assertEquals(1L, values.get(LOOT_SESSION).orElseThrow());
        for (var key : List.of(OPEN, FOUND_SESSION, SESSION, POWDER_SESSION)) {
            assertEquals(0L, values.get(key).orElseThrow());
        }
        assertTrue(values.get(POWDER_PER_CHEST).isEmpty());
    }

    @Test
    void lateRewardsDoNotCountAnInferredOpeningTwice() {
        discover(2);
        now = 10000;
        read();
        advance(4);
        idle();
        assertEquals(1L, values.get(SESSION).orElseThrow());
        assertTrue(values.get(POWDER_PER_CHEST).isEmpty());
        chat("TREASURE CHEST OPENED!");
        chat("+100 Mithril Powder");
        advance(4);
        assertEquals(1L, values.get(SESSION).orElseThrow());
        assertEquals(100L, values.get(POWDER_PER_CHEST).orElseThrow());
    }

    @Test
    void lostWarnsEvenOutsideRangeAndWorldChangeClears() {
        var lost = listen("lost");
        var ending = listen("ending");
        settings.set(ALERT_RANGE, 4L);
        discover(5);
        advance(50);
        assertTrue(ending.isEmpty());
        game.accept(new Facts.Entities("Me", 30, 70, 9, List.of()));
        assertEquals(10L, lost.getFirst().get("seconds_left"));
        assertEquals(1, ending.size());
        assertTrue(shapes().isEmpty());
        game.accept(new Facts.Location("mini14C", "SKYBLOCK", null, MiningTab.DWARVEN_MINES, null));
        idle();
        assertEquals(0L, values.get(OPEN).orElseThrow());
    }

    @Test
    void unavailableEvenMidReadDoesNotTrain() {
        discover(3);
        game.session().mobs().blocksAvailable(false);
        read();
        chat(FOUND);
        read();
        advance(4);
        assertEquals(2L, values.get(OPEN).orElseThrow());
        assertEquals(56L, values.get(NEXT).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEAREST).isEmpty());
        advance(56);
        idle();
        assertEquals(2L, values.get(EXPIRED_SESSION).orElseThrow());
    }

    /** Two chests in sight: only the block the player dug says which one is new. */
    @Test
    void aBlockTheServerBrokeTellsWhichChest() {
        var found = listen("found");
        ServerMining.gone(game, "minecraft:stone", new Vec3(5, 70, 9), now);
        ServerMining.own(game, "minecraft:stone", new Vec3(2, 70, 9), now);
        chat(FOUND);
        read(5, 2);
        assertEquals(1, found.size());
        assertEquals(2L, found.getFirst().get("x"));
        assertEquals(false, found.getFirst().get("guessed"));
    }

    @Test
    void thePanelCountsOpenChestsAndTheFirstToGo() {
        String before = MiningTest.plain(MiningHud.content(values));
        assertFalse(before.contains("Treasure chests"), before);
        discover(2);
        advance(20);
        String text = MiningTest.plain(MiningHud.content(values));
        assertTrue(text.contains("Treasure chests 1 open · 40s left"), text);
        read();
        chat("TREASURE CHEST LOCKPICKED!");
        text = MiningTest.plain(MiningHud.content(values));
        assertFalse(text.contains("Treasure chests"), text);
    }

    @Test
    void aLineLeadsToTheChestThatEndsFirstOnceThereAreTwo() {
        discover(2);
        assertTrue(shapes().stream().noneMatch(Shape.Lead.class::isInstance));
        advance(5);
        game.kernel().events().post(new BlockBroken("minecraft:stone", new Vec3(4, 70, 9), now));
        chat(FOUND);
        read(2, 4);
        advance(1);
        var lead = shapes().stream().filter(Shape.Lead.class::isInstance).map(Shape.Lead.class::cast).toList();
        assertEquals(1, lead.size());
        assertEquals(2.5, lead.getFirst().to().x());
        settings.set(LEAD, false);
        advance(1);
        assertTrue(shapes().stream().noneMatch(Shape.Lead.class::isInstance));
    }
}
