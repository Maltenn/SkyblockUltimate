package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShaftSuppliesTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SackStock> sacks;
    private long now = 500_000_000_000L;

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        sacks = values.publish(SackStock.STOCK);
        sacks.set(new SackStock(List.of()));
        game.warp("mini9Z", "mining_3", "Apple", PROFILE);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void shaft(String server, String... rows) {
        game.warp("mini" + server, "mineshaft", "Apple", PROFILE);
        cold(server, 0);
        var lines = new ArrayList<>(List.of("               Info", "Area: Glacite Mineshaft", "Frozen Corpses:"));
        lines.addAll(List.of(rows));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private void cold(String server, int level) {
        now += 2000;
        var lines = new ArrayList<>(List.of(GameText.of("12/22/26 m" + server + " UMBE_1")));
        if (level > 0) lines.add(GameText.of("Cold: -" + level + "❄"));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines));
    }

    private void carry(String... ids) {
        Map<Integer, SkyblockItem> slots = new HashMap<>();
        for (String id : ids) slots.put(slots.size(), item(id));
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private static SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false, Optional.empty(),
                0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void sack(String id, long amount, long read) {
        sacks.set(new SackStock(List.of(new SackStock.Entry(id, Optional.of(id), amount, true, read))));
    }

    private long said(String text) {
        return game.said().stream().filter(line -> line.contains(text)).count();
    }

    @Test
    void enoughKeysIsQuiet() {
        shaft("1A", " Lapis: NOT LOOTED", " Umber: NOT LOOTED", " Tungsten: LOOTED");
        carry("UMBER_KEY");
        game.ticks(60);
        assertEquals(0, said("corpse"));
        assertEquals(0L, values.get(ShaftSupplies.MISSING).orElseThrow());
        assertTrue(values.get(ShaftSupplies.FETCH).isEmpty());
        carry();
        assertEquals(0, said("corpse"), "a key you just used is no news");
    }

    @Test
    void aKeyInTheVaultIsNotCalledABackpack() {
        values.publish(StorageStock.STOCK).set(new StorageStock(List.of(new StorageStock.Page("personal_vault", 1,
                now, List.of(new StorageStock.Entry("TUNGSTEN_KEY", Optional.empty(), "Tungsten Key", 2, false))))));
        shaft("1A", " Tungsten: NOT LOOTED");
        carry();
        game.ticks(60);
        assertEquals(1, said("1 Tungsten corpse · keys: 2 in your Personal Vault"), game.said().toString());
    }

    @Test
    void saysWhereTheKeysAreOncePerShaft() {
        sack("UMBER_KEY", 5, now);
        values.publish(StorageStock.STOCK).set(new StorageStock(List.of(new StorageStock.Page("ender_chest", 2,
                now - 3 * 86_400_000L, List.of(new StorageStock.Entry("TUNGSTEN_KEY", Optional.empty(), "Tungsten Key", 1, false))))));
        String[] rows = {" Umber: NOT LOOTED", " Umber: NOT LOOTED", " Tungsten: NOT LOOTED"};
        shaft("1A", rows);
        carry("UMBER_KEY");
        assertEquals(0, said("corpse"), "waits for everything to arrive");
        game.ticks(60);
        assertEquals(1, said("2 Umber corpses · keys: 1 on you, 5 in your sacks; "
                + "1 Tungsten corpse · keys: 1 in Ender Chest 2 (seen 3d ago)"), game.said().toString());
        assertEquals("UMBER_KEY 1", values.get(ShaftSupplies.FETCH).orElseThrow());
        assertEquals(2L, values.get(ShaftSupplies.MISSING).orElseThrow());
        shaft("1A", rows);
        carry("UMBER_KEY");
        game.ticks(60);
        assertEquals(1, said("corpse"));
        sack("SKELETON_KEY", 0, now);
        shaft("2B", " Vanguard: NOT LOOTED");
        carry();
        game.ticks(60);
        assertEquals(1, game.said().stream().filter(line -> line.endsWith("1 Vanguard corpse · no key")).count(),
                game.said().toString());
        game.kernel().settings().set(ShaftSupplies.NO_KEY, false);
        shaft("3C", " Vanguard: NOT LOOTED");
        carry();
        game.ticks(60);
        assertEquals(1, said("1 Vanguard corpse"));
    }

    @Test
    void aSackNeverReadIsNotEmpty() {
        shaft("1A", " Vanguard: NOT LOOTED");
        carry();
        game.ticks(60);
        assertEquals(1, said("1 Vanguard corpse · no key on you"), game.said().toString());
    }

    @Test
    void aServerNamedOnlyByTheSidebarKeepsItsCorpses() {
        game.warp("mega5E", "mineshaft", "Apple", PROFILE);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("               Info"),
                GameText.of("Area: Glacite Mineshaft"), GameText.of("Frozen Corpses:"), GameText.of(" Umber: NOT LOOTED"))));
        carry();
        game.ticks(60);
        assertEquals(0, said("corpse"));
        cold("5E", 0);
        assertEquals(1, said("1 Umber corpse"), game.said().toString());
    }

    @Test
    void coldTurnedOffForgetsTheRope() {
        sack("ASCENSION_ROPE", 3, now);
        shaft("1A");
        carry();
        cold("1A", 70);
        cold("1A", 81);
        assertEquals("ASCENSION_ROPE 1", values.get(ShaftSupplies.FETCH).orElseThrow());
        game.kernel().settings().set(Setting.toggle("mining.cold.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(ShaftSupplies.FETCH).isEmpty());
    }

    @Test
    void ropeInSacksThenOnYou() {
        sack("ASCENSION_ROPE", 3, now);
        shaft("1A");
        carry();
        cold("1A", 70);
        assertEquals(0, said("Rope"));
        cold("1A", 81);
        cold("1A", 85);
        assertEquals(1, said("Cold 81 · Ascension Rope in your sacks"), game.said().toString());
        assertEquals("ASCENSION_ROPE 1", values.get(ShaftSupplies.FETCH).orElseThrow());
        carry("ASCENSION_ROPE");
        assertTrue(values.get(ShaftSupplies.FETCH).isEmpty());
        assertEquals(1, said("Rope"));
        shaft("2B");
        carry("ASCENSION_ROPE");
        cold("2B", 85);
        assertEquals(1, said("Rope"), "Cold you brought along");
        cold("2B", 86);
        assertEquals(1, said("Cold 86 · use your Ascension Rope"));
    }

    @Test
    void noRopeNoWords() {
        shaft("1A");
        carry();
        cold("1A", 50);
        cold("1A", 95);
        assertEquals(0, said("Rope"));
        assertTrue(values.get(ShaftSupplies.FETCH).isEmpty());
    }
}
