package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.Invincibility.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class InvincibilityTest {
    private static final String SAVE = "Your Bonzo's Mask saved your life!";
    private static final String REKINDLE = "Your Phoenix Pet saved you from certain death!";
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.invincibility"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void localOnly() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().stream().allMatch(a -> a.startsWith("title ") || a.startsWith("line ")
                || a.equals("sound WARNING")), game.alerts().toString());
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.saver_" + suffix), events::add);
        return events;
    }

    private SkyblockItem carry(String id, String... lore) {
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), id, List.of(lore), 1).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(3, item)));
        return item;
    }

    private void advance(long millis) {
        now += millis;
        game.ticks(5);
        // The platform normally advances the slot cache separately from the kernel.
        for (int i = 0; i < 20; i++) game.services().slotOverlays().tick();
    }

    @Test
    void hubProcUsesLoreAndRemovesMarksOnceReady() {
        var proc = listen("proc");
        var ready = listen("ready");
        var lines = new ArrayList<String>();
        values.observe(LINE, line -> line.ifPresent(lines::add));
        var mask = carry("BONZO_MASK", "Cooldown: 42s");
        var slots = game.services().slotOverlays();
        game.accept(chat(SAVE));
        assertEquals(List.of("title Bonzo saved you · safe for 3.0s", "sound WARNING"), game.alerts());
        assertEquals(List.of(Map.of("saver", "bonzo", "island", "hub", "invincible_tenths", 30L,
                "cooldown_seconds", 42L, "learned", false)), proc);
        assertEquals(30L, values.get(INVINCIBLE_TENTHS).orElseThrow());
        assertEquals(0f, slots.bar(mask).orElseThrow().fill());
        assertEquals("42", slots.decoration(mask, Optional.empty()).orElseThrow().text().orElseThrow());
        assertEquals(List.of(new TooltipLine("Cooldown left: 42s", TooltipLine.GOLD)),
                game.services().tooltips().lines(mask));
        advance(3000);
        assertTrue(values.get(INVINCIBLE_TENTHS).isEmpty());
        assertEquals(39L, values.get(BONZO_SECONDS).orElseThrow());
        advance(39000);
        advance(1000);
        assertEquals(0L, values.get(BONZO_SECONDS).orElseThrow());
        assertEquals(List.of(Map.of("saver", "bonzo")), ready);
        assertEquals(List.of("Bonzo's Mask ready"), lines);
        assertTrue(slots.bar(mask).isEmpty());
        assertTrue(slots.decoration(mask, Optional.empty()).isEmpty());
        assertEquals("Ready", game.services().tooltips().lines(mask).getFirst().text());
    }

    @Test
    void swapAndRemovalWithoutGuessingFromDisappearance() {
        game.accept(chat("Party > [MVP+] Someone: " + SAVE));
        assertTrue(game.alerts().isEmpty());
        assertEquals(0L, values.get(PROCS).orElseThrow());
        carry("BONZO_MASK");
        game.accept(chat("Second Wind! Your Spirit Mask saved your life!"));
        assertEquals("Bonzo's Mask ready: swap helmets", values.get(LINE).orElseThrow());
        assertEquals("spirit", values.get(WORN).orElseThrow());
        assertEquals(1L, values.get(READY_COUNT).orElseThrow());
        carry("STARRED_SPIRIT_MASK");
        assertTrue(values.get(WORN).isEmpty());
        assertTrue(values.get(BONZO_SECONDS).isEmpty());
        assertNotSame(Element.EMPTY, content(values));
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        assertEquals(30L, values.get(SPIRIT_SECONDS).orElseThrow());
    }

    private static SkyblockItem item(String id, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), id, List.of(lore), 1).orElseThrow();
    }

    @Test
    void theReadHelmetSaysWhichMaskIsOn() {
        var helmet = values.publish(SkyblockValues.ARMOR_HELMET);
        helmet.set(item("STARRED_BONZO_MASK", "Cooldown: 42s"));
        assertEquals("bonzo", values.get(WORN).orElseThrow());
        assertEquals(0L, values.get(BONZO_SECONDS).orElseThrow(), "a worn mask counts, though no slot carries it");
        assertEquals(1L, values.get(READY_COUNT).orElseThrow());
        assertTrue(content(values).toString().contains("Worn"));
        carry("SPIRIT_MASK");
        assertEquals(2L, values.get(READY_COUNT).orElseThrow());
        assertTrue(game.alerts().isEmpty(), "putting a mask on is not news");

        game.accept(chat(SAVE));
        assertEquals(42L, values.get(BONZO_SECONDS).orElseThrow(), "cooldown from the worn mask's lore");
        assertEquals("Spirit Mask ready: swap helmets", values.get(LINE).orElseThrow());

        helmet.set(item("SPIRIT_MASK"));
        carry("STARRED_BONZO_MASK");
        assertEquals("spirit", values.get(WORN).orElseThrow());
        assertEquals(1L, values.get(READY_COUNT).orElseThrow());
        assertEquals(42L, values.get(BONZO_SECONDS).orElseThrow());

        helmet.set(item("WITHER_HELMET"));
        assertTrue(values.get(WORN).isEmpty());
        helmet.set(item("SPIRIT_MASK"));
        helmet.clear();
        assertTrue(values.get(WORN).isEmpty());
    }

    @Test
    void theSwapIsSaidWhileThePlayerIsSafe() {
        values.publish(SkyblockValues.ARMOR_HELMET).set(item("BONZO_MASK"));
        carry("SPIRIT_MASK");
        settings.set(TITLE, false);
        game.accept(chat(SAVE));
        assertEquals("Bonzo saved you · safe for 3.0s · Spirit Mask ready: swap helmets", values.get(LINE).orElseThrow());
        game.ticks(100);
        settings.set(TITLE, true);
        game.services().alerts().line("Other news", 3);
        game.accept(chat(SAVE));
        assertEquals("Spirit Mask ready: swap helmets", values.get(LINE).orElseThrow());
    }

    @Test
    void neverSuggestsTheMaskThatIsAlreadyOn() {
        values.publish(SkyblockValues.ARMOR_HELMET).set(item("SPIRIT_MASK"));
        var lines = new ArrayList<String>();
        values.observe(LINE, line -> line.ifPresent(lines::add));
        carry("SPIRIT_MASK");
        // Swapped in the moment the Bonzo's Mask saved: the read beats the message.
        game.accept(chat(SAVE));
        assertEquals("spirit", values.get(WORN).orElseThrow());
        assertEquals(List.of(), lines);
    }

    @Test
    void anUnreadableHelmetFallsBackToTheLastSave() {
        var helmet = values.publish(SkyblockValues.ARMOR_HELMET);
        helmet.set(item("SPIRIT_MASK"));
        helmet.clear();
        game.accept(chat(SAVE));
        assertEquals("bonzo", values.get(WORN).orElseThrow());
    }

    @Test
    void islandAndProfileChangesKeepTheReadMaskSilently() {
        var helmet = values.publish(SkyblockValues.ARMOR_HELMET);
        helmet.set(item("BONZO_MASK"));
        var ready = listen("ready");
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dungeon", null));
        helmet.clear();
        advance(1000);
        helmet.set(item("BONZO_MASK"));
        advance(1000);
        assertEquals("bonzo", values.get(WORN).orElseThrow());
        game.kernel().events().post(new ProfileChanged(Optional.of("A"), "B"));
        assertEquals("bonzo", values.get(WORN).orElseThrow());
        assertEquals(1L, values.get(READY_COUNT).orElseThrow());
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), ready);
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void rekindleLengthFollowsThePetLevel() {
        game.accept(chat(REKINDLE));
        assertEquals(40L, values.get(INVINCIBLE_TENTHS).orElseThrow(), "level unknown");
        game.kernel().events().post(PetReading.identity("Phoenix", 1, false));
        assertEquals(20L, values.get(INVINCIBLE_TENTHS).orElseThrow());
        game.kernel().events().post(PetReading.identity("Phoenix", 50, false));
        assertEquals(30L, values.get(INVINCIBLE_TENTHS).orElseThrow());
        settings.set(PHOENIX_INVINCIBLE, 2.5);
        assertEquals(25L, values.get(INVINCIBLE_TENTHS).orElseThrow(), "the player's own length wins");
    }

    @Test
    void phoenixOnlyWhenEnabled() {
        game.kernel().events().post(PetReading.identity("Phoenix", 100, false));
        assertEquals(0L, values.get(PHOENIX_SECONDS).orElseThrow());
        game.accept(chat(REKINDLE));
        assertEquals(60L, values.get(PHOENIX_SECONDS).orElseThrow());
        assertEquals(40L, values.get(INVINCIBLE_TENTHS).orElseThrow());
        settings.set(TRACK_PHOENIX, false);
        int alerts = game.alerts().size();
        game.accept(chat(REKINDLE));
        assertEquals(alerts, game.alerts().size());
        assertTrue(values.get(PHOENIX_SECONDS).isEmpty());
        assertSame(Element.EMPTY, content(values));
    }

    @Test
    void serverHopKeepsTimersAndProfileChangeClearsLearning() {
        var learned = listen("learned");
        settings.set(MAGE_REDUCTION, 25L);
        game.accept(chat(SAVE));
        advance(10500);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dungeon", null));
        assertEquals(260L, values.get(BONZO_SECONDS).orElseThrow());
        game.accept(chat(SAVE));
        assertEquals(List.of(Map.of("saver", "bonzo", "seconds", 10L)), learned);
        assertEquals(10L, values.get(BONZO_SECONDS).orElseThrow());
        game.kernel().events().post(new ProfileChanged(Optional.of("A"), "B"));
        assertTrue(values.get(BONZO_SECONDS).isEmpty());
        assertTrue(values.get(WORN).isEmpty());
        assertTrue(values.get(INVINCIBLE_TENTHS).isEmpty());
        assertEquals(0L, values.get(PROCS).orElseThrow());
        game.accept(chat(SAVE));
        assertEquals(270L, values.get(BONZO_SECONDS).orElseThrow());
        settings.set(Setting.toggle("dungeons.invincibility.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(PROCS, READY_COUNT, BONZO_SECONDS, SPIRIT_SECONDS, PHOENIX_SECONDS, INVINCIBLE_TENTHS)) {
            assertTrue(values.get(key).isEmpty());
        }
        assertTrue(values.get(WORN).isEmpty());
        assertSame(Element.EMPTY, content(values));
    }

    @Test
    void phoenixAlreadyOutIsKnownFromTheRightProfile() {
        var pets = game.kernel().services().get(PetHistory.class);
        var enabled = Setting.toggle("dungeons.invincibility.enabled", true);
        pets.remember("alpha-Banana", PetReading.identity("Phoenix", 100, false));
        game.accept(new Facts.HypixelHello("ALPHA"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.accept(chat("You are playing on profile: Banana"));
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(values.get(PHOENIX_SECONDS).isEmpty());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(0L, values.get(PHOENIX_SECONDS).orElseThrow());
        String id = "691d6a3b-23ea-4541-80b5-771facc73b11";
        pets.remember("alpha-" + id, PetReading.identity("Phoenix", 100, false));
        game.accept(chat("Profile ID: " + id));
        assertEquals("alpha-" + id, values.get(SkyblockValues.PROFILE_ID).orElseThrow());
        assertEquals(0L, values.get(PHOENIX_SECONDS).orElseThrow());
    }
}
