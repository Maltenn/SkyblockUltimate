package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.DaggerAdviceTest.item;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VengeanceTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private int boss = 20;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "crimson_isle", null));
        held.set(item("BURSTFIRE_DAGGER", "Attuned: Ashen"));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static Facts.SeenEntity tag(int id, String text, double y) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.NAME_TAG, text, 3, y, 3, 0.5, 1.975);
    }

    private void see(String owner, String shield) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(boss, Facts.SeenEntity.MOB, null, 3, 64, 3, 0.6, 2.9),
                tag(boss + 1, "☠ Inferno Demonlord 15M❤", 67.4), tag(boss + 2, shield, 67.1),
                tag(boss + 3, "Spawned by: " + owner, 66.8))));
    }

    private void pass(int ticks) {
        now = now.plusMillis(ticks * 50L);
        game.ticks(ticks);
    }

    private double left() {
        return values.get(Vengeance.SECONDS).orElse(-1.0);
    }

    private String card() {
        return SlayerTracker.content(values).toString();
    }

    @Test
    void countsFromTheFirstHitAndSaysWhenTheShieldMustGo() {
        see("Me", "ASHEN ♨8");
        assertEquals(-1, left());
        pass(4);
        see("Me", "ASHEN ♨7");
        assertEquals(6.0, left(), 0.01);
        assertTrue(card().contains("Break shield · 6.0s"), card());
        pass(20);
        see("Me", "ASHEN ♨3");
        assertEquals(5.0, left(), 0.01);
        pass(20);
        see("Me", "SPIRIT ♨8");
        assertTrue(values.get(Vengeance.READY).orElseThrow());
        assertTrue(card().contains("in 4.0s"), card());
        for (int i = 0; i < 8; i++) {
            pass(10);
            see("Me", "SPIRIT ♨5");
        }
        assertEquals(-1, left());
        assertFalse(card().contains("Vengeance"));
    }

    @Test
    void onlyFireOnYourOwnBossFromTheStart() {
        see("Alex", "ASHEN ♨8");
        see("Alex", "ASHEN ♨7");
        assertEquals(-1, left());
        boss = 40;
        see("Me", "ASHEN ♨5");
        see("Me", "ASHEN ♨4");
        assertEquals(-1, left());
        see("Me", "SPIRIT ♨8");
        see("Me", "SPIRIT ♨7");
        assertEquals(-1, left());
        held.set(item("HEARTMAW_DAGGER", "Attuned: Spirit"));
        see("Me", "AURIC ♨7");
        assertEquals(-1, left());
        held.set(item("FIREDUST_DAGGER", "Attuned: Auric"));
        see("Me", "AURIC ♨6");
        assertEquals(-1, left());
        see("Me", "CRYSTAL ♨8");
        held.set(item("FIREDUST_DAGGER", "Attuned: Ashen"));
        see("Me", "ASHEN ♨7");
        assertEquals(6.0, left(), 0.01);
    }

    @Test
    void immunityTheEndOfTheFightAndTheSwitchStopIt() {
        see("Me", "ASHEN ♨8");
        see("Me", "ASHEN ♨7");
        see("Me", "IMMUNE");
        assertEquals(-1, left());
        see("Me", "ASHEN ♨8");
        see("Me", "ASHEN ♨7");
        assertEquals(6.0, left(), 0.01);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        pass(50);
        assertEquals(-1, left());
        see("Me", "SPIRIT ♨8");
        see("Me", "AURIC ♨8");
        held.set(item("FIREDUST_DAGGER"));
        see("Me", "AURIC ♨7");
        assertEquals(6.0, left(), 0.01);
        game.kernel().services().get(Settings.class).set(BlazeDaggers.VENGEANCE, false);
        assertEquals(-1, left());
        see("Me", "ASHEN ♨7");
        assertEquals(-1, left());
    }
}
