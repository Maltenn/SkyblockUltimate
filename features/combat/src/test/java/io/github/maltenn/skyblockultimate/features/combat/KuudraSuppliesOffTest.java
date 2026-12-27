package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** The supplies helper switched off: the other Kuudra features still know how far the run is. */
class KuudraSuppliesOffTest {
    private static final String PROFILE = "11111111-1111-1111-1111-111111111111";
    private ReplayHarness game;
    private Values values;
    private final List<String> phases = new ArrayList<>();
    private long seconds = 1000;

    @BeforeEach
    void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochSecond(seconds),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("combat.kuudra_phase"), data -> phases.add((String) data.get("phase")));
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void off(String... features) {
        for (String id : features) game.kernel().settings().set(Setting.toggle(id + ".enabled", true), false);
        game.kernel().features().refresh();
    }

    private void enter(String server) {
        game.warp(server, "kuudra", "Apple", PROFILE);
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void toBuild() {
        chat("[NPC] Elle: " + KuudraPrePatterns.START.examples().getFirst());
        chat("[NPC] Elle: The supplies are in the lava!");
        for (int i = 1; i <= 6; i++) chat("Alex recovered one of Elle's supplies! (" + i + "/6)");
    }

    private void crate() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.CARRIED_BLOCK, "minecraft:chest", 10, 64, 1, 0, 0))));
    }

    @Test
    void theBallistaCardAppearsAndTheSuppliesHelperStaysQuiet() {
        off("combat.kuudra_supplies");
        enter("mini1A");
        chat("[NPC] Elle: The supplies are in the lava!");
        crate();
        assertTrue(game.services().worldShapes().shapes().isEmpty(), "no mark on the crate");
        assertEquals(Element.EMPTY, KuudraSupplies.content(values));
        toBuild();
        assertNotEquals(Element.EMPTY, KuudraBuild.content(values));
        assertEquals(Element.EMPTY, KuudraSupplies.content(values));
        assertTrue(game.alerts().stream().noneMatch(said -> said.contains("Supplies done")), game.alerts()::toString);
        assertTrue(values.get(KuudraSupplies.SHOWN_TIMES).isEmpty());
        assertEquals(List.of("supplies", "build"), phases);
        chat("[NPC] Elle: The ballista is ready!");
        assertEquals("fuel", values.get(KuudraSupplies.PHASE).orElseThrow());
    }

    /** Carries a Fuel Cell with the overview as the only one that reads the run. */
    private void fuel(int tier) {
        off("combat.kuudra_supplies", "combat.kuudra_build", "combat.kuudra_danger", "combat.kuudra_fresh", "combat.kuudra_health");
        enter("mini1A");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(" ⏣ Kuudra's Hollow (T" + tier + ")"))));
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        toBuild();
        chat("[NPC] Elle: The ballista is ready!");
        chat("You retrieved a Ballista Fuel Cell from the Lava!");
    }

    private void next(String step) {
        assertEquals(step, values.get(KuudraOverview.OBJECTIVE).orElseThrow());
        assertEquals(Element.EMPTY, KuudraSupplies.content(values), "the supplies card stays away");
    }

    @Test
    void theOverviewStillKnowsWhoCarriesFuel() {
        fuel(1);
        next("Load the Ballista");
        chat("Alex recovered a Fuel Cell and charged the Ballista! (50%)");
        next("Load the Ballista");
        chat("[MVP+] Me recovered a Fuel Cell and charged the Ballista! (75%)");
        next("Bring fuel to the Ballista");
        assertFalse(values.get(KuudraSupplies.CARRYING).orElseThrow());
        chat("You retrieved a Ballista Fuel Cell from the Lava!");
        next("Load the Ballista");
        chat("You moved and the Chest slipped out of your hands!");
        next("Bring fuel to the Ballista");
    }

    @Test
    void higherTiersHaveNoFuelToCarry() {
        fuel(3);
        assertFalse(values.get(KuudraSupplies.CARRYING).orElseThrow());
        next("Stun Kuudra");
    }

    @Test
    void kuudraCloseStillWarns() {
        off("combat.kuudra_supplies");
        enter("mini1A");
        var fired = new ArrayList<Object>();
        game.services().triggers().listen(Id.of("combat.kuudra_danger"), data -> fired.add(data.get("kind")));
        toBuild();
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(new SeenEntity(7, SeenEntity.BODY,
                "minecraft:magma_cube", 10, 64, 0, 15, 15, null, 10L, 90_000d, 1024d))));
        assertEquals(List.of("kuudra"), fired);
    }

    @Test
    void switchedOffInTheMiddleTheRunGoesOn() {
        enter("mini1A");
        toBuild();
        off("combat.kuudra_supplies");
        game.ticks(2);
        assertEquals("build", values.get(KuudraSupplies.PHASE).orElseThrow());
        assertNotEquals(Element.EMPTY, KuudraBuild.content(values));
        // Whoever reads for the rest can go off too.
        off("combat.kuudra_danger", "combat.kuudra_overview", "combat.kuudra_health");
        game.ticks(2);
        assertEquals("build", values.get(KuudraSupplies.PHASE).orElseThrow());
        assertEquals(6L, values.get(KuudraSupplies.DONE).orElseThrow());
        assertEquals(List.of("supplies", "build"), phases, "said once each");
        enter("mini2B");
        assertTrue(values.get(KuudraSupplies.PHASE).isEmpty(), "another run");
        assertEquals(0L, values.get(KuudraSupplies.DONE).orElseThrow());
    }

    @Test
    void nobodyReadsWithEveryReaderOff() {
        off("combat.kuudra_supplies", "combat.kuudra_build", "combat.kuudra_danger", "combat.kuudra_fresh",
                "combat.kuudra_health", "combat.kuudra_overview");
        enter("mini1A");
        toBuild();
        assertTrue(values.get(KuudraSupplies.PHASE).isEmpty());
        assertEquals(List.of(), phases);
    }
}
