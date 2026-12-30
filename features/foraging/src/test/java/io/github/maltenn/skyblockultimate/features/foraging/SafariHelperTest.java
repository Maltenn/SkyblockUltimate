package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.SafariHelper.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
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

class SafariHelperTest {
    private static final String HIDE = "[MOB] Hideyho: No peeking!";
    private static final String FIRST = "[MOB] Hideyho: Hehe, you found me!";
    private static final String FOUND = "[MOB] Hideyho: Aah! You found me!";
    private static final String CATCH = "CAPTURE! You caught a Strongarm and gained 2x Strongarm Shard!";
    @TempDir Path folder;
    private long now;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> ends = new ArrayList<>();

    @BeforeEach void start() {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> Set.of(Id.of("foraging.safari"), Id.of("foraging.shards"))
                        .contains(f.id())).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(SafariHelper.THING_MARK, "name");
        game.kernel().settings().set(SafariHelper.SPOT_MARK, "both");
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.services().triggers().listen(Id.of("foraging.hideyho_found"), ends::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("safari");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void read(int x, SeenEntity... tags) {
        game.accept(new Facts.Entities("Me", x, 64, 0, List.of(tags)));
    }

    private SeenEntity tag(int id, String name, int x) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, "\uE087 " + name, x, 64, 0, .5, 2);
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }
    private SafariCard card() { return values.get(SafariCard.KEY).orElseThrow(); }

    @Test void marksAndCounts() {
        var kinds = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.safari_new_kind"), kinds::add);
        assertTrue(values.get(SafariCard.KEY).isEmpty());
        read(0, tag(1, "Strongarm", 6), tag(2, "Mantis Shrimp", 25));
        assertEquals(2, marks().size());
        assertEquals(6.0, values.get(NEAREST_NEW_DISTANCE).orElseThrow());
        chat(CATCH);
        assertTrue(marks().isEmpty());
        settings.set(MARK, "all");
        assertEquals(2, marks().size());
        settings.set(RANGE, 30L);
        assertEquals(4, marks().size());
        settings.set(MAX_MARKS, 1L);
        var nearest = (Shape.Label) marks().getLast();
        assertEquals(6, nearest.position().x(), "Strongarm");
        assertTrue(nearest.text().isEmpty() && nearest.showDistance(), "the name already stands there");
        settings.set(MARK, "off");
        assertTrue(marks().isEmpty());
        assertEquals(1, card().captured());
        chat(CATCH);
        assertEquals(List.of(Map.of("name", "Strongarm")), kinds);
        scoreboard("Captured Mobs: 14");
        assertEquals(14L, values.get(CAPTURED).orElseThrow());
        assertEquals(14, card().captured());
        assertEquals(2L, values.get(CAPTURES_RUN).orElseThrow());
        scoreboard("Other");
        assertEquals(2, card().captured());
        settings.set(HUD, false);
        assertTrue(values.get(SafariCard.KEY).isEmpty());
    }

    /** The shard tracker is another feature: a caught critter leaves the checklist without it. */
    @Test void catchesTickOffWithTheShardTrackerOff() {
        settings.set(Setting.toggle("foraging.shards.enabled", true), false);
        game.kernel().features().refresh();
        read(0, tag(1, "Strongarm", 6));
        assertEquals(9L, values.get(BIOME_LEFT).orElseThrow());
        assertFalse(marks().isEmpty());
        chat(CATCH);
        assertEquals(8L, values.get(BIOME_LEFT).orElseThrow());
        assertTrue(marks().isEmpty());
        assertEquals(1, card().captured());
        assertTrue(values.get(ShardCard.KEY).isEmpty());
    }

    @Test void checklistForTheBiome() {
        assertTrue(values.get(BIOME).isEmpty());
        read(0, tag(1, "Strongarm", 6));
        assertEquals("Icy", values.get(BIOME).orElseThrow());
        assertEquals(9L, values.get(BIOME_LEFT).orElseThrow());
        assertEquals(new SafariCard.Area("Icy", "9 left · Wumpa, Troodon, Nozzlenose"), card().area());
        chat(CATCH);
        assertEquals(8L, values.get(BIOME_LEFT).orElseThrow());
        chat("CAPTURE! You caught a Wumpa and gained a Wumpa Shard!");
        assertEquals("7 left · Troodon, Nozzlenose, Mantis Shrimp", card().area().left());
        // The last known biome stays when nothing says otherwise.
        now = 4000;
        read(0);
        assertEquals("Icy", values.get(BIOME).orElseThrow());
        read(0, tag(2, "Macaw", 6));
        assertEquals("Forest", card().area().biome());
        assertTrue(SafariCard.render(values).toString().contains("9 left · Macaw"));
        settings.set(CHECKLIST, false);
        assertNull(card().area());
        assertEquals(9L, values.get(BIOME_LEFT).orElseThrow());
    }

    @Test void sidebarNamesTheBiome() {
        scoreboard("⏣ Haunted Biome");
        assertEquals("Haunted", values.get(BIOME).orElseThrow());
        read(0, tag(1, "Strongarm", 6));
        assertEquals("Haunted", card().area().biome());
    }

    private static SeenEntity display(int id, String item, int x, Long glide) {
        return new SeenEntity(id, SeenEntity.ITEM_DISPLAY, item, x, 63, 0, 0, 0, glide);
    }

    private List<String> labels() {
        return marks().stream().filter(Shape.Label.class::isInstance).map(m -> ((Shape.Label) m).text()).toList();
    }

    @Test void crittersWithoutATag() {
        var mound = display(1, SafariBodies.MOUND, 6, null);
        read(0, mound);
        // Nothing is told apart before the biome is known.
        assertTrue(marks().isEmpty());
        scoreboard("⏣ Cavern Biome");
        read(0, mound, display(2, SafariBodies.MOUND, 9, 3L));
        assertEquals(List.of("Rockmite mound"), labels());
        assertTrue(values.get(NEAREST_NEW).isEmpty(), "it can stand behind a wall, so only the mark tells");
        assertNull(card().nearest());
        assertFalse(((Shape.Outline) marks().getFirst()).throughWalls());
        chat("CAPTURE! You caught a Rockmite and gained a Rockmite Shard!");
        assertTrue(marks().isEmpty());

        scoreboard("⏣ Haunted Biome");
        var bat = new SeenEntity(5, SeenEntity.BODY, "minecraft:bat", 12, 63, 0, .5, .9, null, 9L, 6.0, 6.0);
        var haunted = new SeenEntity[] {display(3, "minecraft:painting", 4, 3L), display(4, "minecraft:lantern", 5, null),
                display(6, "minecraft:player_head", 6, 3L), display(7, "minecraft:lectern", 9, 1L), bat, tag(8, "Bloodbat", 12)};
        read(0, haunted);
        read(0, haunted);
        assertEquals(List.of(""), labels(), "nothing a player sees tells a Duplico apart");
        settings.set(UNTAGGED, false);
        assertEquals(List.of(""), labels());
    }

    private void scoreboard(String line) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(line))));
    }

    @Test void sparklingOnceEvenAfterExpiry() {
        var alerts = new ArrayList<Object>();
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(alerts::add));
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.safari_sparkling"), events::add);
        settings.set(MARK, "off");
        chat(CATCH);
        var rare = tag(7, "SPARKLING Strongarm", 12);
        read(0, rare);
        assertEquals("Strongarm · 12 m", card().sparkling());
        assertFalse(((Shape.Outline) marks().getFirst()).throughWalls());
        now = 3100;
        game.ticks(6);
        assertTrue(marks().isEmpty());
        read(0, rare);
        assertEquals(1, alerts.size());
        assertEquals(List.of(Map.of("name", "Strongarm")), events);
        settings.set(SPARKLING, false);
        assertTrue(marks().isEmpty());
    }

    @Test void searchAndLearn() {
        var starts = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.hideyho_hiding"), starts::add);
        read(0);
        chat(FIRST);
        assertEquals(1L, values.get(HIDEYHO_PLACES_KNOWN).orElseThrow());
        chat(HIDE);
        assertEquals("hiding 0s · 20 places left", card().search());
        assertEquals(1, marks().stream().filter(Shape.Beam.class::isInstance).count());
        read(30);
        chat(FOUND);
        assertEquals(2L, values.get(HIDEYHO_PLACES_KNOWN).orElseThrow());
        chat(HIDE);
        assertEquals(Map.of("places_known", 2L), starts.getLast());
        assertTrue(marks().stream().anyMatch(Shape.Beam.class::isInstance));
        settings.set(SPOT_MARK, "outline");
        assertFalse(((Shape.Outline) marks().getFirst()).throughWalls());
        now = 80000;
        game.ticks(6);
        assertEquals("hiding 1m 20s · 21 places left", card().search());
        read(5);
        assertEquals(20L, values.get(HIDEYHO_PLACES_LEFT).orElseThrow());
        read(10, tag(1, "Hideyho", 21));
        assertEquals("in sight · 11 m", card().search());
        assertEquals(2, marks().size());
        chat(FOUND);
        chat("CAPTURE! You found Hideyho, and as a reward he gave you 4x Hideyho Shard!");
        assertEquals(Map.of("reason", "found", "seconds", 80L, "places_checked", 1L), ends.getLast());
        assertEquals(2, ends.size());
        assertEquals(1L, values.get(KINDS_RUN).orElseThrow());
        assertTrue(settings.get(SPOTS_DATA).contains("21.0,"));
        assertTrue(marks().isEmpty());
    }

    private Vec3 next() {
        return marks().stream().filter(Shape.Beam.class::isInstance).map(s -> ((Shape.Beam) s).base()).findFirst().orElseThrow();
    }

    private void walk(Vec3 to) {
        game.accept(new Facts.Entities("Me", to.x(), to.y(), to.z(), List.of()));
    }

    @Test void aFirstSearchWhereHeIsNowhere() {
        walk(new Vec3(0, 70, -20));
        assertTrue(marks().isEmpty());
        assertTrue(values.get(SafariCard.KEY).isEmpty(), "quiet at arrival");
        chat(HIDE);
        assertEquals(20L, values.get(HIDEYHO_PLACES_LEFT).orElseThrow());
        assertEquals(0L, values.get(HIDEYHO_PLACES_KNOWN).orElseThrow());
        assertEquals(5, marks().stream().filter(Shape.Outline.class::isInstance).count());
        var stops = new HashSet<Vec3>();
        while (values.get(HIDEYHO_PLACES_LEFT).orElseThrow() > 0) {
            assertTrue(stops.add(next()) && stops.size() <= 20);
            walk(next());
        }
        assertTrue(marks().isEmpty());
        assertEquals("hiding 0s", card().search());
        assertEquals("", settings.get(SPOTS_DATA));
        chat(FOUND);
        assertEquals(Map.of("reason", "found", "seconds", 0L, "places_checked", 20L), ends.getLast());
        assertEquals(1L, values.get(HIDEYHO_PLACES_KNOWN).orElseThrow());
        assertEquals(1, settings.get(SPOTS_DATA).split(";").length, "only the own find is saved");
    }

    @Test void aWarpEndsTheSearchAndTheNextOneStartsAfresh() {
        String profile = "11111111-1111-1111-1111-111111111111";
        game.warp("mini2", "safari", "Apple", profile);
        walk(new Vec3(0, 70, -20));
        chat(HIDE);
        walk(next());
        assertEquals(19L, values.get(HIDEYHO_PLACES_LEFT).orElseThrow());
        game.warp("mini3", "safari", "Apple", profile);
        walk(new Vec3(0, 70, -20));
        assertTrue(marks().isEmpty());
        assertEquals("left", ends.getLast().get("reason"));
        chat(HIDE);
        assertEquals(20L, values.get(HIDEYHO_PLACES_LEFT).orElseThrow());
    }

    @Test void otherEndingsAndScope() {
        read(0);
        chat(HIDE);
        chat("LOOT SHARE! You received 2x Hideyho Shards for assisting Blue!");
        assertEquals("shared", ends.getLast().get("reason"));
        chat(HIDE);
        now = 300000;
        game.ticks(6);
        assertEquals("timeout", ends.getLast().get("reason"));
        chat(HIDE);
        location("hub");
        assertEquals("left", ends.getLast().get("reason"));
        for (String mode : List.of("hub", "foraging_2")) {
            location(mode);
            chat(HIDE);
            chat(CATCH);
            read(0, tag(1, "Strongarm", 5));
            assertTrue(marks().isEmpty());
            assertTrue(values.get(CAPTURES_RUN).isEmpty());
            assertTrue(values.get(HIDEYHO_SEARCHING).isEmpty());
        }
    }

    @Test void serverTransferOnSameIsland() {
        read(0, tag(1, "Strongarm", 6));
        chat(CATCH);
        chat("Profile ID: 11111111-1111-1111-1111-111111111111");
        assertEquals(1L, values.get(CAPTURES_RUN).orElseThrow());
        chat(HIDE);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "safari", null));
        assertEquals("left", ends.getLast().get("reason"));
        assertEquals(0L, values.get(CAPTURES_RUN).orElseThrow());
        assertTrue(marks().isEmpty());
    }

    @Test void resetAndDisable() {
        chat("Profile ID: 11111111-1111-1111-1111-111111111111");
        read(0);
        chat(FIRST);
        chat(HIDE);
        read(20);
        chat("CAPTURE! You found Hideyho, and as a reward he gave you a Hideyho Shard!");
        assertEquals("found", ends.getLast().get("reason"));
        chat("Profile ID: 22222222-2222-2222-2222-222222222222");
        assertEquals(0L, values.get(CAPTURES_RUN).orElseThrow());
        assertEquals(2L, values.get(HIDEYHO_PLACES_KNOWN).orElseThrow());
        chat(HIDE);
        read(10, tag(1, "Strongarm", 5));
        assertFalse(marks().isEmpty());
        settings.set(Setting.toggle("foraging.safari.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(marks().isEmpty());
        for (var key : List.of(SafariCard.KEY, CAPTURED, CAPTURES_RUN, KINDS_RUN, NEAREST_NEW,
                NEAREST_NEW_DISTANCE, SPARKLING_NAME, HIDEYHO_SEARCHING, HIDEYHO_SECONDS,
                HIDEYHO_PLACES_LEFT, HIDEYHO_PLACES_KNOWN, HIDEYHO_DISTANCE)) assertTrue(values.get(key).isEmpty());
    }
}
