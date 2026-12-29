package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraOverview.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraOverviewTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long seconds;
    private final List<Map<String, Object>> phases = new ArrayList<>();
    private final List<Map<String, Object>> eaten = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochSecond(seconds),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(STEP.id(), phases::add);
        game.services().triggers().listen(Id.of("combat.kuudra_eaten"), eaten::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void elle(TextPattern pattern) {
        chat("[NPC] Elle: " + pattern.examples().getFirst());
    }

    private Element card() {
        return KuudraOverviewCard.content(values);
    }

    private void start(int tier) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of(" \u23E3 Kuudra's Hollow (T" + tier + ")"))));
        assertEquals(Element.EMPTY, card());
        elle(KuudraPrePatterns.START);
        assertTrue(card().toString().contains(" T" + tier), card().toString());
        seconds = 4;
        game.ticks(80);
        assertEquals(4L, values.get(SECONDS).orElseThrow());
        elle(KuudraPatterns.SUPPLIES);
        chat("Alex recovered one of Elle's supplies! (3/6)");
        assertTrue(card().toString().contains("3/6"), card().toString());
        elle(KuudraPatterns.COLLECTED);
        assertTrue(card().toString().contains("Build"));
        elle(KuudraPatterns.READY);
        assertEquals(Map.of("previous", "pre", "seconds", 4L, "step", "supplies", "tier", (long) tier),
                phases.get(1));
    }

    private void finish(String... expected) {
        elle(KuudraPatterns.END);
        assertEquals(List.of(expected), phases.stream().map(p -> p.get("step")).toList());
        assertEquals(Element.EMPTY, card());
        assertEquals(0L, values.get(LEFT).orElseThrow());
    }

    @Test
    void basic() {
        start(1);
        assertTrue(card().toString().contains("Bring fuel to the Ballista"));
        elle(KuudraPatterns.CLEARED);
        assertEquals(Element.EMPTY, card());
        finish("pre", "supplies", "build", "fuel", "done");
    }

    private void objective(String text) {
        assertEquals(text, values.get(OBJECTIVE).orElseThrow());
        assertTrue(card().toString().contains(text), card().toString());
    }

    @Test
    void hotLoadsAndFiresTheBallista() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        start(2);
        objective("Bring fuel to the Ballista");
        assertTrue(card().toString().contains("Kuudra T2"), "nothing about fuel was read yet");
        chat("You retrieved a Ballista Fuel Cell from the Lava!");
        objective("Load the Ballista");
        assertTrue(KuudraSupplies.content(values).toString().contains("Carrying a Fuel Cell"));
        chat("[VIP] Alex recovered a Fuel Cell and charged the Ballista! (50%)");
        objective("Load the Ballista");
        assertTrue(card().toString().contains("50%"), card().toString());
        chat("[MVP+] Me recovered a Fuel Cell and charged the Ballista! (75%)");
        objective("Bring fuel to the Ballista");
        chat("Alex recovered a Fuel Cell and charged the Ballista! (100%)");
        objective("Fire the Ballista");
        assertFalse(card().toString().contains("100%"));
        chat("KUUDRA DOWN!");
        assertTrue(values.get(FUEL).isEmpty());
        elle(KuudraPrePatterns.START);
        elle(KuudraPatterns.SUPPLIES);
        elle(KuudraPatterns.COLLECTED);
        elle(KuudraPatterns.READY);
        objective("Bring fuel to the Ballista");
        elle(KuudraPatterns.FIRE);
        objective("Fire the Ballista");
        location("crimson_isle");
        assertTrue(values.get(OBJECTIVE).isEmpty());
        assertTrue(values.get(FUEL).isEmpty());
    }

    @Test
    void basicNamesThePhaseOnce() {
        start(1);
        String phase = Ui.row("Phase", "Fuel").toString();
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(new Facts.SeenEntity(2, Facts.SeenEntity.BODY,
                "minecraft:magma_cube", 0, 64, 0, 15, 15, null, 10L, 100_000d, 1024d))));
        assertFalse(KuudraHealth.content(values).toString().contains("Phase"));
        settings.set(HUD, false);
        assertTrue(KuudraHealth.content(values).toString().contains(phase), KuudraHealth.content(values).toString());
    }

    @Test
    void unknownTierKeepsTheOpenRoute() {
        elle(KuudraPrePatterns.START);
        elle(KuudraPatterns.READY);
        chat("Alex recovered a Fuel Cell and charged the Ballista! (100%)");
        objective("Shoot Kuudra");
        assertTrue(values.get(FUEL).isEmpty());
    }

    @Test
    void burningIgnoresFuel() {
        start(3);
        chat("You retrieved a Ballista Fuel Cell from the Lava!");
        chat("Alex recovered a Fuel Cell and charged the Ballista! (100%)");
        objective("Stun Kuudra");
        assertFalse(values.get(KuudraSupplies.CARRYING).orElse(false));
        assertTrue(values.get(FUEL).isEmpty());
    }

    @Test
    void burning() {
        start(3);
        assertTrue(card().toString().contains("Stun Kuudra"));
        chat("Party > Alex: KUUDRA DOWN!");
        assertEquals("stun", values.get(STEP).orElseThrow());
        chat("    KUUDRA DOWN!  ");
        assertEquals(Element.EMPTY, card());
        finish("pre", "supplies", "build", "stun", "done");
    }

    @Test
    void infernal() {
        start(5);
        assertTrue(card().toString().contains("Stunner: get eaten"));
        game.accept(new Facts.Entities("Alex", 0, 64, 0, List.of()));
        chat("Elle has been eaten by Kuudra!");
        chat("\u00a7b[MVP+] Alex has been eaten by Kuudra!");
        chat("Alex has been eaten by Kuudra!");
        assertEquals(List.of(Map.of("player", "Alex", "self", true)), eaten);
        assertEquals("Alex", phases.getLast().get("player"));
        assertTrue(card().toString().contains("Alex inside: break the pods"));
        chat("[VIP] Alex destroyed one of Kuudra's pods!");
        chat("Alex destroyed one of Kuudra's pods!");
        elle(KuudraPatterns.CLEARED);
        assertEquals("lair", values.get(STEP).orElseThrow());
        elle(KuudraPatterns.LAIR);
        assertTrue(card().toString().contains("Finish Kuudra"));
        finish("pre", "supplies", "build", "eaten", "pods", "dps", "lair", "done");
    }

    @Test
    void infernalRouteWithKuudraHealthOff() {
        settings.set(Setting.toggle("combat.kuudra_health.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(KuudraHealth.SEEN).isEmpty());
        infernal();
    }

    @Test
    void cardUsesPublishedNumbers() {
        var preview = HudWidget.builder("combat.kuudra_overview").name("Kuudra overview")
                .content(KuudraOverviewCard::content).preview(VISIBLE, true).preview(TIER_NAME, "Infernal")
                .preview(STEP, "build").preview(KuudraBuild.PERCENT, 45L).preview(KuudraBuild.ETA, 12L)
                .preview(KuudraBuild.STUN_TARGET, 60L).preview(KuudraBuild.HELPERS, 0L);
        String build = KuudraOverviewCard.content(preview.build().previewReader()).toString();
        assertTrue(build.contains("Ballista") && build.contains("45%"), build);
        for (Element row : List.of(Ui.row("Done in", "12s"),
                Ui.row("Stunner leaves", "at 60%"))) assertTrue(build.contains(row.toString()), build);
        assertFalse(build.contains("Helpers"));
        var fight = preview.preview(STEP, "lair").preview(KuudraHealth.PERCENT, 42.5)
                .preview(KuudraHealth.DPS, 1_500_000L).preview(KuudraHealth.TIME_TO_KILL, 13L).build();
        String lair = KuudraOverviewCard.content(fight.previewReader()).toString();
        for (String part : List.of("42.5%", "1.5M", "13s")) assertTrue(lair.contains(part), lair);
        assertFalse(lair.contains("/h"));
    }

    /** Two lines are all a card shows: the number of the step and where to go. */
    @Test
    void theFactOfTheStepIsTheTitle() {
        var crate = HudWidget.builder("combat.kuudra_overview").name("Kuudra overview")
                .content(KuudraOverviewCard::content).preview(VISIBLE, true).preview(TIER_NAME, "Hot")
                .preview(STEP, "supplies").preview(KuudraSupplies.DONE, 2L).preview(KuudraSupplies.TOTAL, 6L)
                .preview(KuudraPriority.PICKUP, "shop").preview(KuudraPriority.DROP, "x");
        assertEquals(Ui.card(Ui.header("Supplies", Ui.value("2/6", Tone.NEUTRAL)), List.of(Ui.row("Next crate", "Shop"))),
                KuudraOverviewCard.content(crate.build().previewReader()));
        crate.preview(KuudraSupplies.CARRYING, true);
        assertEquals(Ui.card(Ui.header("Supplies", Ui.value("2/6", Tone.NEUTRAL)), List.of(Ui.row("Place at", "X"))),
                KuudraOverviewCard.content(crate.build().previewReader()));
        crate.preview(STEP, "fuel").preview(FUEL, 50L).preview(KuudraSupplies.DISTANCE, 18.0).preview(OBJECTIVE, BRING);
        assertEquals(Ui.card(Ui.header("Fuel", Ui.value("50%", Tone.NEUTRAL)), List.of(Ui.row("Nearest fuel", "18.0 m"), Ui.line(BRING))),
                KuudraOverviewCard.content(crate.build().previewReader()));
    }

    @Test
    void oneCardForTheRun() {
        for (String id : List.of("supplies", "build", "health")) {
            assertTrue(game.hud().defaultLayout(Id.of("combat.kuudra_" + id)).hidden(), id);
        }
        assertFalse(game.hud().defaultLayout(Id.of("combat.kuudra_overview")).hidden());
        assertEquals(Set.of(Id.of("combat.kuudra_spots"), Id.of("combat.kuudra_overview"), Id.of("combat.kuudra_priority")),
                Set.copyOf(game.hud().turns(Id.of("combat.kuudra_overview"))));
    }

    @Test
    void optionalSplitsAndRestart() {
        start(5);
        try (var delta = values.publish(ValueKey.of("kuudra.split_delta", Double.class));
             var pace = values.publish(ValueKey.of("kuudra.run_pace", Double.class))) {
            delta.set(-2.5);
            pace.set(90.5);
            assertFalse(card().toString().contains("2.5s"), "how the run goes waits for the details key");
            values.publish(HudWidget.EXPANDED).set(true);
            assertTrue(card().toString().contains("−2.5s"));
            assertTrue(card().toString().contains("~1m 31s"));
        }
        assertFalse(card().toString().contains("Pace"));
        chat("KUUDRA DOWN!");
        assertEquals("done", values.get(KuudraSupplies.PHASE).orElseThrow());
        elle(KuudraPrePatterns.START);
        elle(KuudraPatterns.SUPPLIES);
        assertEquals("supplies", values.get(STEP).orElseThrow());
        assertEquals(0L, values.get(KuudraSupplies.DONE).orElseThrow());
    }

    @Test
    void islandBaseline() {
        start(5);
        int before = phases.size();
        location("crimson_isle");
        for (var key : List.of(STEP, LEFT, OBJECTIVE, SECONDS, TIER_NAME)) assertTrue(values.get(key).isEmpty());
        location("kuudra");
        assertEquals(before, phases.size());
        assertEquals(Element.EMPTY, card());
        elle(KuudraPatterns.READY);
        assertEquals(before + 1, phases.size(), "back in the middle of a run");
        assertNotEquals(Element.EMPTY, card());
        chat("KUUDRA DOWN!");
        elle(KuudraPrePatterns.START);
        assertEquals("pre", values.get(STEP).orElseThrow());
        settings.set(ROUTE, false);
        assertFalse(card().toString().contains("Then"));
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, card());
    }
}
