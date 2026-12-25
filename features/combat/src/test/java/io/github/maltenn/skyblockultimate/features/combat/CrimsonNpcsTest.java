package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrimsonNpcs.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.command.HelpRegistry;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class CrimsonNpcsTest {
    private static final String CALL = "[NPC] Pablo: ✆ Bring me that Enchanted Dandelion as soon as you can!";
    private static final String FLOWER = "Enchanted Dandelion";
    private static final String PIG = "[NPC] Sirih: ✆ Oink?";
    private static final String CUP = "[NPC] Avorius: I am quite thirsty all the time, it's a rare condition.";
    private static final ValueKey<String> SMALL = ValueKey.of("sbu.alert.line", String.class);
    private final List<Map<String, Object>> asked = new ArrayList<>();
    private final List<Map<String, Object>> ready = new ArrayList<>();
    private final List<Map<String, Object>> given = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("combat.crimson_npc_asked"), asked::add);
        game.services().triggers().listen(Id.of("combat.crimson_npc_ready"), ready::add);
        game.services().triggers().listen(Id.of("combat.crimson_npc_given"), given::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("hub");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void visit(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void faction(String name) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of(name + " Reputation:"))));
    }

    private void clear() {
        for (var key : List.of(OPEN, NPC, ITEM, ITEM_ID, HELD, SACKS, PHASE, COST, LIST, CARD)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test
    void callStockArrivalReadyAndGiven() {
        var stock = values.publish(SackStock.STOCK);
        stock.set(new SackStock(List.of(new SackStock.Entry(FLOWER, Optional.empty(), 3, true, 0))));
        chat(CALL);
        assertEquals(Map.of("npc", "pablo", "item", FLOWER, "phone", true, "held", 0L, "sacks", 3L), asked.getFirst());
        assertEquals("Pablo · Enchanted Dandelion · 3 in sacks", values.get(SMALL).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        settings.set(EVERYWHERE, true);
        assertEquals(NpcAskCard.preview(), values.get(CARD).orElseThrow());
        settings.set(EVERYWHERE, false);
        settings.set(COUNT_SACKS, false);
        assertTrue(values.get(SACKS).isEmpty());
        assertEquals("missing", values.get(PHASE).orElseThrow());
        settings.set(COUNT_SACKS, true);
        var loss = new ItemLost("F", "F", FLOWER, 1);
        game.kernel().events().post(loss);
        assertTrue(given.isEmpty());
        visit("crimson_isle");
        assertTrue(values.get(CARD).isPresent());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        game.ticks(110);
        var snapshot = new InventorySnapshot(Map.of(0, NpcAskBookTest.stack("F", FLOWER, 2)));
        game.kernel().events().post(snapshot);
        game.kernel().events().post(snapshot);
        chat(CALL);
        assertEquals(1, ready.size());
        assertTrue(values.get(SMALL).isEmpty());
        assertEquals("ready", values.get(PHASE).orElseThrow());
        assertEquals(2L, values.get(HELD).orElseThrow());
        settings.set(HUD, true);
        game.kernel().events().post(loss);
        assertEquals(List.of(Map.of("npc", "pablo", "item", FLOWER)), given);
        clear();
    }

    @Test
    void islandFactionAndToggles() {
        chat(PIG);
        chat(CUP);
        clear();
        visit("crimson_isle");
        chat(PIG);
        chat(CUP);
        chat(CALL);
        assertEquals(3L, values.get(OPEN).orElseThrow());
        assertEquals("Pablo: Enchanted Dandelion, Avorius: Cup of Blood, Sirih: Sulphur", values.get(LIST).orElseThrow());
        assertEquals(3, values.get(CARD).orElseThrow().rows().size());
        for (var toggle : List.of(PABLO, SIRIH, AVORIUS)) settings.set(toggle, false);
        chat(PIG);
        chat(CUP);
        chat(CALL);
        clear();
        settings.set(SIRIH, true);
        settings.set(AVORIUS, true);
        faction("Mage");
        chat(PIG);
        clear();
        chat(CUP);
        assertEquals("avorius", values.get(NPC).orElseThrow());
        settings.set(AVORIUS, false);
        settings.set(AVORIUS, true);
        faction("Barbarian");
        chat(CUP);
        clear();
        chat(PIG);
        assertEquals("sirih", values.get(NPC).orElseThrow());
    }

    @Test
    void repeatAndReplacement() {
        settings.set(SOUND, true);
        chat(CALL);
        assertEquals(-1L, asked.getFirst().get("sacks"));
        game.ticks(110);
        now = now.plusSeconds(59);
        chat(CALL);
        assertTrue(values.get(SMALL).isEmpty());
        now = now.plusSeconds(1);
        chat(CALL);
        assertTrue(values.get(SMALL).isPresent());
        assertEquals(1, asked.size());
        chat("[NPC] Pablo: Could you bring me a Rose?");
        assertEquals(2, asked.size());
        assertEquals(false, asked.getLast().get("phone"));
        assertEquals("Pablo · Rose · none held", values.get(SMALL).orElseThrow());
        assertEquals(3, game.alerts().stream().filter("sound PING"::equals).count());
    }

    @Test
    void alreadyHeldAndQuietMode() {
        game.kernel().events().post(new InventorySnapshot(Map.of(0, NpcAskBookTest.stack("F", FLOWER, 1))));
        chat(CALL);
        assertTrue(values.get(SMALL).isEmpty());
        assertTrue(ready.isEmpty());
        assertEquals("ready", values.get(PHASE).orElseThrow());
        settings.set(LINE, false);
        chat("[NPC] Pablo: Could you bring me a Rose?");
        assertEquals(2, asked.size());
        assertTrue(values.get(SMALL).isEmpty());
        game.prices().name("R", "Rose").lowestBin("R", 12_000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals("R", values.get(ITEM_ID).orElseThrow());
        assertEquals(12_000, values.get(COST).orElseThrow());
        settings.set(SHOW_COST, false);
        assertTrue(values.get(COST).isEmpty());
        settings.set(SHOW_COST, true);
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(values.get(COST).isEmpty());
    }

    @Test
    void profilesExpiryAndDisable() {
        visit("crimson_isle");
        String apple = "You are playing on profile: Apple";
        String uuid = "Profile ID: 11111111-1111-1111-1111-111111111111";
        chat(apple);
        chat(uuid);
        chat(CALL);
        chat("You are playing on profile: Banana");
        clear();
        chat(PIG);
        assertEquals("sirih", values.get(NPC).orElseThrow());
        chat("Profile ID: 22222222-2222-2222-2222-222222222222");
        clear();
        chat(PIG);
        chat(apple);
        chat(uuid);
        assertEquals(FLOWER, values.get(ITEM).orElseThrow());
        assertEquals(1L, values.get(OPEN).orElseThrow());
        now = now.plusSeconds(86401);
        game.ticks(1201);
        clear();
        chat(CALL);
        var toggle = Setting.toggle("combat.crimson_npcs.enabled", true);
        settings.set(toggle, false);
        game.kernel().features().refresh();
        clear();
        settings.set(toggle, true);
        game.kernel().features().refresh();
        clear();
    }

    @Test
    void oneClickTakesTheFlowerOutOfTheSacks() {
        var sent = new ArrayList<String>();
        var help = game.services().helpOffers();
        values.publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry(FLOWER, Optional.of("ENCHANTED_DANDELION"), 3, true, 0))));
        chat(CALL);
        assertEquals("button [SBU] Pablo · Enchanted Dandelion · 3 in sacks [Fetch 1]", game.alerts().getLast());
        assertTrue(values.get(SMALL).isEmpty(), "Not said twice");
        assertEquals(HelpRegistry.Result.SENT, press(help, sent));
        assertEquals(List.of("gfs ENCHANTED_DANDELION 1"), sent);
        assertTrue(help.next().isEmpty());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, NpcAskBookTest.stack("F", FLOWER, 1))));
        assertTrue(help.next().isEmpty(), "Held now");
        chat("[NPC] Pablo: Could you bring me a Rose?");
        assertTrue(help.next().isEmpty(), "None in the sacks");
    }

    private HelpRegistry.Result press(HelpRegistry help, List<String> sent) {
        now = now.plusSeconds(1);
        return help.press(sent::add);
    }

    @Test
    void factionBeforeTheProfileIdStillTurnsTheOtherSideAway() {
        visit("crimson_isle");
        faction("Mage");
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        chat(PIG);
        chat(CALL);
        assertEquals(1, asked.size(), asked.toString());
    }
}
