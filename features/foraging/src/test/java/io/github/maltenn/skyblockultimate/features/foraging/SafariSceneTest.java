package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.SafariHelper.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Next;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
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

/** The encounters of a Safari visit, from the chat, the inventory and what is in sight. */
class SafariSceneTest {
    private static final String APPLE = "11111111-1111-1111-1111-111111111111";
    private static final String CANDLE = "You used the Soothing Incense to light the candle! ";
    private static final String SUMMONED = "Your ritual summoned a Doomspiral into this world. Stay still.";
    private static final String REMINDER = "Give the Safari Manager your ticket, or you are sent out";

    /** Places with a clear line to them. */
    private final Set<Vec3> seen = new HashSet<>();
    /** Blocks the look at them ends on. */
    private final Set<Vec3> standing = new HashSet<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Vec3 feet = new Vec3(-49.5, 68, 22.5);
    private String biome = "hypixel:torrhus";
    private boolean loaded = true;
    private long now = 1_000_000;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream()
                .filter(f -> Set.of("foraging.safari", "foraging.shards").contains(f.id().value())).toList()));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(SafariHelper.THING_MARK, "name");
        game.kernel().settings().set(SafariHelper.SPOT_MARK, "both");
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public Optional<String> biome() { return Optional.ofNullable(biome); }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public List<VisibleBlock> near(Set<String> ids, int radius) { return List.of(); }
            @Override public boolean shown(Vec3 point) { return loaded; }
            @Override public Optional<PathHit> pathHit(List<Vec3> points) {
                Vec3 block = points.getLast().add(-.5, -.5, -.5);
                if (standing.contains(block)) return Optional.of(new PathHit(0, points.getLast(), block));
                return seen.contains(points.getLast()) ? Optional.empty()
                        : Optional.of(new PathHit(0, points.getFirst(), points.getFirst()));
            }
        });
        game.services().shareOffers().setKey("G");
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.warp("mini1A", "safari", "Apple", APPLE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void in(String next, Vec3 at) {
        biome = "hypixel:" + next;
        feet = at;
        pass(250);
    }

    private void pass(long millis) {
        for (long left = millis; left > 0; left -= 250) {
            now += 250;
            game.ticks(5);
        }
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(entities)));
    }

    private void carry(String... idAndName) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (int i = 0; i < idAndName.length; i += 2) slots.put(i, item(idAndName[i], idAndName[i + 1]));
        game.kernel().events().post(new InventorySnapshot(slots));
        pass(250);
    }

    private static SkyblockItem item(String id, String name) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), 1, Optional.empty(), "", false, Optional.empty(),
                0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private SeenEntity body(int id, String type, double x) {
        return new SeenEntity(id, SeenEntity.BODY, type, x, feet.y(), feet.z(), 1, 1, "", null);
    }

    private SeenEntity tag(int id, String text, double x) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, text, x, feet.y() + 1, feet.z(), .5, 2);
    }

    private String todo() { return values.get(SafariCard.KEY).map(SafariCard::todo).orElse(null); }
    private String trade() { return values.get(SafariCard.KEY).map(SafariCard::trade).orElse(null); }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    private List<String> labels() {
        return marks().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text())
                .filter(text -> !text.isEmpty()).toList();
    }

    private void nothingThroughWalls() {
        for (var shape : marks()) {
            if (shape instanceof Shape.Outline o) assertFalse(o.throughWalls());
            if (shape instanceof Shape.Label l) assertFalse(l.throughWalls());
        }
    }

    @Test void doomspiralFromTheFirstCandleToItsRetreat() {
        in("haunted", new Vec3(0, 60, -50));
        assertNull(todo());
        chat(CANDLE + "You begin to feel uneasy.");
        assertEquals("1 of 4 candles lit", todo());
        chat(CANDLE + "Are you sure you wish to continue?");
        assertEquals("3 of 4 candles lit", todo(), "somebody else lit the second");
        chat(SUMMONED);
        chat("Something stirs in the Haunted Biome...");
        assertEquals("Doomspiral: catch in 7s", todo());
        now += 1000;
        read(body(5, "minecraft:warden", 6));
        pass(250);
        assertEquals("Doomspiral: catch in 7s", todo(), "it rises from when it is there");
        assertEquals(List.of("Catch in 7s"), labels());
        pass(6000);
        assertEquals(List.of("Catch in 1s"), labels());
        assertFalse(game.said().toString().contains("Catch the Doomspiral now"));
        pass(750);
        assertEquals(List.of("Catch now"), labels());
        assertTrue(game.said().toString().contains("Catch the Doomspiral now"));
        chat("The Doomspiral escaped your Critter Capsule!");
        assertEquals("Doomspiral: enraged, break the sensors", todo());
        pass(3000);
        chat("The Doomspiral is enraged and can't be caught right now!");
        pass(3000);
        assertEquals(List.of("Enraged, break the sensors"), labels(), "the line starts it again");
        pass(2000);
        assertEquals("Doomspiral: catch now", todo());
        nothingThroughWalls();
        chat("The Doomspiral retreats back underground...");
        assertNull(todo());
        assertEquals(List.of(), labels());
    }

    @Test void othersCatchItToo() {
        in("haunted", new Vec3(0, 60, -50));
        chat("Something stirs in the Haunted Biome...");
        assertNotNull(todo());
        chat("LOOT SHARE! You received a Doomspiral Shard from Finch catching a Doomspiral!");
        assertNull(todo());
    }

    @Test void gemsThenGemzies() {
        in("cavern", new Vec3(-140, 61, 0));
        assertEquals("5 walls", todo());
        carry("LIME_GEM", "Lime Gem");
        assertEquals("Lime Gem to place · 5 walls", todo(), "a partner may have placed the others");
        carry("LIME_GEM", "Lime Gem", "ORANGE_GEM", "Orange Gem");
        assertEquals("Lime, Orange Gems to place · 5 walls", todo());
        chat("You placed the Lime Gem on its podium!");
        assertEquals("Orange Gem to place · 5 walls", todo());
        carry("SKYBLOCK_MENU", "SkyBlock Menu");
        assertEquals("5 walls", todo());
        chat("A rumbling sound can be heard, and the door at the back of the chamber opens...");
        assertEquals("3 Gemzies out · 5 walls", todo());
        chat("CAPTURE! You caught a Gemzie and gained a Gemzie Shard!");
        pass(5000);
        chat("LOOT SHARE! You received a Gemzie Shard from Finch catching a Gemzie!");
        assertEquals("1 Gemzie out · 5 walls", todo());
        in("forest", feet);
        assertNull(todo(), "only the biome you are in");
    }

    @Test void wallsCountAsBrokenOnlyOnceSeen() {
        in("icy", new Vec3(-104, 79, -85));
        assertEquals("3 ice walls", todo());
        assertEquals(List.of("Ice wall"), labels());
        nothingThroughWalls();
        standing.add(new Vec3(-104, 80, -95));
        pass(250);
        assertEquals("3 ice walls", todo());
        standing.clear();
        seen.add(new Vec3(-103.5, 80.5, -94.5));
        seen.add(new Vec3(-108.5, 89.5, -26.5));
        pass(250);
        assertEquals("2 ice walls", todo(), "the other clear place is too far to be seen");
        assertEquals(List.of(), labels());
        seen.clear();
        pass(250);
        assertEquals("2 ice walls", todo(), "it stays broken");
        chat("CAPTURE! You caught a Troodon and gained a Troodon Shard!");
        assertNull(todo());
        chat("You hear the sound of massive footsteps echoing through the Icy Biome... What could it be?");
        assertEquals("Wumpa in its cave", todo());
        chat("The Wumpa has awoken.");
        assertEquals("Wumpa awake", todo());
        chat("The Wumpa is enraged and can't be caught right now!");
        assertEquals("Wumpa enraged", todo());
        pass(6000);
        assertEquals("Wumpa awake", todo());
        chat("The cave opens up again...");
        assertNull(todo());
    }

    @Test void aPlaceNeverSeenStandingIsNoBrokenWall() {
        in("icy", new Vec3(-104, 79, -85));
        seen.add(new Vec3(-103.5, 80.5, -94.5));
        pass(250);
        assertEquals("3 ice walls", todo(), "the wall may stand beside the listed block");
        assertEquals(List.of(), labels(), "nothing is there to mark");
        seen.clear();
        standing.add(new Vec3(-104, 80, -95));
        pass(250);
        assertEquals(List.of("Ice wall"), labels());
    }

    @Test void aWallInGroundThatIsNotThereIsNotBroken() {
        in("icy", new Vec3(-104, 79, -85));
        standing.add(new Vec3(-104, 80, -95));
        pass(250);
        standing.clear();
        seen.add(new Vec3(-103.5, 80.5, -94.5));
        loaded = false;
        pass(250);
        assertEquals("3 ice walls", todo(), "a part of the world that is not there looks like air");
        loaded = true;
        pass(250);
        assertEquals("2 ice walls", todo());
    }

    @Test void moundsCountOnceSeen() {
        in("cavern", new Vec3(-140, 61, 0));
        var one = new SeenEntity(1, SeenEntity.ITEM_DISPLAY, SafariBodies.MOUND, -138, 61, 0, 0, 0);
        var two = new SeenEntity(2, SeenEntity.ITEM_DISPLAY, SafariBodies.MOUND, -130, 61, 0, 0, 0);
        read(one, two);
        pass(250);
        assertEquals("5 walls", todo(), "both behind a wall");
        seen.add(new Vec3(-138, 61, 0));
        pass(250);
        assertEquals("5 walls · 1 mound seen", todo());
        seen.clear();
        read(two);
        pass(250);
        assertEquals("5 walls · 1 mound seen", todo(), "nobody saw it go");
        seen.add(new Vec3(-138, 61, 0));
        pass(250);
        assertEquals("5 walls", todo());
    }

    @Test void theBrotherBesideAScrappyTellsItsFood() {
        in("cavern", new Vec3(-140, 61, 0));
        read(body(1, ScrappyMeals.BODY, -138), tag(2, "[NPC] Hunter Reeves", -136), body(3, ScrappyMeals.BODY, -120),
                tag(4, "Hunter Luigi", -110));
        pass(250);
        assertEquals(List.of("Eats Wholesale Wheat"), labels(), "Luigi stands too far from the other");
        nothingThroughWalls();
        int without = ((Shape.Label) marks().getLast()).argb();
        carry("WHOLESALE_WHEAT", "Wholesale Wheat");
        assertNotEquals(without, ((Shape.Label) marks().getLast()).argb());
        read(body(1, ScrappyMeals.BODY, -138), tag(5, "\uE087 Scrappy", -138));
        pass(250);
        assertEquals(List.of("Eats Wholesale Wheat"), labels(), "once, over its name");
        settings.set(SCRAPPY_FOOD, false);
        assertEquals(List.of(), labels());
    }

    @Test void aTradeComesBackWithItsItem() {
        in("forest", new Vec3(0, 70, 40));
        read(tag(9, "Hunter Billy", 4));
        chat("[NPC] Hunter Billy: I found this really cool Snoozle Shard on the floor around here.");
        assertNull(trade());
        chat("[NPC] Hunter Billy: I'll trade it to you in exchange for a Purple Gem.");
        assertEquals("Snoozle Shard for Purple Gem · Billy 4 m", trade());
        assertEquals(Optional.of("Hunter Billy (Forest 4 71 40): Snoozle Shard for Purple Gem"),
                game.services().shareOffers().next().map(Next::text));
        pass(61_000);
        assertNull(trade(), "nothing to do about it now");
        carry("PURPLE_GEM", "Purple Gem");
        assertEquals("Snoozle Shard for Purple Gem · Billy 4 m", trade());
        carry("PURPLE_GEM", "Purple Gem", "YOGI_BERRY", "Yogi Berry");
        assertEquals(1, game.said().stream().filter(a -> a.contains("Hunter Billy gives a Snoozle Shard")).count());
        chat("You received a Billygoat Shard!");
        assertNotNull(trade());
        chat("You received a Snoozle Shard!");
        assertNull(trade());
    }

    @Test void aHunterWhoRepeatsHimselfIsNoNews() {
        in("forest", new Vec3(0, 70, 40));
        for (int talk = 0; talk < 3; talk++) {
            chat("[NPC] Hunter Billy: I found this really cool Snoozle Shard on the floor around here.");
            chat("[NPC] Hunter Billy: I'll trade it to you in exchange for a Purple Gem.");
            carry("PURPLE_GEM", "Purple Gem");
            carry("SKYBLOCK_MENU", "SkyBlock Menu");
            now += 1000;
        }
        assertEquals(1, game.said().stream().filter(a -> a.contains("Hunter Billy gives a Snoozle Shard")).count());
        pass(121_000);
        assertEquals(Optional.empty(), game.services().shareOffers().next().map(Next::text));
        chat("[NPC] Hunter Billy: I found this really cool Snoozle Shard on the floor around here.");
        chat("[NPC] Hunter Billy: I'll trade it to you in exchange for a Purple Gem.");
        assertTrue(game.services().shareOffers().next().map(Next::text).orElse("").contains("Snoozle Shard for Purple Gem"));
    }

    @Test void remindsOfTheTicketOnce() {
        carry("SKYBLOCK_MENU", "SkyBlock Menu");
        pass(14_000);
        assertFalse(game.said().toString().contains(REMINDER));
        pass(10_000);
        assertEquals(1, game.said().stream().filter(a -> a.contains(REMINDER)).count());
        game.warp("mini2B", "safari", "Apple", APPLE);
        pass(5000);
        carry("CRITTER_CAPSULE", "Critter Capsule");
        pass(20_000);
        assertEquals(1, game.said().stream().filter(a -> a.contains(REMINDER)).count(), "the capsules came");
    }

    @Test void noReminderOnTheWay() {
        carry("SKYBLOCK_MENU", "SkyBlock Menu");
        in("forest", new Vec3(0, 70, 40));
        pass(20_000);
        assertFalse(game.said().toString().contains(REMINDER));
    }

    @Test void aWarpForgetsTheVisit() {
        in("haunted", new Vec3(0, 60, -50));
        chat(SUMMONED);
        assertNotNull(todo());
        game.warp("mini3C", "safari", "Apple", APPLE);
        pass(500);
        assertNull(todo());
    }
}
