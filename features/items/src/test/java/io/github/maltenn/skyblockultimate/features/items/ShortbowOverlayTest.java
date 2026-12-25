package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.BowPatterns;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.render.CooldownShadeRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShortbowOverlayTest {
    private static final String INSTANT = "Shortbow: Instantly shoots!";
    private final Setting<Boolean> enabled = Setting.toggle("items.shortbow_overlay.enabled", true);
    private ReplayHarness harness;
    private CooldownShadeRegistry shades;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        shades = harness.services().cooldownShades();
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        harness.ticks(20);
    }

    private void enable(boolean on) {
        harness.kernel().services().get(Settings.class).set(enabled, on);
        harness.kernel().features().refresh();
    }

    private static SkyblockItem item(String id, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), id, List.of(lore), 1).orElseThrow();
    }

    @Test
    void onlyBowsWithTheWholeLineLoseTheShade() {
        assertTrue(shades.hides(item("JUJU_SHORTBOW", "Damage: +310", "", INSTANT, "", "EPIC BOW")));
        assertTrue(shades.hides(item("ITEM_SPIRIT_BOW", INSTANT, "", "LEGENDARY DUNGEON BOW")));
        assertTrue(shades.hides(item("TERMINATOR", INSTANT, "", "a MYTHIC DUNGEON BOW a")), "recombobulated");
        assertTrue(shades.hides(item("TERMINATOR", INSTANT, "", "LEGENDARY BOW", "-----------------",
                "Seller: Test", "Buy it now: 1 coins")), "in the Auction House");

        assertFalse(shades.hides(item("RUNAANS_BOW", "Shoots 3 arrows at a time!", "", "LEGENDARY BOW")));
        assertFalse(shades.hides(item("ENDER_PEARL", "COMMON")));
        assertFalse(shades.hides(item("NOTE", INSTANT, "", "RARE SWORD")), "another item with the line");
        assertFalse(shades.hides(item("ELBOW", INSTANT, "", "RARE CROSSBOW")));
        assertFalse(shades.hides(item("BOW", "Not a " + INSTANT, "", "RARE BOW")), "a longer line");
    }

    @Test
    void newLoreIsANewAnswer() {
        assertFalse(shades.hides(item("BOW", "Loading", "", "RARE BOW")));
        assertTrue(shades.hides(item("BOW", INSTANT, "", "RARE BOW")));
        assertFalse(shades.hides(item("BOW", "Loading", "", "RARE BOW")));
    }

    @Test
    void followsTheSwitchWarpsAndLeavingSkyblock() {
        var bow = item("JUJU_SHORTBOW", INSTANT, "", "EPIC BOW");
        assertTrue(shades.hides(bow), "on by default");
        enable(false);
        assertTrue(shades.isEmpty());
        assertFalse(shades.hides(bow));
        enable(true);
        assertTrue(shades.hides(bow));
        harness.warp("mini2B", "dynamic", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertTrue(shades.hides(bow));
        harness.accept(new Facts.Location("lobby", "LOBBY", null, null, null));
        harness.ticks(20);
        assertTrue(shades.isEmpty());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
        assertTrue(harness.alerts().isEmpty(), harness.alerts().toString());
    }

    @Test
    void lineIsInTheCatalogue() {
        assertTrue(harness.session().patterns().entries().stream().anyMatch(entry ->
                entry.declared() == BowPatterns.INSTANT && entry.confidence() == Confidence.OBSERVED));
    }
}
