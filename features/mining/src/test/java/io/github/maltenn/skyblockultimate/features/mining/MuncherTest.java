package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.Muncher.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class MuncherTest {
    private static final String FIRST = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String SECOND = "691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String NPC = "[NPC] Fossil Muncher: ";
    private static final String ASK = NPC + "the fossil i want ";
    private static final String CLAW = ASK + "lived underground and dug tunnels";
    private static final String ATE = NPC + "mmm quite tasty.";
    private static final String FULL = NPC + "come back l8r.";
    private static final String REWARD = "You received +25,000 Glacite Powder and +100 Fossil Essence!";
    private static final String TUNNELS = "Glacite Tunnels";
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.parse("2026-12-02T04:59:59Z");
    private Vec3 feet = new Vec3(0, 125, 300);

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().getFirst();
        var features = module.features().stream().filter(f -> f.id().equals(Id.of("mining.fossil_muncher"))
                || f.id().equals(Id.of("mining.hud"))).toList();
        game = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(module.id(), module.dependsOn(), features));
        values = game.session().values();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        warp(FIRST);
    }

    @AfterEach
    void check() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String profile) {
        game.warp("mini12B", "mining_3", "Apple", profile);
        area(TUNNELS);
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m12B"), GameText.of("⏣ " + name))));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void inventory(Map<Integer, SkyblockItem> slots) {
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private static SkyblockItem stack(String id, String name) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void carry() {
        inventory(Map.of(0, stack("CLAW_FOSSIL", "")));
    }

    private <T> T get(ValueKey<T> key) {
        return values.get(key).orElseThrow();
    }

    private List<Map<String, Object>> listen(String event) {
        List<Map<String, Object>> seen = new ArrayList<>();
        game.services().triggers().listen(Id.of("mining.muncher_" + event), seen::add);
        return seen;
    }

    private void row(String text, Tone tone) {
        assertEquals(Ui.card(Element.EMPTY, List.of(Ui.row("Muncher", text, tone))), MiningHud.content(values));
    }

    @Test
    void noSeedThenPricesAndAreas() {
        inventory(Map.of());
        assertTrue(values.get(FOSSIL).isEmpty());
        assertFalse(get(SHOW));
        chat(CLAW);
        row("Claw Fossil", Tone.NEUTRAL);
        assertTrue(values.get(COST).isEmpty());
        assertTrue(game.alerts().getLast().endsWith("Claw Fossil · you have 0"));
        game.prices().lowestBin("CLAW_FOSSIL", 500_000);
        game.ticks(20);
        assertEquals(500_000.0, get(COST));
        game.prices().bazaar("CLAW_FOSSIL", 412_000, 1);
        chat(CLAW);
        row("Claw Fossil · 412k coins", Tone.NEUTRAL);
        assertTrue(game.alerts().getLast().endsWith("Fossil Muncher: Claw Fossil · costs about 412,000 coins"));
        area("Royal Mines");
        assertEquals(Element.EMPTY, MiningHud.content(values));
        area("Dwarven Base Camp");
        assertTrue(get(SHOW));
        area("Great Glacite Lake");
        assertTrue(get(SHOW));
        chat(FULL);
        assertEquals(Element.EMPTY, MiningHud.content(values));
    }

    @Test
    void anIronmanIsNotToldAPriceTheyCannotPay() {
        inventory(Map.of());
        game.prices().bazaar("CLAW_FOSSIL", 412_000, 1);
        game.prices().valuation(Valuation.NPC);
        chat(CLAW);
        game.ticks(20);
        assertTrue(values.get(COST).isEmpty());
        assertTrue(game.alerts().getLast().endsWith("Fossil Muncher: Claw Fossil · you have 0"));
    }

    @Test
    void idExactNameAndKnownSacksOnly() {
        var ready = listen("ready");
        carry();
        chat(CLAW);
        row("Claw Fossil · have 1", Tone.SUCCESS);
        assertTrue(game.alerts().getLast().endsWith("Fossil Muncher: Claw Fossil · you have 1"));
        inventory(Map.of(35, stack("OTHER", "§eClaw Fossil"), 36, stack("CLAW_FOSSIL", ""),
                8, stack("X", "Claw Fossil Fragment")));
        assertEquals(1L, get(HAVE));
        var sacks = values.publish(SackStock.STOCK);
        sacks.set(new SackStock(List.of()));
        assertEquals(1L, get(HAVE));
        sacks.set(new SackStock(List.of(new SackStock.Entry("Claw Fossil", Optional.of("CLAW_FOSSIL"), 3, true, 0))));
        assertEquals(4L, get(HAVE));
        inventory(Map.of());
        assertEquals(3L, get(HAVE));
        sacks.close();
        assertEquals(0L, get(HAVE));
        assertEquals(List.of(Map.of("fossil", "Claw Fossil")), ready);
    }

    @Test
    void rewardRequiresFreshMealAndCountsOnce() {
        now = now.minusSeconds(60);
        var done = listen("done");
        chat(CLAW);
        chat(REWARD);
        assertFalse(get(DONE));
        chat(ATE);
        assertTrue(get(DONE));
        assertFalse(get(SHOW));
        now = now.plusSeconds(5);
        chat(REWARD);
        chat(REWARD);
        chat(FULL);
        assertEquals(List.of(Map.of("fossil", "Claw Fossil", "powder", 25000L, "essence", 100L)), done);
        var tracker = game.services().trackers().tracker(Id.of("mining.fossil_muncher"));
        assertEquals(25000, tracker.total("powder"));
        assertEquals(100, tracker.total("essence"));
        assertEquals(1L, get(FED_TOTAL));
        chat(CLAW);
        assertFalse(get(DONE));
        chat(ATE);
        now = now.plusMillis(5001);
        chat(REWARD);
        game.ticks(20);
        assertEquals(Map.of("fossil", "Claw Fossil"), done.getLast());
        assertEquals(2, done.size());
        assertEquals(25000, tracker.total("powder"));
    }

    @Test
    void rolloverCorrectionUnknownAndOtherIsland() {
        var reset = listen("reset");
        var mismatch = listen("mismatch");
        var unknown = listen("unknown");
        inventory(Map.of());
        chat(CLAW);
        assertEquals("Webbed Fossil", get(NEXT));
        assertEquals(1L, get(RESET_SECONDS));
        chat(FULL);
        var requests = listen("request");
        now = now.plusSeconds(1);
        game.ticks(40);
        row("probably Webbed Fossil", Tone.NEUTRAL);
        assertEquals(List.of(Map.of("fossil", "Webbed Fossil")), reset);
        assertEquals(List.of(Map.of("fossil", "Webbed Fossil", "source", "predicted")), requests);
        chat(ASK + "lived underwater");
        assertEquals("HELIX", get(KEY));
        assertEquals(List.of(Map.of("predicted", "Webbed Fossil", "asked", "Helix Fossil")), mismatch);
        chat(ASK + "is a hint");
        assertTrue(values.get(FOSSIL).isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        assertEquals(List.of(Map.of("riddle", "is a hint")), unknown);
        assertTrue(game.alerts().getLast().contains("does not know yet: "));
        game.accept(new Facts.Location("mini3B", "SKYBLOCK", null, "hub", null));
        chat(CLAW);
        chat(ATE);
        chat(REWARD);
        chat(FULL);
        assertTrue(values.get(KEY).isEmpty());
        assertFalse(get(DONE));
    }

    @Test
    void firstArrivalOnANewDayDefersForecastReminderAndNeverRepeatsIt() {
        chat(ASK + "had a really fancy tail");
        now = now.plusSeconds(2);
        var requests = listen("request");
        var ready = listen("ready");
        warp(FIRST);
        assertEquals(1, game.alerts().size());
        carry();
        row("probably Claw Fossil · have 1", Tone.SUCCESS);
        assertTrue(game.alerts().getLast().endsWith("Probably today: Fossil Muncher: Claw Fossil · you have 1"));
        warp(FIRST);
        carry();
        assertEquals(2, game.alerts().size());
        assertEquals(1, ready.size());
        assertEquals(List.of(Map.of("fossil", "Claw Fossil", "source", "predicted")), requests);
    }

    @Test
    void profilesAndWarpDoNotRepeatNews() {
        chat(CLAW);
        var requests = listen("request");
        var ready = listen("ready");
        var done = listen("done");
        area("Royal Mines");
        carry();
        area(TUNNELS);
        assertEquals(1, game.alerts().size());
        carry();
        assertEquals(2, game.alerts().size());
        warp(FIRST);
        assertFalse(get(SHOW));
        carry();
        assertTrue(get(SHOW));
        assertEquals(2, game.alerts().size());
        chat(NPC + "hmmm me no hungry");
        warp(FIRST);
        carry();
        assertTrue(get(DONE));
        assertFalse(get(SHOW));
        assertEquals(1, ready.size());
        assertTrue(requests.isEmpty());
        assertEquals(List.of(Map.of("fossil", "Claw Fossil")), done);
        assertEquals(2, game.alerts().size());
        chat("Profile ID: " + SECOND);
        assertFalse(get(DONE));
        assertTrue(values.get(KEY).isEmpty());
        chat("Profile ID: " + FIRST);
        assertTrue(get(DONE));
        assertEquals("CLAW_FOSSIL", get(KEY));
    }

    @Test
    void markerDistanceOwnWaypointAndToggles() {
        var settings = game.kernel().settings();
        settings.set(CHAT, false);
        settings.set(REMIND, false);
        chat(CLAW);
        var shapes = game.services().worldShapes();
        assertTrue(shapes.shapes().isEmpty());
        carry();
        var label = assertInstanceOf(Shape.Label.class, shapes.shapes().getFirst());
        assertEquals(new Vec3(-26.5, 125, 299.5), label.position());
        assertTrue(label.showDistance());
        settings.set(HUD, false);
        assertFalse(get(SHOW));
        settings.set(MARKER, false);
        assertTrue(shapes.shapes().isEmpty());
        settings.set(MARKER, true);
        feet = label.position().add(5, 0, 0);
        game.ticks(20);
        assertTrue(shapes.shapes().isEmpty());
        feet = label.position().add(6, 0, 0);
        game.ticks(20);
        assertEquals(1, shapes.shapes().size());
        game.services().waypoints().put("mining_3", new Waypoint("Home", -27, 125, 299, -1));
        assertTrue(shapes.shapes().isEmpty());
        area("Royal Mines");
        area(TUNNELS);
        carry();
        assertTrue(game.alerts().isEmpty());
        settings.set(Setting.toggle("mining.fossil_muncher.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(KEY).isEmpty());
    }

    @Test
    void noForecastThroughValuesOrTriggersWhenDisabled() {
        chat(CLAW);
        game.kernel().settings().set(PREDICT, false);
        assertTrue(values.get(NEXT).isEmpty());
        var requests = listen("request");
        var mismatch = listen("mismatch");
        var reset = listen("reset");
        var ready = listen("ready");
        now = now.plusSeconds(1);
        game.ticks(20);
        inventory(Map.of(1, stack("WEBBED_FOSSIL", "")));
        assertTrue(values.get(FOSSIL).isEmpty());
        assertFalse(get(SHOW));
        assertTrue(requests.isEmpty() && ready.isEmpty() && reset.isEmpty());
        chat(CLAW);
        assertTrue(mismatch.isEmpty());
        assertEquals("asked", get(SOURCE));
        assertTrue(get(SHOW));
    }

    @Test
    void aMovingPriceDoesNotWakeTheMiningCard() {
        var activity = game.hud().widget(Id.of("mining.hud")).activity();
        assertTrue(activity.contains(HAVE.id()));
        assertFalse(activity.contains(COST.id()));
    }
}
