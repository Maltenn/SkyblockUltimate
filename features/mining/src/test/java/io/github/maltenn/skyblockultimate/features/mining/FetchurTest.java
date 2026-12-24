package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FetchurTest {
    private static final String MINES = MiningTab.DWARVEN_MINES;
    private static final String FIRST = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String SECOND = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String NPC = "[NPC] Fetchur: ";
    private static final String FIREWORK = NPC + "its useful during celebrations";
    private static final String THANKS = NPC + "thanks thats probably what i needed";
    private static final String TOMORROW = NPC + "come back another time, maybe tmrw";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-01T12:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, (InstantSource) () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    @AfterEach
    void check() {
        assertEquals(List.of(), game.errors());
    }

    /** Forecasts only speak to a player who has dealt with Fetchur before. */
    private void askedBefore() {
        game.services().trackers().tracker(Id.of("mining.fetchur")).setLabel("met", "yes");
    }

    @Test
    void silentUntilFetchurHasAskedOnce() {
        island(MINES);
        inventory(Map.of());
        assertFalse(get(Fetchur.SHOW));
        assertEquals(List.of(), game.alerts());
        chat(FIREWORK);
        assertTrue(get(Fetchur.SHOW));
    }

    private void island(String island) {
        game.accept(new Facts.Location("mini12B", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void inventory(Map<Integer, SkyblockItem> slots) {
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private static SkyblockItem stack(String id, String name, int count) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private List<Map<String, Object>> listen(String event) {
        List<Map<String, Object>> seen = new ArrayList<>();
        game.services().triggers().listen(Id.of("mining.fetchur_" + event), seen::add);
        return seen;
    }

    private <T> T get(ValueKey<T> key) {
        return values.get(key).orElseThrow();
    }

    @Test
    void reminderOnFirstArrivalWithInventoryAndOneRequest() {
        askedBefore();
        var requests = listen("request");
        island(MINES);
        inventory(Map.of(0, stack("STAINED_GLASS:4", "", 3)));
        assertEquals("Yellow Stained Glass", get(Fetchur.ITEM));
        assertEquals(20L, get(Fetchur.AMOUNT));
        assertEquals("predicted", get(Fetchur.SOURCE));
        assertTrue(get(Fetchur.SHOW));
        assertEquals("Mithril Powder and 10 Bits", get(Fetchur.REWARD));
        assertTrue(game.alerts().getFirst().contains("Probably today: Fetchur: 20× Yellow Stained Glass · you have 3"));
        island("hub");
        assertFalse(get(Fetchur.SHOW));
        island(MINES);
        assertEquals(1, game.alerts().size());
        assertEquals(List.of(Map.of("item", "Yellow Stained Glass", "amount", 20L, "source", "predicted")), requests);
    }

    @Test
    void correctionWinsAndTeachesThisDateOnly() {
        island(MINES);
        var mismatch = listen("mismatch");
        var requests = listen("request");
        inventory(Map.of());
        chat(FIREWORK);
        chat(FIREWORK);
        assertEquals("asked", get(Fetchur.SOURCE));
        assertEquals("Firework Rocket", get(Fetchur.ITEM));
        assertEquals(2, requests.size());
        assertEquals(List.of(Map.of("predicted", "Yellow Stained Glass", "asked", "Firework Rocket", "day", 1L)), mismatch);
        assertTrue(game.alerts().getLast().contains("Fetchur: 1× Firework Rocket · you have 0 · no price"));
        assertTrue(values.get(Fetchur.COST).isEmpty());
        now = Instant.parse("2026-12-13T12:00:00Z");
        game.ticks(20);
        assertEquals("yellow_glass", get(Fetchur.KEY));
        now = Instant.parse("2027-01-01T12:00:00Z");
        game.ticks(20);
        assertEquals("learned", get(Fetchur.SOURCE));
        assertEquals("firework", get(Fetchur.KEY));
    }

    @Test
    void inventoryUsesExactNamesAndIdsAndFiresReadyOnce() {
        island(MINES);
        var ready = listen("ready");
        inventory(Map.of(8, stack("STAINED_GLASS:4", "Glass", 12),
                35, stack("ALT", "§eYellow Stained Glass", 7), 36, stack("STAINED_GLASS:4", "", 1)));
        assertEquals(19L, get(Fetchur.HAVE));
        assertTrue(ready.isEmpty());
        for (int count : List.of(20, 0, 21)) {
            inventory(Map.of(9, stack("STAINED_GLASS:4", "Yellow Stained Glass", count)));
        }
        assertEquals(21L, get(Fetchur.HAVE));
        assertEquals(0L, get(Fetchur.MISSING));
        assertEquals(List.of(Map.of("item", "Yellow Stained Glass")), ready);
        chat(NPC + "theyre yellow and see through");
        assertTrue(game.alerts().getLast().endsWith(" · ready"));
        inventory(Map.of(1, stack("PIE", "Pumpkin Pie", 5)));
        chat(NPC + "its wearable and grows");
        assertEquals(0L, get(Fetchur.HAVE));
    }

    @Test
    void cheapestAcceptedAlternativeWithBazaarPreferredPerId() {
        island(MINES);
        game.prices().bazaar("EMERALD", 24.68, 10).lowestBin("EMERALD", 1);
        inventory(Map.of());
        chat(NPC + "theyre green and some dudes trade stuff for it");
        assertEquals(1234.0, get(Fetchur.COST), 0.0001);
        assertTrue(game.alerts().getLast().endsWith("50 more for about 1,234 coins"));
        inventory(Map.of(0, stack("EMERALD", "Emerald", 10)));
        assertEquals(40 * 24.68, get(Fetchur.COST), 0.0001);
        game.prices().lowestBin("IRON_DOOR", 42).bazaar("WOOD_DOOR", 60, 5);
        chat(NPC + "its tall and can be opened");
        assertEquals(42.0, get(Fetchur.COST));
        inventory(Map.of(2, stack("ALT", "Dark Oak Door", 1)));
        assertEquals(0.0, get(Fetchur.COST));
        chat(NPC + "its hot and gives energy");
        assertTrue(values.get(Fetchur.COST).isEmpty());
        assertTrue(game.alerts().getLast().endsWith("no price"));
        inventory(Map.of(0, stack("BLACK_COFFEE", "", 1), 10, stack("ALT", "Decent Coffee", 1)));
        assertEquals(2L, get(Fetchur.HAVE));
    }

    @Test
    void handInAndMidnightAreIdempotent() {
        island(MINES);
        var done = listen("done");
        var reset = listen("reset");
        var requests = listen("request");
        chat(THANKS);
        chat(TOMORROW);
        assertTrue(get(Fetchur.DONE));
        assertFalse(get(Fetchur.SHOW));
        assertEquals(List.of(Map.of("item", "Yellow Stained Glass")), done);
        now = Instant.parse("2026-12-02T04:59:59Z");
        game.ticks(20);
        assertEquals(1L, get(Fetchur.RESET_SECONDS));
        now = now.plusSeconds(1);
        game.ticks(40);
        assertFalse(get(Fetchur.DONE));
        assertTrue(get(Fetchur.SHOW));
        assertEquals("Compass", get(Fetchur.ITEM));
        assertEquals(List.of(Map.of("item", "Compass")), reset);
        assertEquals(1, requests.size());
        chat(TOMORROW);
        assertTrue(get(Fetchur.DONE));
        assertEquals(2, done.size());
    }

    @Test
    void unknownWithdrawsAnswerAndOtherIslandsCannotTeachOrComplete() {
        island(MiningTab.CRYSTAL_HOLLOWS);
        chat(FIREWORK);
        chat(THANKS);
        chat(TOMORROW);
        assertEquals("predicted", get(Fetchur.SOURCE));
        assertFalse(get(Fetchur.DONE));
        assertTrue(game.alerts().isEmpty());
        island(MINES);
        var unknown = listen("unknown");
        chat(NPC + "its a hint");
        assertEquals("its a hint", get(Fetchur.RIDDLE));
        assertTrue(values.get(Fetchur.KEY).isEmpty());
        assertTrue(values.get(Fetchur.ITEM).isEmpty());
        assertFalse(get(Fetchur.SHOW));
        assertEquals(List.of(Map.of("riddle", "its a hint")), unknown);
        assertTrue(game.alerts().getLast().contains("does not know yet: "));
    }

    @Test
    void liveSwitchesWithdrawValuesAndSilenceOnlyTheirPart() {
        askedBefore();
        island("hub");
        var settings = game.kernel().settings();
        settings.set(Fetchur.REMIND, false);
        inventory(Map.of());
        island(MINES);
        assertTrue(game.alerts().isEmpty());
        assertTrue(get(Fetchur.SHOW));
        settings.set(Fetchur.PREDICT, false);
        game.ticks(20);
        for (var id : values.published()) {
            if (id.value().startsWith("mining.fetchur_")) assertTrue(values.get(id).isEmpty());
        }
        settings.set(Fetchur.CHAT, false);
        chat(FIREWORK);
        assertTrue(game.alerts().isEmpty());
        assertTrue(get(Fetchur.SHOW));
        settings.set(Fetchur.HUD, false);
        assertFalse(get(Fetchur.SHOW));
        settings.set(Setting.toggle("mining.fetchur.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(Fetchur.ITEM).isEmpty());
    }

    @Test
    void profileAndRestartKeepSeparateAnswersAndCompletion() {
        island(MINES);
        chat(FIRST);
        chat(FIREWORK);
        chat(THANKS);
        chat(SECOND);
        assertFalse(get(Fetchur.DONE));
        assertEquals("yellow_glass", get(Fetchur.KEY));
        chat(NPC + "theyre round and green, or purple");
        assertEquals(16L, get(Fetchur.AMOUNT));
        game.services().flush();
        check();
        start();
        island(MINES);
        chat(FIRST);
        assertTrue(get(Fetchur.DONE));
        assertEquals("firework", get(Fetchur.KEY));
        chat(SECOND);
        assertFalse(get(Fetchur.DONE));
        assertEquals("ender_pearl", get(Fetchur.KEY));
        now = Instant.parse("2027-01-01T12:00:00Z");
        game.ticks(20);
        assertEquals("learned", get(Fetchur.SOURCE));
        assertEquals("ender_pearl", get(Fetchur.KEY));
        chat(FIRST);
        assertEquals("learned", get(Fetchur.SOURCE));
        assertEquals("firework", get(Fetchur.KEY));
        assertFalse(get(Fetchur.DONE));
    }

    @Test
    void panelRowMarksForecastAndReadyTone() {
        askedBefore();
        island(MINES);
        inventory(Map.of(0, stack("STAINED_GLASS:4", "", 3)));
        assertRow("probably Yellow Stained Glass · have 3/20", Tone.INFO);
        chat(NPC + "theyre yellow and see through");
        inventory(Map.of(0, stack("STAINED_GLASS:4", "", 20)));
        assertRow("Yellow Stained Glass · have 20/20", Tone.SUCCESS);
        chat(THANKS);
        assertEquals(Element.EMPTY, MiningHud.content(values));
    }

    private void assertRow(String text, Tone tone) {
        assertEquals(Ui.card(Element.EMPTY, List.of(Ui.row("Fetchur", text, tone))), MiningHud.content(values));
    }
}
