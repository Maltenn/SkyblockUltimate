package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LotteryTest {
    private static final String A = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String B = "691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String CURRENT = "Your Current Effect";
    private static final String HEADER = "New day! Your Lottery buff changed!";
    private static final String SWEEP = "New buff: Gain +10\uE023 Sweep.";
    private static final String HELIX = "New buff: Gain +50\uE054 Helix Fortune.";
    private static final Instant NEXT = SkyblockCalendar.startOfDay(200001);
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private final List<Object> lines = new ArrayList<>();
    private Instant now = NEXT.minusSeconds(742);
    private ReplayHarness game;
    private Values values;
    @TempDir Path folder;

    @BeforeEach void open() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("foraging.lottery_changed"), changes::add);
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(lines::add));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void attach() { chat("Profile ID: " + A); }
    private <T> T get(ValueKey<T> key) { return values.get(key).orElseThrow(); }

    private void menu(String name, String... lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Heart of the Forest"), 54));
        var item = new SlotItem(1, "minecraft:stone", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
        game.accept(new Facts.MenuContents(1, List.of(item)));
    }

    @Test void pairedChatAndBothLiveRolls() {
        attach();
        chat("New day! Your Sky Mall buff changed!");
        chat(SWEEP);
        assertEquals("unknown", get(Lottery.STATE));
        chat("New day! Your Sky Mall buff changed!");
        chat("New buff: Gain +50☘ Mining Fortune.");
        chat(HEADER);
        chat(SWEEP);
        chat("New day! Your Beekeeper buff changed!");
        chat("New buff: Honeyhives refill 20% faster.");
        assertEquals("refill", get(Lottery.BEE_KIND));
        assertEquals("Beekeeper +20%", get(Lottery.BEE));
        assertEquals(List.of(Map.of("kind", "sweep", "text", "+10 Sweep", "source", "chat", "here", false)), changes);
        chat(HELIX);
        assertEquals("helix", get(Lottery.KIND));
        assertEquals("+50 Helix Fortune", get(Lottery.LABEL));
        chat("New buff: Gain +51 Helix Fortune.");
        assertEquals(2, changes.size());
        assertEquals("+51 Helix Fortune", get(Lottery.LABEL));
    }

    @Test void unknownWordingRequiresFreshSingleUseHeader() {
        attach();
        chat(HEADER);
        now = now.plusMillis(3001);
        chat("New buff: Gain +30 Mystery.");
        assertTrue(changes.isEmpty());
        chat(HEADER);
        now = now.plusSeconds(3);
        chat("New buff: Gain +30\uE054 Mystery.");
        chat("New buff: Gain +70 Other.");
        assertEquals("active", get(Lottery.STATE));
        assertEquals("unknown", get(Lottery.KIND));
        assertEquals("+30 Mystery", get(Lottery.LABEL));
        chat("New day! Your Beekeeper buff changed!");
        chat("New buff: More bees.");
        assertEquals("More bees", get(Lottery.BEE));
        assertEquals(1, changes.size());
    }

    @Test void earlyRollAndMissedMidnight() {
        attach();
        now = NEXT.minusSeconds(1);
        chat(HEADER);
        chat(SWEEP);
        menu("Lottery", CURRENT, "■ Gain +50 Fig Fortune.", "", "ENABLED");
        assertEquals("sweep", get(Lottery.KIND));
        assertEquals(1201L, get(Lottery.LEFT));
        now = NEXT.plusSeconds(1199);
        game.ticks(20);
        assertEquals(1L, get(Lottery.LEFT));
        assertEquals("active", get(Lottery.STATE));
        now = NEXT.plusSeconds(1200);
        game.ticks(20);
        assertEquals("stale", get(Lottery.STATE));
        assertTrue(values.get(Lottery.LEFT).isEmpty());
        assertTrue(values.get(Lottery.KIND).isEmpty());
        assertTrue(values.get(Lottery.LABEL).isEmpty());
        chat(SWEEP);
        assertEquals(2, changes.size());
    }

    @Test void currentSectionOnlyAndPerkStates() {
        game.warp("mini2", "foraging_2", "Apple", A);
        menu("Lottery", "■ Gain +10 Sweep.", CURRENT, "■ Gain +50 ☘ Mangrove Fortune.", "", "ENABLED");
        assertEquals("mangrove", get(Lottery.KIND));
        assertEquals(true, get(Lottery.HERE));
        assertEquals("menu", changes.getFirst().get("source"));
        menu("Lottery", "■ Gain +10 Sweep.", "ENABLED");
        assertEquals("mangrove", get(Lottery.KIND));
        menu("Beekeeper", CURRENT, "■ Trees lathered with Honeycomb", "have a 35% chance to attract",
                "a second \uE023 Critter.", "", "ENABLED");
        assertEquals("35% second Critter", get(Lottery.BEE));
        menu("Lottery", "DISABLED");
        assertEquals("off", get(Lottery.STATE));
        assertFalse(get(Lottery.SHOW));
        menu("Lottery", "LOCKED");
        assertEquals("locked", get(Lottery.STATE));
        menu("Beekeeper", "Click to unlock!");
        assertEquals("locked", get(Lottery.BEE_STATE));
        assertTrue(values.get(Lottery.BEE).isEmpty());
        menu("Lottery", CURRENT, "■ Gain +50 Mangrove Fortune.");
        assertEquals(1, changes.size());
    }

    @Test void waitsForProfileAndSeparatesRolls() {
        chat(SWEEP);
        chat("New buff: Honeyhives refill 25% faster.");
        assertTrue(changes.isEmpty());
        chat("You are playing on profile: Apple");
        attach();
        assertEquals("sweep", get(Lottery.KIND));
        chat("You are playing on profile: Pear");
        assertTrue(values.get(Lottery.KIND).isEmpty());
        chat(HELIX);
        chat("Profile ID: " + B);
        assertEquals("helix", get(Lottery.KIND));
        assertTrue(values.get(Lottery.BEE).isEmpty());
        game.warp("mini2", "hub", "Apple", A);
        assertEquals("sweep", get(Lottery.KIND));
        assertEquals("Beekeeper +25%", get(Lottery.BEE));
        assertEquals(2, changes.size());
    }

    @Test void silentByDefaultAndIslandSpecific() {
        attach();
        chat(HELIX);
        game.warp("mini2", "foraging_2", "Apple", A).ticks(20);
        assertFalse(get(Lottery.HERE));
        assertTrue(get(Lottery.SHOW));
        chat("New buff: Gain +50☘ Fig Fortune.");
        assertTrue(get(Lottery.HERE));
        game.warp("mini3", "foraging_3", "Apple", A).ticks(20);
        assertFalse(get(Lottery.HERE));
        chat(HELIX);
        assertTrue(get(Lottery.HERE));
        game.kernel().settings().set(Lottery.HUD, false);
        assertFalse(get(Lottery.SHOW));
        assertTrue(lines.isEmpty());
    }

    @Test void quietArrivalAndStaleRowsUntilMenuRefresh() {
        attach();
        chat(SWEEP);
        chat("New buff: Honeyhives refill 20% faster.");
        game.warp("mini4", "foraging_1", "Apple", A).ticks(20);
        assertTrue(get(Lottery.HERE));
        assertTrue(lines.isEmpty());
        now = NEXT;
        game.ticks(20);
        assertTrue(get(Lottery.SHOW));
        assertFalse(get(Lottery.HERE));
        assertEquals("stale", get(Lottery.BEE_STATE));
        assertTrue(values.get(Lottery.BEE).isEmpty());
        assertTrue(values.get(Lottery.BEE_KIND).isEmpty());
        game.kernel().settings().set(Lottery.ARRIVAL, true);
        menu("Lottery", CURRENT, "■ Gain +10 Sweep.", "ENABLED");
        game.ticks(20);
        assertTrue(lines.isEmpty());
        assertEquals(2, changes.size());
        assertTrue(get(Lottery.HERE));
    }

    @Test void oncePerDayAcrossWarpsAndRestart() {
        attach();
        game.kernel().settings().set(Lottery.ARRIVAL, true);
        chat(SWEEP);
        for (int pass = 0; pass < 2; pass++) {
            for (String mode : List.of("foraging_2", "foraging_3", "foraging_1", "hub")) {
                game.warp("mini" + mode, mode, "Apple", A).ticks(20);
                assertEquals("active", get(Lottery.STATE));
                assertEquals(!mode.equals("hub"), get(Lottery.HERE));
                assertEquals(!mode.equals("hub"), get(Lottery.SHOW));
                menu("Lottery", CURRENT, "■ Gain +10 Sweep.", "", "ENABLED");
                assertEquals(1, changes.size());
                assertEquals(List.of("Lottery: +10 Sweep"), lines);
            }
            if (pass == 0) {
                game.accept(new Facts.Connection(false));
                game.services().flush();
                healthy();
                open();
                game.kernel().settings().set(Lottery.ARRIVAL, true);
            }
        }
    }
}
