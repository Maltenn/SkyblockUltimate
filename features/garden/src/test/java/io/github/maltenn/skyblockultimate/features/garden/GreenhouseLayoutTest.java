package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class GreenhouseLayoutTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    /** Plot 3, one to the east of the Barn: its beds start at 91, 74, -5. */
    private static final Vec3 BEDS = new Vec3(91, 74, -5);
    private ReplayHarness game;
    private Values values;
    private long now = 1_000_000;
    private Vec3 feet = BEDS.add(-1, 0, 5);
    /** Wheat at 0,0 and 1,0, Ashwreath at 3,0, and a Dustgrain should grow at 9,9. */
    private String clipboard = GreenhouseCodeTest.code("0,h|j|" + GreenhouseCodeTest.grid(Map.of(0, "a", 1, "a", 3, "b", 99, "A")));
    private final List<Map<String, Object>> done = new ArrayList<>();
    private final Map<Vec3, String> blocks = new HashMap<>();
    private final List<SeenEntity> stands = new ArrayList<>();
    private EditList opened;

    @BeforeEach void setup(@TempDir Path folder) {
        var garden = new GeneratedModule().modules().iterator().next();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(garden.id(), garden.dependsOn(),
                garden.features().stream().filter(f -> f.id().equals(Id.of("garden.greenhouse_layout"))).toList()));
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().modCommands().installClipboard(() -> clipboard, s -> clipboard = s);
        game.services().installListEditor(list -> {
            opened = list;
            return true;
        });
        game.services().triggers().listen(GreenhouseLayout.DONE, done::add);
        arrive("1A", "garden");
        now += 10_000;
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void arrive(String server, String island) {
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.warp("mini" + server, island, "Apple", PROFILE).ticks(2);
    }

    private String say(String input) {
        return game.services().modCommands().run("greenhouse " + input).text();
    }

    private void look() {
        var ids = new ArrayList<String>();
        for (int z = 0; z < 10; z++) for (int x = 0; x < 10; x++) ids.add(blocks.getOrDefault(new Vec3(x, 0, z), "minecraft:air"));
        var rows = new ArrayList<>(stands);
        rows.add(AreaFact.encode(new BlockArea(BEDS, 10, 1, 10, ids)));
        game.ticks(10);
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), rows)).ticks(10);
    }

    private void stand(int id, String name, int x, int z) {
        stands.add(new SeenEntity(id, SeenEntity.HEAD, "texture:" + "ab".repeat(32), BEDS.x() + x + .5, 72.6, BEDS.z() + z + .5, .5, 1.9, null, null));
        stands.add(new SeenEntity(id, SeenEntity.HEAD_NAME, name, 0, 0, 0, 0, 0));
    }

    private void hold(String id) {
        game.kernel().events().post(new InventorySnapshot(Map.of(0, item(id, 1))));
    }

    private static SkyblockItem item(String id, int count) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), count, Optional.empty(), "", false, Optional.empty(), 0, 0,
                false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private <T extends Shape> List<T> shapes(Class<T> type) {
        return game.services().worldShapes().shapes().stream().filter(type::isInstance).map(type::cast).toList();
    }

    private List<String> labels() {
        return shapes(Shape.Label.class).stream().map(Shape.Label::text).toList();
    }

    private Optional<Long> left() {
        return values.get(GreenhouseLayout.LEFT);
    }

    @Test
    void showsWhatIsMissingUntilItIsPlanted() {
        look();
        assertTrue(game.services().worldShapes().shapes().isEmpty(), "quiet until something is pasted");
        assertEquals("3 crops for 1 Dustgrain. Shown in plot 3", say("paste"));
        look();
        look();
        assertEquals(Optional.of(3L), left());
        var wheat = shapes(Shape.Ghost.class).getFirst();
        assertEquals("minecraft:wheat[age=7]", wheat.state());
        assertEquals(List.of(BEDS, BEDS.add(1, 0, 0)), wheat.corners());
        assertEquals(List.of(BEDS.add(3, 0, 0)), shapes(Shape.GhostHead.class).getFirst().corners());
        assertEquals(Set.of("Dustgrain", "Wheat Seeds"), Set.copyOf(labels()), "the mutation's place and the nearest crop");

        blocks.put(new Vec3(0, 0, 0), "minecraft:wheat");
        stand(5, "Ashwreath", 3, 0);
        look();
        assertEquals(Optional.of(1L), left());
        assertTrue(shapes(Shape.GhostHead.class).isEmpty());
        assertEquals(List.of(), done);

        blocks.put(new Vec3(1, 0, 0), "minecraft:wheat");
        look();
        assertEquals(Optional.empty(), left());
        assertEquals(1, done.size());
        assertEquals(List.of("garden.greenhouse_layout line: Greenhouse layout planted"), game.said());
        assertEquals(List.of("Dustgrain"), labels(), "it still has to grow");
        stand(6, "Dustgrain", 9, 9);
        look();
        assertEquals(List.of(), game.services().worldShapes().shapes(), "the grown mutation is what was wanted");
        assertEquals("Planted 3/3, 1/1 grown", say(""));
    }

    @Test
    void comesWithALayoutForEveryMutation() {
        var gloomgourd = GreenhouseReady.ALL.get("GLOOMGOURD");
        assertEquals(GreenhouseShelf.summary(gloomgourd) + ". Shown in plot 3", say("show gloomgourd"));
        look();
        look();
        assertEquals(Optional.of((long) gloomgourd.plants().values().stream().mapToInt(i -> i).sum()), left());
        assertTrue(say("show veil").startsWith("Put mycelium where it grows. "));
        assertEquals("Lonelily: Grows with nothing in the 8 slots around it", say("show lonelily"));
        assertTrue(say("show").contains("/sbu greenhouse show gloomgourd"));
        clipboard = GreenhouseCodeTest.code("0|j|" + GreenhouseCodeTest.grid(Map.of(0, "a", 1, "a", 99, "A")));
        say("paste Gloomgourd");
        assertEquals("Gloomgourd: 2 crops for 1 Dustgrain. Shown in plot 3", say("show gloomgourd"), "the player's own comes first");
    }

    @Test
    void veilshroomNeedsBothMushrooms() {
        say("show veilshroom");
        var red = GreenhouseReady.ALL.get("VEILSHROOM").spots().stream().filter(s -> s.crop().name().equals("Red Mushroom")).findFirst().orElseThrow();
        stand(5, "Brown Mushroom", red.x(), red.z());
        look();
        look();
        assertTrue(labels().contains("Should be Red Mushroom"), labels().toString());
    }

    @Test
    void namesWrongCropsAndMutationSpotsThatAreTaken() {
        say("paste");
        blocks.put(new Vec3(3, 0, 0), "minecraft:carrots");
        stand(7, "Choconut", 9, 9);
        look();
        look();
        assertTrue(labels().containsAll(List.of("Should be Ashwreath", "Keep free")), labels().toString());
        assertEquals("Planted 0/3, 2 wrong, 0/1 grown", say(""));
    }

    @Test
    void aWarpIsNoNewsAndKeepsTheLayout() {
        say("paste");
        look();
        look();
        blocks.put(new Vec3(0, 0, 0), "minecraft:wheat");
        blocks.put(new Vec3(1, 0, 0), "minecraft:wheat");
        arrive("2B", "hub");
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertEquals("Bring 2 Wheat Seeds, 1 Ashwreath", say("need"), "as the beds were last seen");
        arrive("3C", "garden");
        look();
        look();
        assertTrue(game.services().worldShapes().shapes().isEmpty(), "stands come in after the ground");
        now += 3000;
        look();
        assertEquals(Optional.of(1L), left());
        stand(5, "Ashwreath", 3, 0);
        look();
        assertEquals(Optional.empty(), left());
        assertEquals(List.of(), done, "a late stand was not planted just now");
        assertEquals(List.of(), game.said());
    }

    @Test
    void aPlotTeleportIsNoNews() {
        say("paste");
        look();
        look();
        assertEquals(Optional.of(3L), left());
        var beds = feet;
        feet = new Vec3(0, 74, 0);
        look();
        assertEquals(Optional.empty(), left(), "away from the beds");
        now += 60_000;
        blocks.put(new Vec3(0, 0, 0), "minecraft:wheat");
        blocks.put(new Vec3(1, 0, 0), "minecraft:wheat");
        feet = beds;
        look();
        look();
        assertTrue(game.services().worldShapes().shapes().isEmpty(), "stands come in after the ground");
        now += 3000;
        look();
        assertEquals(Optional.of(1L), left());
        stand(5, "Ashwreath", 3, 0);
        look();
        assertEquals(Optional.empty(), left());
        assertEquals(List.of(), done, "a late stand was not planted just now");
        assertEquals(List.of(), game.said());
    }

    @Test
    void eachPlotHasItsOwnAndAPasteElsewhereWaits() {
        feet = new Vec3(0, 74, 0);
        assertTrue(say("paste").endsWith("use /sbu greenhouse here"));
        feet = BEDS.add(40, 0, 5);
        assertTrue(say("here").endsWith("use /sbu greenhouse here"), "too far from the beds");
        feet = BEDS.add(5, 0, 5);
        assertTrue(say("here").endsWith("plot 3"));
        feet = feet.add(0, 0, 96);
        look();
        look();
        assertEquals(Optional.empty(), left(), "the plot to the south has none");
        assertTrue(say("hide").startsWith("Stand by"));
        feet = feet.add(0, 0, -96);
        look();
        now += 3000;
        look();
        assertEquals(Optional.of(3L), left());
        assertTrue(say("right").startsWith("Turned. "));
        look();
        look();
        assertEquals(List.of(BEDS.add(9, 0, 0), BEDS.add(9, 0, 1)), shapes(Shape.Ghost.class).getFirst().corners());
        assertTrue(say("hide").startsWith("Layout hidden"));
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void countsWhatThePlayerCarries() {
        say("paste");
        look();
        look();
        hold("SEEDS");
        assertEquals("Bring 1 Wheat Seeds, 1 Ashwreath", say("need"));
        game.kernel().events().post(new InventorySnapshot(Map.of(0, item("SEEDS", 5), 9, item("ASHWREATH", 1))));
        assertEquals("You have everything", say("need"));
    }

    @Test
    void savesShowsAndEditsLayouts() {
        assertFalse(say("show xyz").contains("Saved"));
        assertEquals("Ash: 3 crops for 1 Dustgrain. Shown in plot 3", say("paste Ash;="));
        clipboard = GreenhouseCodeTest.code("0||" + GreenhouseCodeTest.grid(Map.of(0, "a")));
        say("paste Wheat");
        assertTrue(say("show nothing").endsWith(". Saved: Ash, Wheat"));
        assertTrue(say("show ash").startsWith("Ash: 3 crops"));
        assertEquals("", say("edit"));
        assertEquals(List.of("Ash", "Wheat"), opened.entries().stream().map(EditList.Entry::name).toList());
        assertThrows(IllegalArgumentException.class, () -> opened.set("0", "name", "wheat"));
        opened.set("0", "name", "Dust");
        assertEquals("1", opened.move("0", 1));
        assertEquals(List.of("Wheat", "Dust"), opened.entries().stream().map(EditList.Entry::name).toList());
        opened.remove("0");
        assertTrue(say("show dust").startsWith("Dust: 3 crops"));
        game.kernel().services().get(Settings.class).set(GreenhouseLayout.SAVED, "=;a=;b=zzz;c=00101;c=00101;C=xx;§;=00101");
        assertEquals(1, opened.entries().size(), "damaged entries are left out");
    }

    @Test
    void aBadPasteChangesNothing() {
        say("paste");
        look();
        look();
        clipboard = "visit my shop";
        assertTrue(say("paste").startsWith("No layout there"));
        clipboard = "";
        assertTrue(say("paste").startsWith("Copy a layout"));
        look();
        assertEquals(Optional.of(3L), left());
    }
}
