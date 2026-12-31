package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Minister;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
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

class GriffinCheckTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private final SkyblockItem spade = GriffinJudgeTest.item("ANCESTRAL_SPADE", "");
    private final Perk perk = new Perk("Mythological Ritual", "");
    private final List<Map<String, Object>> warnings = new ArrayList<>();
    private final List<Map<String, Object>> fixed = new ArrayList<>();
    private final List<Map<String, Object>> digs = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        settings = game.kernel().services().get(Settings.class);
        settings.set(GriffinCheck.TITLE, true);
        values = game.session().values();
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("diana.wrong_pet"), warnings::add);
        game.services().triggers().listen(Id.of("diana.griffin_ok"), fixed::add);
        game.services().triggers().listen(Id.of("diana.burrow_dug"), digs::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void election(String name, Optional<Minister> minister) {
        game.election(Optional.of(new Snapshot(name, name, name.equals("Diana") ? List.of(perk) : List.of(),
                minister, Term.at(now).year(), now, List.of(), Term.at(now).open(now))));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void tab(String pet) {
        String prefix = " [Lvl 70] ";
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Pet:"), new GameText(prefix + pet, prefix + "§6" + pet), GameText.of(" 50%"))));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private Object value(String suffix) {
        return values.get(Id.of("diana." + suffix)).orElse(null);
    }

    @Test
    void warnsOnceThenRecognizesCorrectionWithoutPetPanel() {
        settings.set(Setting.toggle("everyday.pet.enabled", true), false);
        game.kernel().features().refresh();
        election("Diana", Optional.empty());
        held.set(spade);
        tab("Rabbit");
        assertEquals(true, value("ritual_active"));
        assertEquals(true, value("spade_held"));
        assertEquals(false, value("griffin_ok"));
        assertEquals(null, value("griffin_rarity"));
        assertEquals("wrong_pet", value("pet_verdict"));
        assertNotEquals(Element.EMPTY, GriffinCheck.content(values));
        advance(2);
        assertTrue(warnings.isEmpty());
        advance(1);
        assertEquals(Optional.empty(), values.get(Id.of("sbu.alert.line")));
        assertEquals(List.of("title Check your Griffin", "sound PING"), game.alerts());
        advance(5);
        assertEquals(List.of(Map.of("verdict", "wrong_pet", "pet", "Rabbit", "rarity", "LEGENDARY",
                "stage", "digging")), warnings);
        tab("Griffin");
        chat("You despawned your Rabbit!");
        assertEquals(List.of(Map.of("pet", "Griffin", "rarity", "LEGENDARY")), fixed);
        assertEquals(true, value("griffin_ok"));
        assertEquals("LEGENDARY", value("griffin_rarity"));
        assertEquals(Element.EMPTY, GriffinCheck.content(values));
        settings.set(GriffinCheck.HUD_ALWAYS, true);
        assertNotEquals(Element.EMPTY, GriffinCheck.content(values));
        settings.set(GriffinCheck.HUD, false);
        assertEquals(Element.EMPTY, GriffinCheck.content(values));
    }

    @Test
    void saysItInALineWithoutTheCard() {
        settings.set(GriffinCheck.HUD, false);
        election("Diana", Optional.empty());
        held.set(spade);
        tab("Rabbit");
        advance(3);
        assertEquals("Wrong pet for burrows: Rabbit", values.get(Id.of("sbu.alert.line")).orElseThrow());
    }

    @Test
    void menuAndLiveMinimum() {
        settings.set(GriffinCheck.HUD, false);
        held.set(spade);
        chat("You summoned your Griffin!");
        advance(5);
        assertEquals("unknown_pet", value("pet_verdict"));
        assertEquals(null, value("griffin_ok"));
        assertTrue(warnings.isEmpty());
        game.accept(new Facts.MenuOpened(2, GameText.of("Pets"), 54));
        var slot = new SlotItem(10, "minecraft:player_head", "PET", 1, GameText.of("[Lvl 12] Griffin"),
                List.of(GameText.of("Click to despawn!"), GameText.of("RARE PET")));
        game.accept(new Facts.MenuContents(2, List.of(slot)));
        assertEquals("low_rarity", value("pet_verdict"));
        settings.set(GriffinCheck.MIN_RARITY, "rare");
        assertEquals("ok", value("pet_verdict"));
        settings.set(GriffinCheck.MIN_RARITY, "invalid");
        assertEquals("low_rarity", value("pet_verdict"));
        advance(3);
        assertEquals("Griffin is Rare: Legendary unlocks all creatures", values.get(Id.of("sbu.alert.line")).orElseThrow());
    }

    @Test
    void aDigProvesTheRitualUntilTheSpadeSaysOtherwise() {
        election("Paul", Optional.empty());
        held.set(spade);
        tab("Rabbit");
        advance(4);
        assertEquals("idle", value("pet_verdict"));
        assertTrue(game.alerts().isEmpty());
        chat("You dug out a Griffin Burrow! (2/4)");
        assertEquals(true, value("ritual_active"));
        advance(3);
        assertEquals(1, warnings.size());
        chat("The Mythological Ritual is not currently active!");
        assertEquals(false, value("ritual_active"));
        assertEquals("idle", value("pet_verdict"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        chat("You dug out a Griffin Burrow! (3/4)");
        advance(70);
        assertEquals(null, value("pet_verdict"));
        assertEquals(1, warnings.size());
        assertEquals(List.of(Map.of("index", 2L, "length", 4L)), digs);
    }

    @Test
    void unknownElectionAndDigWithoutHeldItem() {
        assertEquals(null, value("ritual_active"));
        tab("Rabbit");
        chat("You finished the Griffin Burrow chain! (4/4)");
        advance(3);
        assertEquals(1, warnings.size());
        chat("You completed a burrow chain!");
        assertEquals(List.of(Map.of("index", 4L, "length", 4L), Map.of()), digs);
        advance(60);
        assertEquals("idle", value("pet_verdict"));
        assertEquals(true, value("ritual_active"));
        now = now.plusSeconds(540);
        game.ticks(10_800);
        assertEquals(null, value("ritual_active"));
    }

    @Test
    void unknownJerryTurnBecomesReadyWhenTheCalendarNamesDiana() {
        election("Jerry", Optional.empty());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, spade)));
        tab("Rabbit");
        assertEquals(null, value("ritual_active"));
        assertEquals("idle", value("pet_verdict"));
        game.accept(new Facts.MenuOpened(1, GameText.of("Calendar and Events"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(12, "minecraft:player_head", null, 1,
                GameText.of("Mayor Jerry"), List.of(GameText.of("Current Mayor: Diana"))))));
        assertEquals(true, value("ritual_active"));
        assertEquals("wrong_pet", value("pet_verdict"));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void firstDigRestartsGraceAndAutopetCanResolveIt() {
        settings.set(GriffinCheck.HUD, false);
        held.set(spade);
        tab("Rabbit");
        advance(2);
        chat("You dug out a Griffin Burrow! (1/4)");
        advance(1);
        chat("Autopet equipped your [Lvl 70] Griffin! VIEW RULE");
        tab("Griffin");
        advance(5);
        assertEquals("ok", value("pet_verdict"));
        assertTrue(warnings.isEmpty());
        chat("You despawned your Griffin!");
        advance(3);
        assertEquals("no_pet", value("pet_verdict"));
        assertEquals("No Griffin pet: summon one to dig", values.get(Id.of("sbu.alert.line")).orElseThrow());
    }

    @Test
    void ministerAndHotbarWorkWithoutMayorPanel() {
        settings.set(Setting.toggle("everyday.mayor.enabled", true), false);
        game.kernel().features().refresh();
        election("Paul", Optional.of(new Minister("Diana", perk)));
        tab("Rabbit");
        var other = GriffinJudgeTest.item("NEW_SPADE", "");
        game.kernel().events().post(new InventorySnapshot(Map.of(9, spade, 8, other)));
        assertEquals("idle", value("pet_verdict"));
        settings.set(GriffinCheck.EXTRA_SPADES, "OTHER, NEW_SPADE");
        assertEquals("wrong_pet", value("pet_verdict"));
        advance(4);
        assertTrue(warnings.isEmpty());
        settings.set(GriffinCheck.SOUND, false);
        settings.set(GriffinCheck.TITLE, false);
        settings.set(GriffinCheck.WARN_ON_READY, true);
        assertEquals("ready", warnings.getFirst().get("stage"));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void restartRestoresMatchingProfileOnly() {
        chat("You are playing on profile: Apple");
        tab("Griffin");
        game.services().flush();
        healthy();
        start();
        held.set(spade);
        chat("You are playing on profile: Apple");
        assertEquals("ok", value("pet_verdict"));
        chat("You are playing on profile: Banana");
        assertEquals("unknown_pet", value("pet_verdict"));
    }

    @Test
    void disablingWithdrawsValuesAndStopsTheTimer() {
        held.set(spade);
        tab("Rabbit");
        settings.set(Setting.toggle("everyday.griffin_check.enabled", true), false);
        game.kernel().features().refresh();
        chat("You dug out a Griffin Burrow! (1/4)");
        advance(10);
        assertTrue(game.alerts().isEmpty());
        assertTrue(digs.isEmpty());
        for (String key : List.of("ritual_active", "spade_held", "griffin_ok", "griffin_rarity", "pet_verdict")) {
            assertEquals(null, value(key));
        }
    }
}
