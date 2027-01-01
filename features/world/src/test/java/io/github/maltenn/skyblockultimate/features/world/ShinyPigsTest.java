package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.ShinyPigs.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ShinyPigsTest {
    private static final String CHARGED = ShinyPigPatterns.CHARGED.examples().getFirst();
    private static final String EXPIRED = ShinyPigPatterns.EXPIRED.examples().getFirst();
    private static final Vec3 PLACE = new Vec3(10, 70, 0);
    private long now = Instant.parse("2027-01-21T10:00:00Z").toEpochMilli();
    private ReplayHarness game;
    private ValuePublisher<SkyblockItem> hand;
    private final List<Map<String, Object>> loot = new ArrayList<>();
    private final Map<Integer, Vec3> pigs = new TreeMap<>(), orbs = new TreeMap<>();
    private int server;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> f.id().equals(Id.of("world.shiny_pigs"))).toList()));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 70, 0)); }
        });
        game.services().triggers().listen(Id.of("world.shiny_pig_looted"), loot::add);
        hand = game.session().values().publish(SkyblockValues.HELD_ITEM);
        warp();
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp() {
        game.warp("mini" + ++server + "A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private void hold(String id, int count) {
        hand.set(new SkyblockItem(id, Optional.empty(), id, List.of(), count, Optional.empty(), "", false, Optional.empty(),
                0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
    }

    private void read() {
        var seen = new ArrayList<SeenEntity>();
        pigs.forEach((id, at) -> {
            seen.add(new SeenEntity(id, SeenEntity.MOB, null, at.x(), at.y(), at.z(), .9, .9));
            seen.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:pig", at.x(), at.y(), at.z(), .9, .9));
            seen.add(new SeenEntity(id + 1000, SeenEntity.NAME_TAG, "SHINY PIG", at.x(), at.y() + 1, at.z(), 0, 0));
        });
        orbs.forEach((id, at) -> seen.add(new SeenEntity(id, SeenEntity.HEAD, "SHINY_ORB", at.x(), at.y(), at.z(), .5, 2,
                PigRuns.ORB_SKIN, 5L)));
        game.accept(new Facts.Entities("Me", 0, 70, 0, seen));
    }

    private void click(int pig) {
        var at = pigs.get(pig);
        // One click may arrive twice.
        for (int i = 0; i < 2; i++) game.kernel().events().post(new EntityUsed(pig, at, List.of(), now));
    }

    private void begin(int pig, Vec3 at) {
        hold("SHINY_ORB", 5);
        pigs.put(pig, at);
        read();
        click(pig);
        orbs.put(pig + 500, at);
        now += 200;
        read();
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void pass(int seconds) {
        for (int i = 0; i < seconds * 2; i++) {
            now += 500;
            read();
            game.ticks(10);
        }
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private List<String> labels() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).toList();
    }

    private Optional<ShinyPigCard> card() { return game.session().values().get(CARD); }

    @Test
    void backToTheOrb() {
        assertTrue(card().isEmpty());
        begin(1, PLACE);
        pigs.put(1, PLACE.add(8, 0, 0));
        pass(10);
        assertEquals(List.of("Orb 1m 20s"), labels());
        assertTrue(game.services().worldShapes().tagged().getFirst().living(), "no look shows the pig through walls");
        assertEquals(8, card().orElseThrow().pigs().getFirst().metres());
        var lines = shapes().stream().filter(Shape.Line.class::isInstance).map(Shape.Line.class::cast).toList();
        assertEquals(new Vec3(10, 71.5, 0), lines.getFirst().to());
        assertTrue(lines.getLast().to().x() > 18, "the side to hit from is behind the pig");
        assertTrue(shapes().stream().noneMatch(s -> s instanceof Shape.Outline o && o.throughWalls()
                || s instanceof Shape.Line l && l.throughWalls()), "nothing hidden is shown");
        pass(66);
        assertEquals(List.of("world.shiny_pigs line: Shiny Pig: 15s left"), game.said());
        chat(CHARGED);
        assertEquals(List.of("Loot"), labels());
        pass(20);
        assertEquals(1, game.said().size(), "a full orb is not about to be lost for us");
        game.prices().lowestBin("ENCHANTMENT_HARVESTING_6", 4000);
        chat(ShinyPigPatterns.LOOTED.examples().getLast());
        assertEquals(19_500L, loot.getFirst().get("coins"));
        assertEquals(23_500L, loot.getFirst().get("value"));
        assertEquals(18_500L, game.session().values().get(PROFIT).orElseThrow());
        assertTrue(card().isEmpty() && shapes().isEmpty());
    }

    @Test
    void anotherPlayersOrbIsNotOurs() {
        orbs.put(900, PLACE);
        hold("SHINY_ORB", 5);
        pigs.put(1, PLACE);
        read();
        click(1);
        pass(4);
        assertTrue(card().isEmpty(), "that orb was there before the click");
        click(1);
        hold("SHINY_ORB", 4);
        pass(4);
        assertEquals(1, card().orElseThrow().pigs().size(), "one orb fewer: Hypixel took it, even without a stand");
    }

    @Test
    void twoPigs() {
        begin(1, PLACE);
        now += 20_000;
        begin(2, PLACE.add(0, 0, 20));
        pigs.put(1, PLACE.add(9, 0, 0));
        read();
        assertEquals(List.of("Orb 1m 10s", "Orb 1m 30s"), labels());
        chat(CHARGED);
        assertEquals(List.of("Orb 1m 10s", "Loot"), labels(), "the pig beside its orb");
        chat(ShinyPigPatterns.LOOTED.examples().getFirst());
        assertEquals(List.of("Orb 1m 10s"), labels());
        chat(EXPIRED);
        assertTrue(card().isEmpty());
    }

    @Test
    void theTimeIsLearned() {
        begin(1, PLACE);
        now += 120_000;
        chat(EXPIRED);
        pigs.clear();
        orbs.clear();
        begin(2, PLACE);
        assertEquals(List.of("Orb 2m"), labels());
        warp();
        assertTrue(card().isEmpty() && shapes().isEmpty());
        pigs.clear();
        orbs.clear();
        begin(3, PLACE);
        assertEquals(List.of("Orb 2m"), labels());
    }

    @Test
    void aPigFromBeforeTheProfileIdStays() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini9Z", "SKYBLOCK", null, "hub", null));
        begin(1, PLACE);
        assertEquals(List.of("Orb 1m 30s"), labels());
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        assertEquals(List.of("Orb 1m 30s"), labels(), "the id comes seconds after a warp");
        chat(CHARGED);
        chat(ShinyPigPatterns.LOOTED.examples().getLast());
        assertEquals(1, game.kernel().services().get(Trackers.class).tracker(Id.of("shiny_pigs")).total("orbs"),
                "one orb is paid once");
    }

    @Test
    void aFullOrbDoesNotTeachTheTime() {
        begin(1, PLACE);
        chat(CHARGED);
        now += 120_000;
        chat(EXPIRED);
        pigs.clear();
        orbs.clear();
        begin(2, PLACE);
        assertEquals(List.of("Orb 1m 30s"), labels());
    }

    @Test
    void thePigPet() {
        begin(1, PLACE);
        assertEquals(List.of(), game.said(), "nobody is told about a pet they do not have");
        var events = game.kernel().events();
        String profile = "00000000-0000-0000-0000-000000000001";
        var history = game.kernel().services().get(PetHistory.class);
        events.post(PetReading.identity("Pig", 89, false));
        history.remember(profile, PetReading.identity("Pigman", 100, false));
        begin(2, PLACE.add(0, 0, 20));
        assertEquals(List.of("world.shiny_pigs line: Your Pig pet is not out"), game.said());
        warp();
        pigs.clear();
        orbs.clear();
        begin(3, PLACE);
        assertEquals(1, game.said().size(), "once in ten minutes, also after a warp");
        now += 700_000;
        history.remember(profile, PetReading.identity("Pig", 89, false));
        begin(4, PLACE.add(0, 0, 40));
        assertEquals(1, game.said().size());
    }

    @Test
    void quietAwayFromPigs() {
        hold("ASPECT_OF_THE_END", 1);
        pigs.put(1, PLACE);
        read();
        click(1);
        pass(4);
        assertTrue(card().isEmpty());
        chat(CHARGED);
        chat(EXPIRED);
        assertTrue(card().isEmpty());
        // A pig from before the mod was on still costs its orb.
        chat(ShinyPigPatterns.LOOTED.examples().get(2));
        assertEquals(-5000L, game.session().values().get(PROFIT).orElseThrow());
        assertEquals(1, game.kernel().services().get(Trackers.class).tracker(Id.of("shiny_pigs")).total("pigs"));
    }

    @Test
    void theSurePrize() {
        game.kernel().settings().set(BEFORE, 990L);
        begin(1, PLACE);
        assertEquals("Crest", card().orElseThrow().prize());
        assertEquals(10, card().orElseThrow().left());
        chat(ShinyPigPatterns.LOOTED.examples().getFirst());
        begin(2, PLACE.add(0, 0, 9));
        assertEquals("Talisman", card().orElseThrow().prize());
        assertEquals(1009, card().orElseThrow().left());
    }

    @Test
    void rewards() {
        var both = PigLoot.read("+19,500 Coins, and 16x Enchanted Potato");
        assertEquals(19_500, both.coins());
        assertEquals(Map.of("Enchanted Potato", 16L), both.items());
        assertEquals(new PigLoot(0, 1000, Map.of()), PigLoot.read("+1,000 Foraging XP"));
        // The Bazaar sells Looting under a newer id.
        assertEquals(50_000, PigLoot.worth("Looting VI", new FixedPrices().bazaar("ENCHANTMENT_LOOTING_NEW_6", 50_000, 50_000))
                .orElseThrow());
        var catalog = new PatternCatalog();
        for (var pattern : ShinyPigPatterns.ALL) {
            catalog.observed("SkyHanni PigFeaturesApi.kt", pattern);
            for (String example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
                assertFalse(pattern.anchor().isPresent()
                        && catalog.compiled(pattern).matcher("Party > A: " + example).matches());
            }
        }
    }
}
