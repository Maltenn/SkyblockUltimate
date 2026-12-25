package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import java.util.Optional;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FossilProfitTest {
    private static final String FIRST = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String SECOND = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Settings settings;
    private Tracker tracker;
    private Values values;
    private final List<Map<String, Object>> runs = new ArrayList<>();
    private final List<Map<String, Object>> valuable = new ArrayList<>();

    private final List<Map<String, Object>> fossils = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        island(MiningTab.DWARVEN_MINES);
        chat(FIRST);
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        settings.set(FossilProfit.FOSSIL_ALERT, true);
        tracker = replay.kernel().services().get(Trackers.class).tracker(Id.of("mining_fossil_profit"));
        replay.services().triggers().listen(Id.of("mining.fossil_profit_dig"), runs::add);
        replay.services().triggers().listen(Id.of("mining.fossil_profit_valuable"), valuable::add);
        replay.services().triggers().listen(Id.of("mining.fossil_profit_fossil"), fossils::add);
        replay.prices().bazaar("SUSPICIOUS_SCRAP", 10000, 5000)
                .name("TUSK", "Tusk Fossil").lowestBin("TUSK", 1200000);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void island(String id) {
        replay.accept(new Facts.Location("mini12B", "SKYBLOCK", null, id, null));
    }

    private void chat(String line) {
        replay.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void charges(int n, double progress) {
        replay.accept(new Facts.MenuContents(1, List.of(new SlotItem(4, "minecraft:stone", null, 1,
                GameText.of("Chisel"), List.of(GameText.of("Chisel Charges Remaining: " + n),
                        GameText.of("Fossil Excavation Progress: " + progress + "%"))))));
    }

    private void empty() { chat("You didn't find anything. Maybe next time!"); }

    @Test
    void fullBlockFreezesChargesAtHeader() {
        replay.accept(new Facts.MenuOpened(1, GameText.of("Fossil Excavator"), 54));
        charges(18, 0);
        charges(4, 8.3);
        assertEquals(4L, values.get(FossilProfit.CHARGES_LEFT).orElseThrow());
        assertEquals(8.3, values.get(FossilProfit.PROGRESS).orElseThrow());
        chat("  EXCAVATION COMPLETE ");
        replay.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(FossilProfit.CHARGES_LEFT).isEmpty());
        chat("    Tusk Fossil");
        chat("    Fossil Essence x12");
        chat("    Glacite Powder x400");
        chat("▬".repeat(64));
        assertEquals(List.of(Map.of("profit", 1191200L, "loot", 1201200L, "cost", 10000L,
                "charges", 14L, "fossils", 1L, "empty", false, "partial", false)), runs);
        assertEquals(List.of(Map.of("fossil", "Tusk Fossil", "count", 1L)), fossils);
        assertEquals(1200000L, valuable.getFirst().get("value"));
        assertEquals(14.0, values.get(FossilProfit.CHARGES_AVG).orElseThrow());
        assertEquals(12L, values.get(FossilProfit.DUST).orElseThrow());
        assertEquals(400L, values.get(FossilProfit.POWDER).orElseThrow());
        assertEquals(1191200L, values.get(FossilProfit.PROFIT).orElseThrow());
        assertEquals(18, tracker.session("charges_max"));
        assertEquals(1, replay.alerts().stream().filter(s -> s.startsWith("chat ")).count());
        // One card, also when the fossil is valuable.
        assertEquals(1, replay.alerts().stream().filter("title Tusk Fossil!"::equals).count());
        assertTrue(replay.hovers().getFirst().contains("Suspicious Scrap −10k"));
        now = now.plusSeconds(30);
        empty();
        assertEquals(14.0, values.get(FossilProfit.CHARGES_AVG).orElseThrow());
        assertEquals(590600L, values.get(FossilProfit.PROFIT_PER_DIG).orElseThrow());
        assertEquals(1191200L, values.get(FossilProfit.BEST).orElseThrow());
        assertTrue(values.get(FossilProfit.PROFIT_PER_HOUR).orElseThrow() > 0);
    }

    @Test
    void resetAndProfileScope() {
        assertTrue(values.get(FossilProfit.PROFIT_PER_DIG).isEmpty());
        empty();
        assertEquals(true, runs.getFirst().get("empty"));
        assertEquals(-1L, runs.getFirst().get("charges"));
        assertEquals(-10000L, values.get(FossilProfit.BEST).orElseThrow());
        assertEquals(1L, values.get(FossilProfit.EMPTY_DIGS).orElseThrow());
        assertTrue(values.get(FossilProfit.CHARGES_AVG).isEmpty());
        replay.services().triggers().fire(Id.of("mining.fossil_profit_reset"), Map.of());
        assertEquals(0L, values.get(FossilProfit.DIGS).orElseThrow());
        assertEquals(1L, values.get(FossilProfit.DIGS_TOTAL).orElseThrow());
        empty();
        assertEquals(-20000L, values.get(FossilProfit.TOTAL).orElseThrow());
        chat(SECOND);
        assertTrue(values.get(FossilProfit.LAST).isEmpty());
        assertEquals(0L, values.get(FossilProfit.DIGS).orElseThrow());
        assertEquals(0L, values.get(FossilProfit.TOTAL).orElseThrow());
        chat(FIRST);
        assertEquals(2L, values.get(FossilProfit.DIGS_TOTAL).orElseThrow());
    }

    @Test
    void findsAreIndependent() {
        island(MiningTab.MINESHAFT);
        chat("EXCAVATOR! You found a Suspicious Scrap!");
        assertEquals(0, tracker.session("scraps_used"));
        island(MiningTab.DWARVEN_MINES);
        empty();
        assertEquals(1L, values.get(FossilProfit.SCRAP_FOUND).orElseThrow());
        assertEquals(1L, values.get(FossilProfit.SCRAP_USED).orElseThrow());
        assertTrue(FossilProfit.content(values).toString().contains("1 used · 1 found"));
    }

    @Test
    void settingsAffectPresentationOnly() {
        settings.set(FossilProfit.CHAT, false);
        settings.set(FossilProfit.VALUABLE_ALERT, false);
        settings.set(FossilProfit.FOSSIL_ALERT, false);
        settings.set(FossilProfit.ONLY_CENTER, true);
        chat("  EXCAVATION COMPLETE");
        chat("    Tusk Fossil");
        chat("▬".repeat(64));
        assertEquals(1, valuable.size());
        assertEquals(1, fossils.size());
        assertEquals(List.of(), replay.alerts());
        assertEquals(Element.EMPTY, FossilProfit.content(values));
        settings.set(FossilProfit.ONLY_CENTER, false);
        assertNotEquals(Element.EMPTY, FossilProfit.content(values));
        settings.set(FossilProfit.HUD, false);
        assertEquals(Element.EMPTY, FossilProfit.content(values));
    }

    @Test
    void partialAtTimeout() {
        chat("  EXCAVATION COMPLETE");
        chat("    Enchanted Book");
        now = now.plusSeconds(3);
        replay.ticks(5);
        chat("▬".repeat(64));
        assertEquals(1, runs.size());
        assertEquals(true, runs.getFirst().get("partial"));
        assertEquals(1, tracker.session("unpriced.Enchanted Book"));
        assertEquals("Enchanted Book", values.get(FossilProfit.UNPRICED).orElseThrow());
        assertTrue(values.get(FossilProfit.LAST).orElseThrow().contains(", some unknown"));
    }

    @Test
    void unrelatedBlocksAndAbandonedMenu() {
        replay.accept(new Facts.MenuOpened(1, GameText.of("Fossil Excavator"), 54));
        charges(18, 0);
        replay.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(FossilProfit.PROGRESS).isEmpty());
        chat("  EXCAVATION COMPLETE");
        island(MiningTab.MINESHAFT);
        chat("  UMBER CORPSE LOOT!");
        chat("    Glacite Jewel");
        chat("▬".repeat(64));
        island("crystal_hollows");
        chat("  CRYSTAL NUCLEUS LOOT BUNDLE");
        chat("    Pickonimbus 2000");
        chat("▬".repeat(64));
        island(MiningTab.DWARVEN_MINES);
        chat("    Tusk Fossil");
        chat("▬".repeat(64));
        assertTrue(runs.isEmpty());
        assertEquals(0, tracker.session("excavations"));
    }

    @Test
    void cardUsesProfitToneAndUnknownCharges() {
        assertEquals(Element.EMPTY, FossilProfit.content(values));
        for (long n : List.of(-1L, 0L, 1L)) {
            ValueReader fake = new ValueReader() {
                @Override
                public <T> Optional<T> get(ValueKey<T> key) {
                    if (key.equals(FossilProfit.DIGS)) return Optional.of(key.type().cast(1L));
                    if (key.equals(FossilProfit.PROFIT)) return Optional.of(key.type().cast(n));
                    return Optional.empty();
                }
            };
            var card = FossilProfit.content(fake);
            assertTrue(card.toString().contains("not seen") && card.toString().contains("text=Excavator"));
            assertTrue(hasTone(card, n > 0 ? Tone.SUCCESS : n < 0 ? Tone.DANGER : Tone.NEUTRAL));
            assertFalse(hasTone(card, Tone.WARNING)); // a cost is not a warning
        }
    }

    private static boolean hasTone(Element element, Tone tone) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().anyMatch(s -> s.color().equals(tone.text()));
            case Element.Box box -> hasTone(box.child(), tone);
            case Element.Flow flow -> flow.children().stream().anyMatch(e -> hasTone(e, tone));
            default -> false;
        };
    }
}
