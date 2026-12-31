package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.combat.DaggerAdviceTest.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class GummyTest {
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "crimson_isle", null));
        values = game.session().values();
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.services().triggers().listen(Id.of("slayer.no_smoldering"), events::add);
    }

    private void quest(String area, String boss) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + area),
                GameText.of("Slayer Quest"), GameText.of(boss), GameText.of("100/2000 Combat XP"))));
    }

    private void hit(int count) {
        game.kernel().events().post(new EntityAttacked(1, new Vec3(0, 64, 0), 0));
        assertEquals(List.of(), game.errors());
        assertEquals(count, events.size());
    }

    @Test
    void blazeRequiresKnownAbsenceAndWeapon() {
        quest("Smoldering Tomb", "Inferno Demonlord IV");
        held.set(item("BLADE", "Gain +45☯ Combat Wisdom against"));
        hit(0); // everyday.effects off
        var seconds = values.publish(SlayerWrong.SMOLDERING);
        seconds.set(0L);
        held.clear();
        hit(0);
        held.set(item("REHEATED_GUMMY_POLAR_BEAR", "Smoldering Polarization I (1:00:00)",
                "Grants +10☯ Combat Wisdom against", "Blazes and pacifies nearby Blazes", "while fighting Inferno Demonlord."));
        hit(0);
        held.set(new SkyblockItem("PET", Optional.empty(), "Pet", List.of("Grants +50☯ Combat Wisdom towards"),
                1, Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.of(new PetInfo("BLAZE", Rarity.LEGENDARY, OptionalInt.empty(), 0,
                        Optional.empty(), Optional.empty())), Map.of()));
        hit(0);
        game.services().setInventory(match -> match.test(item("REHEATED_GUMMY_POLAR_BEAR")));
        held.set(item("BLADE", "+45☯ Combat Wisdom against"));
        hit(1);
        hit(1);
        assertEquals("blaze", events.getFirst().get("reason"));
        assertTrue(game.alerts().stream().anyMatch(line -> line.contains("one is in your bag")));
        game.warp("mini1", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        quest("The Wasteland", "Inferno Demonlord IV");
        hit(1);
        seconds.set(2L);
        hit(1);
        seconds.set(0L);
        hit(2);
        game.accept(new Facts.Chat(GameText.of("SLAYER QUEST COMPLETE!"), false));
        game.accept(new Facts.Chat(GameText.of("SLAYER QUEST STARTED!"), false));
        hit(2); // Marc's recording 2026-12-30: 178 bosses, 178 times the same line
        game.accept(new Facts.Chat(GameText.of("SLAYER QUEST COMPLETE!"), false));
        seconds.set(1L);
        seconds.set(0L);
        hit(2);
    }

    @Test
    void habaneroNeedsRightIslandAndWornEnchant() {
        values.publish(SlayerWrong.SMOLDERING).set(0L);
        held.set(item("BLADE", "Grants +55☯ Combat Wisdom towards"));
        quest("The Wasteland", "Revenant Horror IV");
        var armor = values.publish(SkyblockValues.ARMOR_BOOTS);
        var boots = new SkyblockItem("BOOTS", Optional.empty(), "Boots", List.of(
                "Gain +4✯ Magic Find while killing Slayer", "Bosses with Slayer Weapons if Smoldering",
                "Polarization is active."), 1, Optional.empty(), "", false, Optional.empty(), 0, 0, false,
                Map.of("ultimate_habanero_tactics", 1), Map.of(), List.of(), Optional.empty(), Map.of());
        armor.set(boots);
        hit(0);
        armor.clear();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.ticks(1); // the Crimson Isle features went off, one of the others reads the quest now
        quest("Graveyard", "Revenant Horror IV");
        hit(0);
        armor.set(boots);
        var settings = game.kernel().services().get(Settings.class);
        settings.set(SlayerWrong.GUMMY_HABANERO, false);
        hit(0);
        settings.set(SlayerWrong.GUMMY_HABANERO, true);
        hit(1);
        assertEquals("habanero", events.getFirst().get("reason"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "rift", null));
        quest("Oubliette", "Riftstalker Bloodfiend IV");
        hit(1);
    }
}
