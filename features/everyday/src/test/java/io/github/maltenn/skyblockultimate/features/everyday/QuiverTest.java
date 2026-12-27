package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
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

class QuiverTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> ninth;
    private final List<Object> warnings = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        ninth = values.publish(SkyblockValues.QUIVER_ITEM);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("quiver.low"), fields -> warnings.add(fields.get("arrows")));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void lore(String count) {
        ninth.set(ItemReader.read(Map.of("id", "ARROW"), "Selector",
                List.of("Active Arrow: Flint Arrow (" + count + ")"), 1).orElseThrow());
    }

    private long count() {
        return values.get(Quiver.ARROWS).orElseThrow();
    }

    @Test
    void loreCorrectsChatAndOnlyMarkedPreviewsCount() {
        lore("1,440");
        assertEquals(50.0, values.get(Quiver.PERCENT).orElseThrow());
        chat("Jax forged Flint Arrow x386 for 1,930 Coins!");
        chat("You've added Flint Arrow x42 to your quiver!");
        assertEquals(1868, count());
        lore("1,800");
        assertEquals(1800, count());
        List<String> remaining = List.of("Arrows Remaining: 1,327");
        ninth.set(ItemReader.read(Map.of("id", "ARROW"), "Ice Arrow", remaining, 1).orElseThrow());
        assertEquals(1800, count());
        ninth.set(ItemReader.read(Map.of("id", "ARROW", "quiver_arrow", 1), "Ice Arrow", remaining, 1).orElseThrow());
        assertEquals("Ice Arrow", values.get(Quiver.TYPE).orElseThrow());
        assertEquals(1327, count());
        chat("You filled your quiver with 1,253 extra arrows!");
        assertEquals(2580, count());
        chat("Your favorite arrow has been reset!");
        assertTrue(values.get(Quiver.TYPE).isEmpty());
        chat("You set your selected arrow type to Flint Arrow!");
        assertEquals(1800, count());
        chat("QUIVER! You have run out of Flint Arrows!");
        assertEquals(0, count());
        chat("You set your selected arrow type to Ice Arrow!");
        assertEquals(2580, count());
        chat("Cleared your quiver!");
        assertEquals(0, count());
    }

    @Test
    void resyncReplacesOnlyVisibleTypes() {
        lore("900");
        chat("You've added Ice Arrow x700 to your quiver!");
        game.accept(new Facts.MenuOpened(2, GameText.of("(2/2) Quiver"), 54));
        game.accept(new Facts.MenuContents(2, List.of(
                new SlotItem(1, "minecraft:arrow", "ICE_ARROW", 64, GameText.of("Ice Arrow"), List.of()),
                new SlotItem(2, "minecraft:arrow", "ICE_ARROW", 12, GameText.of("Ice Arrow"), List.of()))));
        assertEquals(900, count());
        chat("You set your selected arrow type to Ice Arrow!");
        assertEquals(76, count());
    }

    @Test
    void refillRearmsButServerEchoAndIdleDoNot() {
        game.kernel().settings().set(Quiver.MINUTES, 0L);
        lore("201");
        lore("200");
        lore("120");
        chat("You only have 50 Arrows left in your Quiver!");
        game.ticks(700);
        lore("100");
        assertEquals(List.of(200L), warnings);
        game.services().triggers().fire(Id.of("dungeon.run_finished"), Map.of());
        lore("201");
        lore("199");
        assertEquals(List.of(200L, 100L, 199L), warnings);
    }

    @Test
    void serverOnlyFiresRuleWithoutLocalAlert() {
        game.kernel().settings().set(Quiver.WARN, 0L);
        game.kernel().settings().set(Quiver.MINUTES, 0L);
        chat("You only have 10 Arrows left in your Quiver!");
        chat("You don't have any more Arrows left in your Quiver!");
        assertEquals(List.of(10L), warnings);
        assertEquals(0, count());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void timeWarningSurvivesIdleWithoutPublishingStaleRate() {
        lore("1100");
        now = now.plusSeconds(30);
        lore("1000");
        assertEquals(200.0, values.get(Quiver.RATE).orElseThrow());
        assertEquals(5.0, values.get(Quiver.ETA).orElseThrow());
        now = now.plusSeconds(61);
        game.ticks(20);
        assertTrue(values.get(Quiver.ETA).isEmpty());
        lore("990");
        now = now.plusSeconds(10);
        lore("900");
        assertEquals(List.of(1000L), warnings);
    }

    @Test
    void profileAndRestartRestoreSelectionAndOtherTypes() {
        chat("You are playing on profile: Apple");
        lore("600");
        chat("You've added Ice Arrow x500 to your quiver!");
        chat("You are playing on profile: Banana");
        assertTrue(values.get(Quiver.ARROWS).isEmpty());
        lore("700");
        game.services().flush();
        start();
        chat("You are playing on profile: Apple");
        assertEquals(600, count());
        chat("You set your selected arrow type to Ice Arrow!");
        assertEquals(500, count());
        chat("You are playing on profile: Banana");
        assertEquals(700, count());
        assertTrue(values.get(Quiver.RATE).isEmpty());
    }

    @Test
    void serverWarningBeforeNamedLoreDoesNotDoubleFire() {
        chat("You only have 50 Arrows left in your Quiver!");
        lore("49");
        assertEquals(List.of(50L), warnings);
    }

    @Test
    void earlyLorePreservesOtherTypesWhenProfileArrives() {
        chat("You are playing on profile: Apple");
        lore("800");
        chat("You've added Ice Arrow x500 to your quiver!");
        game.services().flush();
        start();
        lore("780");
        chat("You are playing on profile: Apple");
        assertEquals(780, count());
        chat("You set your selected arrow type to Ice Arrow!");
        assertEquals(500, count());
    }

    @Test
    void visibilityChecksHeldAndInventoryAndExcludesDungeonProps() {
        lore("900");
        var held = values.publish(SkyblockValues.HELD_ITEM);
        List<String> category = List.of("LEGENDARY DUNGEON BOW");
        for (String id : List.of("BOSS_SPIRIT_BOW", "CRYPT_BOW")) {
            held.set(ItemReader.read(Map.of("id", id), "Bow", category, 1).orElseThrow());
            assertEquals(Element.EMPTY, Quiver.content(values));
        }
        var bow = ItemReader.read(Map.of("id", "TERMINATOR"), "Terminator", category, 1).orElseThrow();
        held.set(bow);
        assertNotEquals(Element.EMPTY, Quiver.content(values));
        held.clear();
        assertEquals(Element.EMPTY, Quiver.content(values));
        game.services().setInventory(match -> match.test(bow));
        game.kernel().settings().set(Quiver.SHOW, "bow_in_inventory");
        assertNotEquals(Element.EMPTY, Quiver.content(values));
    }

    /** Hypixel opens a new connection on every island change. */
    private void warp() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_3", null));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
    }


    @Test
    void warpDoesNotRepeatTheWarning() {
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        lore("100");
        assertEquals(List.of(100L), warnings);
        ninth.clear();
        warp();
        lore("99");
        assertEquals(List.of(100L), warnings);
        ninth.clear();
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "hub", null));
        // The arrow can arrive before the profile line.
        lore("98");
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        lore("97");
        assertEquals(List.of(100L), warnings);
        lore("2,000");
        lore("90");
        assertEquals(List.of(100L, 90L), warnings);
    }

    @Test
    void anotherProfileAfterAWarpWarnsAgain() {
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        lore("100");
        ninth.clear();
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "hub", null));
        chat("You are playing on profile: Banana");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        lore("80");
        assertEquals(List.of(100L, 80L), warnings);
    }

    @Test
    void theArrowSlotShowsTheWholeQuiver() {
        var arrow = ItemReader.read(Map.of("id", "ARROW", "quiver_arrow", 1), "Flint Arrow", List.of(), 64);
        var other = ItemReader.read(Map.of("id", "ARROW"), "Flint Arrow", List.of(), 64);
        var slots = game.services().slotOverlays();
        assertEquals(Optional.empty(), slots.playerSlotDecoration(8, arrow, SlotSurface.HOTBAR), "not known yet");
        lore("1,999");
        assertEquals(Optional.of(SlotDecoration.text("1.9k", 0xFFFFFF)), slots.playerSlotDecoration(8, arrow, SlotSurface.HOTBAR));
        assertEquals(Optional.empty(), slots.playerSlotDecoration(7, arrow, SlotSurface.HOTBAR));
        assertEquals(Optional.empty(), slots.playerSlotDecoration(8, other, SlotSurface.HOTBAR));
        lore("150");
        assertEquals(Optional.of(SlotDecoration.text("150", 0xFF5555)), slots.playerSlotDecoration(8, arrow, SlotSurface.HOTBAR));
        game.kernel().settings().set(Quiver.WARN, 100L);
        assertEquals(Optional.of(SlotDecoration.text("150", 0xFFFFFF)), slots.playerSlotDecoration(8, arrow, SlotSurface.HOTBAR));
        game.kernel().settings().set(Quiver.SLOT, false);
        assertEquals(Optional.empty(), slots.playerSlotDecoration(8, arrow, SlotSurface.HOTBAR));
    }

    @Test
    void aKuudraRunReminds() {
        lore("150");
        assertEquals(List.of(150L), warnings);
        game.services().triggers().fire(Id.of("kuudra.run_done"), Map.of());
        assertEquals(List.of(150L, 150L), warnings);
        lore("2,000");
        game.services().triggers().fire(Id.of("kuudra.run_done"), Map.of());
        assertEquals(2, warnings.size());
    }

    /** Kuudra's arrow check and the ready-made Arrows line of the scoreboard ask for the count. */
    @Test
    void othersStillKnowTheArrowsWithoutTheQuiver() {
        game.kernel().settings().set(Setting.toggle("everyday.quiver.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        lore("1,440");
        assertEquals(1440, count());
        lore("150");
        assertEquals(150, count());
        chat("QUIVER! You have run out of Flint Arrows!");
        assertEquals(0, count());
        game.services().triggers().fire(Id.of("dungeon.run_finished"), java.util.Map.of());
        game.ticks(20);
        assertEquals(List.of(), warnings);
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.said());
    }
}
