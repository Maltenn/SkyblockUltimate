package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WarpSuggestTest {
    private static final Id CARD = Id.of("world.warp_suggest");
    private static final Vec3 START = new Vec3(200.5, 70.5, -30.5);
    private final List<Map<String, Object>> learned = new ArrayList<>();
    private final List<Map<String, Object>> suggested = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Vec3 feet = START;
    private long now;
    private int samples;

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        settings.set(WarpSuggest.HUD, true);
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(WarpSuggest.SUGGESTED, suggested::add);
        triggers.listen(WarpSuggest.WARP_LEARNED, learned::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() {
                samples++;
                return Optional.ofNullable(feet);
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "hub");
        // Only what a test teaches, unless it asks for the landings that come with the mod.
        settings.set(WarpSuggest.IGNORE, BUNDLED);
    }

    private static final String BUNDLED = "hub,museum,elizabeth,taylor,carnival,stonks,wiz";

    @AfterEach
    void clean() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().stream().noneMatch(line -> line.startsWith("chat ")));
    }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 " + server))));
    }

    private Optional<TextInputs.Hint> type(String text) {
        return game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, text, List.of(), -1));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void menu(String name, String status) {
        game.accept(new Facts.MenuOpened(1, GameText.of(name), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(2, "minecraft:paper", null, 1,
                GameText.of("Castle"), List.of(GameText.of(status), GameText.of("/warp castle"))))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void learnCastle() {
        int before = samples;
        assertTrue(type("/warp castle").isEmpty());
        assertEquals(before, samples);
        game.ticks(2);
        feet = new Vec3(10.95, 70.1, -30.1);
        game.ticks(2);
        assertTrue(learned.isEmpty());
        feet = new Vec3(11.05, 70.1, -30.1);
        game.ticks(2);
        assertEquals(List.of(Map.of("warp", "castle", "island", "hub", "x", 10, "y", 70, "z", -31,
                "replaced", false)), learned);
        assertEquals(1L, values.get(WarpSuggest.KNOWN).orElseThrow());
        assertFalse(settings.get(WarpSuggest.LEARNED).isEmpty());
        feet = START;
    }

    private void cleared() {
        assertTrue(values.get(WarpSuggest.SUGGESTION).isEmpty());
        assertTrue(values.get(WarpSuggest.SAVING).isEmpty());
        assertTrue(values.get(WarpSuggest.DISTANCE).isEmpty());
        assertFalse(game.hud().widgets().contains(CARD));
        assertTrue(type("/warp").isEmpty());
    }

    @Test
    void readsTheLiveFastTravelMenu() {
        var items = new ArrayList<SlotItem>();
        for (String command : List.of("golem", "moonglade", "torrhus", "lotus", "rift"))
            items.add(new SlotItem(items.size() + 10, "minecraft:player_head", null, 1, GameText.of(command + " - Spawn"),
                    command.equals("rift") ? List.of(GameText.of("/warp rift"), GameText.of("Scroll bought from NPC!"))
                            : List.of(GameText.of("/warp " + command), GameText.of("Click to warp!"))));
        game.accept(new Facts.MenuOpened(1, GameText.of("Fast Travel"), 54));
        game.accept(new Facts.MenuContents(1, items));
        var locks = List.of(values.get(WarpSuggest.LOCKS).orElseThrow().text().split(";"));
        for (String id : List.of("golem", "moonglade", "torrhus", "lotus"))
            assertTrue(locks.contains(id + " UNLOCKED"), locks + " " + id);
        assertTrue(locks.contains("rift LOCKED"), locks.toString());
    }

    @Test
    void partyShareUsesObservedLandingAndOffersOnlyLocalEdits() {
        learnCastle();
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        chat("Party > [MVP+] Alice: boss here 12 70 -31");
        var shapes = game.services().worldShapes().shapes();
        assertEquals(3, shapes.size());
        game.ticks(40);
        assertEquals("castle", values.get(WarpSuggest.SUGGESTION).orElseThrow());
        assertEquals(171L, values.get(WarpSuggest.SAVING).orElseThrow());
        assertEquals(188L, values.get(WarpSuggest.DISTANCE).orElseThrow());
        assertEquals(List.of(Map.of("warp", "castle", "target", "Alice: boss here",
                "saving", 171L, "distance", 188L)), suggested);
        assertTrue(game.hud().widgets().contains(CARD));
        game.hud().previewSize(CARD);
        var hint = type("/warp").orElseThrow();
        assertEquals("Castle · saves 171 m to Alice: boss here", hint.label());
        assertEquals("/warp castle", hint.replacement().orElseThrow());
        assertEquals(hint, type("/travel ca").orElseThrow());
        assertEquals(hint, type("/warp castle").orElseThrow());
        for (String other : List.of("/warp hub", "!vq", "2+2")) assertTrue(type(other).isEmpty());
        assertTrue(game.alerts().isEmpty());
        assertEquals(shapes, game.services().worldShapes().shapes());
        chat("You haven't unlocked this fast travel destination!");
        assertEquals(hint, type("/warp").orElseThrow());
        feet = new Vec3(12, 70, -31);
        game.ticks(10);
        cleared();
    }

    @Test
    void expiryWrongIslandAndServerArrival() {
        type("/warp castle");
        game.ticks(2);
        now = 8000;
        feet = new Vec3(1, 2, 3);
        game.ticks(6);
        assertTrue(learned.isEmpty());
        type("/warp castle");
        location("mini2A", "garden");
        game.ticks(6);
        assertTrue(learned.isEmpty());
        type("/warp garden");
        location("mini3A", "garden");
        game.ticks(4);
        assertEquals("garden", learned.getFirst().get("warp"));
        type("/travel wiz");
        location("mini4A", "hub");
        game.ticks(4);
        assertEquals("wizard_tower", learned.getLast().get("warp"));
    }

    @Test
    void manualLandingRespectsBothMenusRefusalAndSettings() {
        settings.set(WarpSuggest.HUD_LEARNING, true);
        location("mini7A", "dynamic");
        game.services().waypoints().temporary("dynamic", new Waypoint("Boss", 12, 70, -31, 1));
        game.ticks(10);
        assertTrue(game.hud().widgets().contains(CARD));
        settings.set(WarpSuggest.HUD_LEARNING, false);
        assertFalse(game.hud().widgets().contains(CARD));
        location("mini1A", "hub");
        game.services().waypoints().temporary("hub", new Waypoint("Boss", 12, 70, -31, 1));
        game.ticks(10);
        settings.set(WarpSuggest.NOTIFY, true);
        settings.set(WarpSuggest.SOUND, true);
        settings.set(WarpSuggest.LANDINGS, "castle 10 70 -31");
        assertTrue(type("/warp").isPresent());
        assertEquals("Faster: /warp castle", values.get(Id.of("sbu.alert.line")).orElseThrow());
        menu("Hub Warps", "Warp not unlocked!");
        assertEquals(0L, values.get(WarpSuggest.KNOWN).orElseThrow());
        assertTrue(type("/warp").isEmpty());
        menu("Fast Travel", "Click to warp!");
        assertTrue(type("/warp").isPresent());
        settings.set(WarpSuggest.CHAT_HINT, false);
        assertTrue(type("/warp").isEmpty());
        settings.set(WarpSuggest.CHAT_HINT, true);
        chat("This warp is not unlocked yet!");
        assertTrue(type("/warp").isEmpty());
        assertEquals(1, suggested.size());
        assertEquals(List.of("sound PING"), game.alerts());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void newestFreshIdentityWinsThenFallsBackToNamedSavedPoint() {
        var store = game.services().waypoints();
        store.put("hub", new Waypoint("Bank", 12, 70, -31, 1));
        settings.set(WarpSuggest.IGNORE, BUNDLED.replace(",wiz", ""));
        settings.set(WarpSuggest.LANDINGS, "wiz 10 70 -31");
        settings.set(WarpSuggest.TARGET, "bank");
        game.ticks(10);
        assertEquals("Bank", suggested.getFirst().get("target"));
        store.temporary("hub", new Waypoint("Bank", 12, 70, -31, 1));
        game.ticks(10);
        assertEquals(2, suggested.size());
        store.temporary("hub", new Waypoint("Boss", 13, 70, -31, 1));
        game.ticks(10);
        assertEquals("Boss", suggested.getLast().get("target"));
        settings.set(WarpSuggest.IGNORE, BUNDLED + ", castle, WIZ");
        assertTrue(type("/warp").isEmpty());
        settings.set(WarpSuggest.IGNORE, BUNDLED.replace(",wiz", ""));
        now = 300000;
        game.ticks(10);
        assertTrue(type("/warp").orElseThrow().label().endsWith("Bank"));
        assertEquals(3, suggested.size());
        location("mini2A", "garden");
        cleared();
    }

    @Test
    void travelDoesNotRefreshAnExpiredMarkerAndMenuClicksCannotTeach() {
        var store = game.services().waypoints();
        settings.set(WarpSuggest.LANDINGS, "castle 10 70 -31");
        settings.set(WarpSuggest.TARGET_MINUTES, 1L);
        var handle = store.temporary("hub", new Waypoint("Boss", 12, 70, -31, 1));
        game.ticks(10);
        assertTrue(type("/warp castle").isPresent());
        menu("Fast Travel", "Click to warp!");
        location("mini2B", "hub");
        game.ticks(4);
        assertTrue(learned.isEmpty());
        location("mini2A", "garden");
        now = 61000;
        location("mini3A", "hub");
        game.ticks(10);
        cleared();
        assertTrue(learned.isEmpty());
        handle.close();
        store.temporary("hub", new Waypoint("Boss", 12, 70, -31, 1));
        game.ticks(10);
        assertTrue(type("/warp").isPresent());
        location("mini4A", "hub");
        cleared();
    }

    @Test
    void reachedTemporaryStaysRetiredAndDisablingWithdrawsValuesAndHint() {
        var store = game.services().waypoints();
        settings.set(WarpSuggest.LANDINGS, "castle 10 70 -31");
        store.temporary("hub", new Waypoint("Boss", 12, 70, -31, 1));
        game.ticks(10);
        feet = new Vec3(12, 70, -31);
        game.ticks(10);
        cleared();
        feet = START;
        int before = samples;
        game.ticks(40);
        assertEquals(before, samples);
        settings.set(WarpSuggest.WARP_COST, 20L);
        game.ticks(10);
        cleared();
        store.temporary("hub", new Waypoint("Friend", 8, 70, -31, 1));
        game.ticks(10);
        assertTrue(type("/warp").isPresent());
        settings.set(Setting.toggle("world.warp_suggest.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
        assertTrue(values.get(WarpSuggest.KNOWN).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void landingsThatComeWithTheModWorkOnTheFirstDay() {
        settings.set(WarpSuggest.IGNORE, "");
        assertEquals(7L, values.get(WarpSuggest.KNOWN).orElseThrow(), "scrolls that few have are left out");
        feet = new Vec3(.5, 77, -.5);
        // A few steps are not worth a warp, the Wizard Tower is.
        game.services().waypoints().temporary("hub", new Waypoint("Near", -3, 70, -30, 1));
        settle();
        assertTrue(values.get(WarpSuggest.SUGGESTION).isEmpty());
        game.services().waypoints().temporary("hub", new Waypoint("Tower", 44, 119, 95, 1));
        settle();
        assertEquals("wizard_tower", values.get(WarpSuggest.SUGGESTION).orElseThrow());
        assertEquals(1, suggested.size(), "nothing is said before all is measured");
        // On foot the tower is much further than in a straight line.
        long walked = values.get(WarpSuggest.SAVING).orElseThrow();
        settings.set(WarpSuggest.ON_FOOT, false);
        settle();
        assertTrue(walked > values.get(WarpSuggest.SAVING).orElseThrow() + 30, "saves " + walked);
        // A refusal is remembered.
        chat("This warp is not unlocked yet!");
        settle();
        assertNotEquals("wizard_tower", values.get(WarpSuggest.SUGGESTION).orElse(""));
        game.services().waypoints().temporary("hub", new Waypoint("Ruins", -250, 130, 50, 1));
        settle();
        assertNotEquals("castle", values.get(WarpSuggest.SUGGESTION).orElse(""));
        menu("Fast Travel", "Click to warp!");
        settle();
        assertEquals("castle", values.get(WarpSuggest.SUGGESTION).orElseThrow());
    }

    @Test
    void aMarkerThatKeepsMovingStillGetsAWarp() {
        settings.set(WarpSuggest.IGNORE, "");
        feet = new Vec3(.5, 77, -.5);
        var store = game.services().waypoints();
        var marker = store.temporary("hub", new Waypoint("Inquisitor", 44, 119, 95, 1));
        boolean shown = false;
        for (int step = 1; step <= 30; step++) {
            game.ticks(4);
            boolean now = values.get(WarpSuggest.SUGGESTION).isPresent();
            assertTrue(now || !shown, "gone again at step " + step);
            shown = now;
            // As the features do it: the old one goes, a new one comes.
            marker.close();
            marker = store.temporary("hub", new Waypoint("Inquisitor", 44 + step % 7, 119, 95 + step % 5, 1));
        }
        assertEquals("wizard_tower", values.get(WarpSuggest.SUGGESTION).orElseThrow());
        assertEquals(1, suggested.size(), "one thing, however often it moves");
    }

    /** Only a few landings are measured at a time. */
    private void settle() { game.ticks(80); }

    @Test
    void refusalOfAnotherTypedWarpKeepsTheSuggestion() {
        settings.set(WarpSuggest.LANDINGS, "castle 10 70 -31");
        game.services().waypoints().temporary("hub", new Waypoint("Boss", 12, 70, -31, 1));
        game.ticks(10);
        assertTrue(type("/warp").isPresent());
        type("/warp wizard");
        chat("This warp is not unlocked yet!");
        assertTrue(type("/warp").isPresent());
    }

    @Test
    void whatIsLockedOnOneProfileIsNotLockedOnTheOther() {
        String apple = "00000000-0000-0000-0000-000000000001", pear = "00000000-0000-0000-0000-000000000002";
        game.warp("mini1A", "hub", "Apple", apple);
        learnCastle();
        menu("Fast Travel", "Click to warp!");
        assertEquals(1L, values.get(WarpSuggest.KNOWN).orElseThrow());
        // The second profile lacks the scroll.
        game.warp("mini1A", "hub", "Pear", pear);
        assertEquals(1L, values.get(WarpSuggest.KNOWN).orElseThrow());
        menu("Fast Travel", "LOCKED");
        assertEquals(0L, values.get(WarpSuggest.KNOWN).orElseThrow());
        game.warp("mini1A", "hub", "Apple", apple);
        assertEquals(1L, values.get(WarpSuggest.KNOWN).orElseThrow());
        game.warp("mini1A", "hub", "Pear", pear);
        assertEquals(0L, values.get(WarpSuggest.KNOWN).orElseThrow());
    }

    @Test
    void aLockSavedByAnOlderVersionMovesToTheProfile() {
        String apple = "00000000-0000-0000-0000-000000000001", pear = "00000000-0000-0000-0000-000000000002";
        settings.set(WarpSuggest.IGNORE, BUNDLED.replace("museum,", ""));
        settings.set(WarpSuggest.LEARNED, "castle 10 70 -31 1;castle LOCKED;museum 1 70 1 1");
        game.warp("mini1A", "hub", "Apple", apple);
        assertEquals(1L, values.get(WarpSuggest.KNOWN).orElseThrow());
        menu("Fast Travel", "LOCKED");
        assertEquals("museum 1 70 1 1;castle 10 70 -31 1", settings.get(WarpSuggest.LEARNED));
        game.warp("mini1A", "hub", "Pear", pear);
        assertEquals(2L, values.get(WarpSuggest.KNOWN).orElseThrow());
    }

    @Test
    void aWarpFromAnotherIslandIsLearned() {
        game.warp("mini9Z", "dynamic", "Apple", "00000000-0000-0000-0000-000000000001");
        type("/warp castle");
        game.ticks(2);
        feet = new Vec3(10.95, 70.1, -30.1);
        now += 1000;
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(6);
        assertEquals(1, learned.size());
        assertEquals("castle", learned.getFirst().get("warp"));
    }

    @Test
    void aWarpThatWorksLaterIsNoLongerLocked() {
        String apple = "00000000-0000-0000-0000-000000000001";
        game.warp("mini9Z", "dynamic", "Apple", apple);
        type("/warp castle");
        chat("You haven't unlocked this fast travel destination!");
        assertTrue(values.get(WarpSuggest.LOCKS).orElseThrow().text().contains("castle LOCKED"));
        // With the scroll it works, and the player runs on at once: no landing is learned.
        now += 60_000;
        type("/warp castle");
        now += 1000;
        game.warp("mini1A", "hub", "Apple", apple);
        for (int tick = 0; tick < 8; tick++) {
            feet = new Vec3(10 + tick * 3, 70, -30);
            game.ticks(1);
        }
        assertTrue(learned.isEmpty());
        assertTrue(values.get(WarpSuggest.LOCKS).orElseThrow().text().contains("castle UNLOCKED"),
                values.get(WarpSuggest.LOCKS).orElseThrow().text());
    }

    @Test
    void aReachedMarkerStaysRetired() {
        learnCastle();
        game.services().waypoints().temporary("hub", new Waypoint("Spot", 10, 70, -20, -1));
        game.ticks(20);
        assertEquals(1, suggested.size());
        feet = new Vec3(10.5, 70, -20.5);
        game.ticks(20);
        feet = START;
        game.ticks(20);
        cleared();
        game.warp("mini9Z", "dynamic", "Apple", "00000000-0000-0000-0000-000000000001");
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
        cleared();
        assertEquals(1, suggested.size());
    }

    @Test
    void diggersFlyOverTheHub() {
        var travel = new WarpFlight(new TravelTimes().over(HubTerrain.hub()), true);
        Vec3 to = new Vec3(-180.5, 74, 40.5), from = new Vec3(180.5, 74, 40.5);
        double around = travel.to(to).from(from);
        assertTrue(around > 361 + 1 && around < 361 * 2, "the ground in between counts: " + around);
        assertTrue(travel.to(new Vec3(40, 250, 0)).from(new Vec3(0, 250, 0)) >= 40, "never less than straight");
        settings.set(WarpSuggest.IGNORE, "");
        settings.set(WarpSuggest.WARP_COST, 0L);
        var ritual = values.publish(io.github.maltenn.skyblockultimate.api.value.ValueKey.of(
                "mayor.perk.mythological_ritual.active", Boolean.class));
        ritual.set(true);
        DianaHunter.remember(values);
        feet = new Vec3(180.5, 74, 40.5);
        var hub = new Waypoint("Sphinx", -20, 72, -70, -1);
        var marker = game.services().waypoints().temporary("hub", hub);
        game.ticks(20);
        String id = values.get(WarpSuggest.SUGGESTION).orElseThrow();
        long saved = values.get(WarpSuggest.SAVING).orElseThrow();
        var landing = WarpList.BUNDLED.resolve(id).orElseThrow().landing();
        var flight = new WarpFlight(new TravelTimes().over(HubTerrain.hub()), true).to(hub.center());
        assertEquals(flight.from(feet) - flight.from(new Vec3(landing.x() + .5, landing.y(), landing.z() + .5)), saved, 1);
        marker.close();
    }
}
