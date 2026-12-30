package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.LividFinder.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LividFinderTest {
    private static final String ENTRY = "[BOSS] Livid: Welcome, you've arrived right on time...";
    private static final String LINE = "Livid 7M❤";
    private final Set<String> watched = new HashSet<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.livid"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
        floor("F5", 2);
    }

    @AfterEach
    void noErrors() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void floor(String floor, int minutes) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: " + minutes + "m"))));
    }

    private void source() {
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                watched.addAll(ids);
                return watched::clear;
            }
        });
    }

    private void mobs(String red, String blue, String yellow) {
        var rows = new ArrayList<SeenEntity>();
        String[] colors = {red, blue, yellow, red};
        for (int id = 1; id <= 4; id++) {
            int x = id * 4;
            boolean end = id == 4;
            rows.add(new SeenEntity(id, end ? SeenEntity.MOB : SeenEntity.PLAYER, null, x, 64, 0, .6, 2));
            if (end) rows.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:enderman", x, 64, 0, .6, 2));
            String hex = colors[id - 1];
            rows.add(new SeenEntity(id + 10, SeenEntity.NAME_TAG, LINE, x, 66, 0, 0, 0,
                    hex == null ? null : "color:" + hex, 4L));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private void clones() { mobs("ff5555", "5555ff", "ffff55"); }

    private void signal(String dye) { block(dye, new Vec3(17, 111, 25)); }

    /** The ceiling block that SkyHanni reads. */
    private void ceiling(String dye) { block(dye, new Vec3(6, 109, 43)); }

    private void block(String dye, Vec3 at) {
        game.kernel().events().post(new BlockChanged("minecraft:stone", "minecraft:" + dye + "_wool", at, now));
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.livid_" + suffix), events::add);
        return events;
    }

    private Optional<Edit> edit(int rgb) {
        return game.services().nameTagText().edit(new Tag(11, LINE, List.of(new Span(LINE, rgb, false))));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private void marked(int x, int argb) {
        assertEquals(2, shapes().size());
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertFalse(outline.throughWalls());
        assertFalse(outline.filled());
        assertEquals(argb, outline.argb());
        assertEquals(Box.around(new Vec3(x, 64, 0), .6, 2).grow(.1), outline.box());
        assertEquals(new Shape.Label(new Vec3(x, 66.9, 0), "Real Livid", argb, false, false), shapes().getLast());
        assertEquals((long) x, values.get(DISTANCE).orElseThrow());
    }

    private void clear() {
        assertTrue(watched.isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
        assertTrue(game.services().nameTagText().empty());
        assertTrue(shapes().isEmpty());
        for (var key : List.of(STATE, LIVID_COLOR, DISTANCE, WRONG_KILLS, SIGNAL_CHANGES, CARD)) {
            assertTrue(values.get(key).isEmpty());
        }
    }

    @Test
    void followsSignalAndClearsAtEnd() {
        source();
        clear();
        var found = listen("found");
        var wrong = listen("wrong");
        game.accept(chat(ENTRY));
        assertEquals(32, watched.size());
        clones();
        signal("red");
        marked(4, 0xffff5555);
        assertEquals("found", values.get(STATE).orElseThrow());
        assertEquals("red", values.get(LIVID_COLOR).orElseThrow());
        assertEquals(Map.of("color", "red", "changed", false, "distance", 4L, "matches", 1L), found.getFirst());
        assertEquals("Livid: Red", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        assertTrue(edit(0x5555ff).isEmpty());
        settings.set(HIDE_WRONG_TAGS, true);
        assertTrue(edit(0x5555ff).orElseThrow().hidden());
        long version = game.services().nameTagText().version();
        clones();
        assertEquals(version, game.services().nameTagText().version());
        signal("blue");
        marked(8, 0xff5555ff);
        assertEquals(2, found.size());
        assertEquals(true, found.getLast().get("changed"));
        assertEquals("✔ ", edit(0x5555ff).orElseThrow().spans().getFirst().text());
        game.accept(chat("[BOSS] Crimson Livid: Keep looking!"));
        assertEquals(1L, values.get(WRONG_KILLS).orElseThrow());
        assertEquals(Map.of("name", "Crimson", "count", 1L), wrong.getFirst());
        game.accept(chat(" ☠ Defeated Livid in 5m 10s"));
        clear();
    }

    @Test
    void masterEarlySignalAndDoneTimeout() {
        source();
        floor("M5", 1);
        var done = listen("done");
        game.accept(chat("[BOSS] Livid: Oh my shadows! Perfect in every way!"));
        signal("red");
        now = 500;
        clones();
        marked(4, 0xffff5555);
        signal("blue");
        assertEquals(2, values.get(CARD).orElseThrow().changes());
        now = 9000;
        game.accept(chat(LividPatterns.FOUND.examples().getFirst()));
        assertEquals(Map.of("name", "Crimson", "seconds", 9L, "wrong", 0L), done.getFirst());
        assertEquals("Done", values.get(CARD).orElseThrow().label());
        assertTrue(shapes().isEmpty());
        assertTrue(edit(0x5555ff).isEmpty());
        now += 20_000;
        game.ticks(5);
        clear();
    }

    @Test
    void unpairedDecoratedLineStillGetsSpanEdits() {
        source();
        game.accept(chat(ENTRY));
        String line = "﴾ Livid 7M❤ ﴿";
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.PLAYER, null, 4, 64, 0, .6, 2),
                new SeenEntity(11, SeenEntity.NAME_TAG, line, 4, 66, 0, 0, 0, "color:ff5555", 4L))));
        signal("red");
        assertEquals("By name only", values.get(CARD).orElseThrow().label());
        assertTrue(shapes().isEmpty());
        var tag = new Tag(11, line, List.of(new Span(line, 0xff5555, false)));
        assertTrue(game.services().nameTagText().edit(tag).isPresent());
    }

    @Test
    void tagsOnlyAndNoSignal() {
        game.session().mobs().areasAvailable(false);
        game.accept(chat(ENTRY));
        clones();
        signal("red");
        assertTrue(shapes().isEmpty());
        assertEquals("Color not seen", values.get(CARD).orElseThrow().label());
        assertTrue(edit(0xff5555).isEmpty());
        floor("F5", 1);
        clear();
        source();
        game.accept(chat(ENTRY));
        mobs(null, null, null);
        signal("red");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(DISTANCE).isEmpty());
        assertEquals("By name only", values.get(CARD).orElseThrow().label());
        assertEquals("Red", values.get(CARD).orElseThrow().color());
        assertTrue(edit(0xff5555).isPresent());
        game.session().mobs().tagColorsAvailable(false);
        clones();
        assertTrue(shapes().isEmpty());
        assertEquals("By name only", values.get(CARD).orElseThrow().label());
    }

    @Test
    void ambiguityHoldSettingsAndDisable() {
        source();
        game.accept(chat(ENTRY));
        mobs("ff5555", "ff5555", "ffff55");
        signal("red");
        assertEquals("Not sure, 2 possible", values.get(CARD).orElseThrow().label());
        assertTrue(shapes().isEmpty());
        clones();
        settings.set(COLOR, "80223344");
        marked(4, 0x80223344);
        mobs(null, "5555ff", "ffff55");
        marked(4, 0x40223344);
        now = 1500;
        settings.set(HOLD_SECONDS, 1L);
        assertTrue(shapes().isEmpty());
        clones();
        settings.set(OUTLINE, false);
        assertEquals(1, shapes().size());
        assertInstanceOf(Shape.Label.class, shapes().getFirst());
        settings.set(Setting.toggle("dungeons.livid.enabled", true), false);
        game.kernel().features().refresh();
        clear();
    }

    @Test
    void sharedReadArmsWithoutTrustingUnwatchedEndermen() {
        source();
        var demand = game.session().mobs().need();
        clones();
        demand.close();
        assertEquals(32, watched.size());
        signal("red");
        assertTrue(shapes().isEmpty());
        clones();
        marked(4, 0xffff5555);
        game.accept(chat("You are playing on profile: Banana"));
        clear();
    }

    /** Bodies as Hypixel names them, under tags the mob reader cannot pair (the live wording). */
    private void named(Map<Integer, String> bodies) {
        var rows = new ArrayList<SeenEntity>();
        bodies.forEach((id, name) -> {
            boolean npc = name.contains(" ");
            rows.add(new SeenEntity(id, SeenEntity.PLAYER, null, id * 4, 64, 0, .6, 2));
            rows.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:player", id * 4, 64, 0, .6, 2, npc ? "npc" : "real", null));
            rows.add(npc ? new SeenEntity(id, SeenEntity.NPC_NAME, name, id * 4, 64, 0, 0, 0)
                    : new SeenEntity(id, SeenEntity.PLAYER_PROFILE, name, id * 4, 64, 0, .6, 2,
                            "00000000-0000-4000-8000-000000000001", null));
            if (npc) rows.add(new SeenEntity(id + 100, SeenEntity.NAME_TAG, "\ufd3e Livid 7M\u2764 \ufd3f", id * 4, 66, 0, 0, 0, null, 4L));
        });
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    /** As in Marc's F5 run of 2026-12-29: every tag begins with a yellow icon and the ceiling never changes. */
    private void real(String wool, String... names) {
        var rows = new ArrayList<SeenEntity>();
        for (int id = 1; id <= names.length; id++) {
            rows.add(new SeenEntity(id, SeenEntity.PLAYER, null, id * 4, 64, 0, .6, 2));
            rows.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:player", id * 4, 64, 0, .6, 2, "npc", null));
            rows.add(new SeenEntity(id, SeenEntity.NPC_NAME, names[id - 1], id * 4, 64, 0, 0, 0));
            rows.add(new SeenEntity(id + 100, SeenEntity.NAME_TAG, "\ue07b\ue073 Livid 7M\u2764", id * 4, 66, 0, 0, 0,
                    "color:ffff55", 4L));
        }
        for (var block : LividSignal.CEILING) {
            rows.add(AreaFact.encode(new BlockArea(block, 1, 1, 1, List.of("minecraft:" + wool + "_wool"))));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    @Test
    void aRedLividIsFoundThoughNoBlockChanges() {
        source();
        game.services().renderLimits().reportProps(true, 0, 0);
        game.accept(chat(ENTRY));
        assertEquals(3, game.session().mobs().areaRequests().size());
        real("red", "Livid");
        now = 5000;
        real("red", "Livid");
        assertTrue(shapes().isEmpty(), "still alone, talking");
        String[] all = {"Hockey Livid", "Scream Livid", "Arcade Livid"};
        real("red", all);
        now += 999;
        real("red", all);
        assertTrue(shapes().isEmpty(), "the ceiling may still change");
        now++;
        real("red", all);
        marked(4, 0xffff5555);
        assertEquals("found", values.get(STATE).orElseThrow());
        assertEquals(Set.of(2, 3), hidden());
        game.accept(chat(LividPatterns.FOUND.examples().getFirst()));
        game.accept(chat(" ☠ Defeated Livid in 5m 10s"));
        assertTrue(game.session().mobs().areaRequests().isEmpty());
    }

    @Test
    void yellowIconsDoNotHideTheOtherColours() {
        source();
        game.accept(chat(ENTRY));
        String[] all = {"Hockey Livid", "Scream Livid", "Arcade Livid"};
        real("red", all);
        ceiling("blue");
        marked(8, 0xff5555ff);
        now = 400;
        real("red", all);
        marked(8, 0xff5555ff);
        now = 2000;
        real("yellow", all);
        marked(12, 0xffffff55);
    }

    private Set<Integer> hidden() { return game.services().renderLimits().current().props().ids(); }

    @Test
    void hidesOnlyTheOtherLividsOnceSure() {
        source();
        game.services().renderLimits().reportProps(true, 0, 0);
        game.accept(chat(ENTRY));
        var all = Map.of(1, "Hockey Livid", 2, "Scream Livid", 3, "Arcade Livid", 7, "Livid", 8, "Bystander Bob");
        named(all);
        assertTrue(hidden().isEmpty());
        ceiling("blue");
        marked(8, 0xff5555ff);
        assertEquals("found", values.get(STATE).orElseThrow());
        assertEquals(Set.of(1, 3), hidden());
        assertEquals(2L, values.get(HIDDEN).orElseThrow());
        assertTrue(edit(0xff5555).orElseThrow().hidden());
        assertFalse(edit(0x5555ff).orElseThrow().hidden());
        // The picked body is out of view: nothing is certain any more.
        named(Map.of(1, "Hockey Livid", 3, "Arcade Livid"));
        assertTrue(hidden().isEmpty());
        named(all);
        assertEquals(Set.of(1, 3), hidden());
        settings.set(HIDE_WRONG, false);
        assertTrue(hidden().isEmpty());
        assertTrue(edit(0xff5555).isEmpty());
        settings.set(HIDE_WRONG, true);
        game.accept(chat(LividPatterns.FOUND.examples().getFirst()));
        assertTrue(hidden().isEmpty());
        assertTrue(values.get(HIDDEN).isEmpty());
    }

    @Test
    void anotherBodyAfterAMasterChangeIsNotCertain() {
        source();
        floor("M5", 1);
        game.services().renderLimits().reportProps(true, 0, 0);
        game.accept(chat(ENTRY));
        named(Map.of(1, "Hockey Livid", 2, "Scream Livid", 3, "Arcade Livid"));
        ceiling("red");
        assertEquals(Set.of(2, 3), hidden());
        ceiling("blue");
        marked(8, 0xff5555ff);
        assertTrue(hidden().isEmpty());
        // The same body took the new colour.
        named(Map.of(1, "Scream Livid", 2, "Hockey Livid", 3, "Arcade Livid"));
        assertEquals(Set.of(2, 3), hidden());
    }

    @Test
    void anotherBlockThanTheCeilingHidesNobody() {
        source();
        game.services().renderLimits().reportProps(true, 0, 0);
        game.accept(chat(ENTRY));
        var all = Map.of(1, "Hockey Livid", 2, "Scream Livid", 3, "Arcade Livid");
        named(all);
        signal("blue");
        assertTrue(hidden().isEmpty());
        ceiling("red");
        marked(4, 0xffff5555);
        assertEquals("red", values.get(LIVID_COLOR).orElseThrow());
        assertEquals(Set.of(2, 3), hidden());
        // From here on only the ceiling counts.
        signal("yellow");
        named(all);
        marked(4, 0xffff5555);
        assertEquals(Set.of(2, 3), hidden());
    }

    @Test
    void theCeilingWithTheSameColourMakesAnEarlierBlockCertain() {
        source();
        game.services().renderLimits().reportProps(true, 0, 0);
        game.accept(chat(ENTRY));
        named(Map.of(1, "Hockey Livid", 2, "Scream Livid", 3, "Arcade Livid"));
        signal("blue");
        assertTrue(hidden().isEmpty());
        ceiling("blue");
        assertEquals(1L, values.get(SIGNAL_CHANGES).orElseThrow());
        assertEquals(Set.of(1, 3), hidden());
    }

    @Test
    void manyCeilingBlocksBeforeTheFirstReadStillCount() {
        source();
        game.services().renderLimits().reportProps(true, 0, 0);
        game.accept(chat(ENTRY));
        signal("blue");
        ceiling("blue");
        block("blue", new Vec3(5, 108, 43));
        named(Map.of(1, "Hockey Livid", 2, "Scream Livid", 3, "Arcade Livid"));
        marked(8, 0xff5555ff);
        assertEquals(Set.of(1, 3), hidden());
    }

    /** Names that change a moment before the ceiling must not make a wrong body the certain one. */
    @Test
    void theCertainBodyNeverMovesWhileItIsThere() {
        source();
        floor("M5", 1);
        game.services().renderLimits().reportProps(true, 0, 0);
        game.accept(chat(ENTRY));
        named(Map.of(1, "Hockey Livid", 2, "Scream Livid", 3, "Arcade Livid"));
        ceiling("red");
        assertEquals(Set.of(2, 3), hidden());
        named(Map.of(1, "Scream Livid", 2, "Hockey Livid", 3, "Arcade Livid"));
        assertTrue(hidden().isEmpty());
        ceiling("blue");
        assertEquals(Set.of(2, 3), hidden());
    }

    @Test
    void aSecondBodyInTheCeilingsColourStaysVisible() {
        source();
        game.services().renderLimits().reportProps(true, 0, 0);
        game.accept(chat(ENTRY));
        named(Map.of(1, "Hockey Livid", 3, "Arcade Livid"));
        ceiling("red");
        assertEquals(Set.of(3), hidden());
        named(Map.of(1, "Hockey Livid", 2, "Hockey Livid", 3, "Arcade Livid"));
        assertEquals(Set.of(3), hidden());
    }

    @Test
    void twoOfOneColourHideNobody() {
        source();
        game.services().renderLimits().reportProps(true, 0, 0);
        game.accept(chat(ENTRY));
        named(Map.of(1, "Hockey Livid", 2, "Hockey Livid", 3, "Arcade Livid"));
        ceiling("red");
        assertEquals("unsure", values.get(STATE).orElseThrow());
        assertTrue(hidden().isEmpty());
    }

    @Test
    void countsDownToTheFirstHit() {
        game.accept(chat(ENTRY));
        assertEquals(17L, values.get(HIT_IN).orElseThrow());
        assertEquals(17L, values.get(CARD).orElseThrow().hitIn());
        now = 4000;
        game.accept(chat(LividPatterns.INTRO.examples().getFirst()));
        game.ticks(5);
        assertEquals(13L, values.get(HIT_IN).orElseThrow());
        settings.set(HIT_TIMER, false);
        assertTrue(values.get(HIT_IN).isEmpty());
        settings.set(HIT_TIMER, true);
        now = 17_000;
        game.ticks(5);
        assertTrue(values.get(HIT_IN).isEmpty());
        assertEquals(0, values.get(CARD).orElseThrow().hitIn());
    }

    @Test
    void theOrbLineAloneCountsThirteenSeconds() {
        game.accept(chat(LividPatterns.INTRO.examples().getFirst()));
        assertEquals(13L, values.get(HIT_IN).orElseThrow());
        floor("F6", 1);
        assertTrue(values.get(HIT_IN).isEmpty());
    }

    @Test
    void floorAndIslandGates() {
        source();
        floor("F6", 1);
        game.accept(chat(ENTRY));
        clear();
        floor("F5", 1);
        game.accept(chat(ENTRY));
        clones();
        signal("red");
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.accept(chat(ENTRY));
        clones();
        signal("red");
        clear();
    }
}
