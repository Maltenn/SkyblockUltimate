package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import java.util.ArrayList;
import java.util.Collection;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.features.everyday.CustomProfit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Replays the live recordings through every feature; no feature may cost more than its {@link Budget}. */
class BudgetTest {
    @TempDir
    Path folder;

    @Test
    void tenFullProfitLists() throws IOException {
        var items = new java.util.StringJoiner(",", "{", "}");
        items.add("\"COAL\":\"inherit\"");
        for (int i = 1; i < 60; i++) items.add("\"ORE_" + i + "\":\"inherit\"");
        var lists = new java.util.StringJoiner(",", "[", "]");
        for (int i = 0; i < 10; i++) lists.add("""
                {"id":"mine%d","name":"Mine %d","price":"sell","places":{},"items":%s}
                """.formatted(i, i, items));
        var shares = Bench.shares(Bench.recordings(Path.of(System.getProperty("sbu.recordings"))), folder, 2,
                game -> game.kernel().services().get(Settings.class).set(CustomProfit.TRACKERS, lists.toString()));
        assertEquals(List.of(), Budget.over(shares));
    }

    @Test
    void mixedCritterBodiesStayWithinBudget() {
        var facts = new ArrayList<TimedFact>();
        facts.add(new TimedFact(0, new Facts.HypixelHello("PRODUCTION")));
        var bodies = List.of(
                new SeenEntity(1, SeenEntity.BODY, "minecraft:tadpole", 2, 64, 0, .5, .3),
                new SeenEntity(2, SeenEntity.BODY, "minecraft:shulker", 4, 64, 0, 1, 1, "green", 1L),
                new SeenEntity(3, SeenEntity.BODY, "minecraft:shulker", 6, 64, 0, 1, 1, "orange", 1L),
                new SeenEntity(4, SeenEntity.BODY, "minecraft:turtle", 8, 64, 0, 1, .5),
                new SeenEntity(5, SeenEntity.BODY, "minecraft:axolotl", 10, 64, 0, .5, .3),
                new SeenEntity(6, SeenEntity.BODY, "minecraft:parrot", 12, 64, 0, .5, .9, "blue", 1L),
                new SeenEntity(7, SeenEntity.BODY, "minecraft:frog", 14, 64, 0, .5, .5),
                new SeenEntity(8, SeenEntity.NAME_TAG, "Lotum", 14, 66, 0, 0, 0));
        long tick = 1;
        for (String mode : List.of("foraging_2", "foraging_3", "lotus_atoll")) {
            facts.add(new TimedFact(tick++, new Facts.Location("mini1", "SKYBLOCK", null, mode, null)));
            for (int i = 0; i < 50; i++) {
                facts.add(new TimedFact(tick, new Facts.Entities("Me", i % 2, 64, 0, bodies)));
                tick += 4;
            }
        }
        var shares = Bench.shares(List.of(new Recording(facts)), folder, 2);
        assertTrue(shares.owners().get("fact entities").stream()
                .anyMatch(cost -> cost.owner().toString().contains("foraging.critters")));
        assertEquals(List.of(), Budget.over(shares));
    }

    @Test
    void noFeatureCostsMoreThanItsBudget() throws IOException {
        Bench.Shares shares = Bench.shares(Bench.recordings(Path.of(System.getProperty("sbu.recordings"))), folder, 2);
        for (String work : Budget.LIMITS.keySet()) {
            assertTrue(shares.counts().getOrDefault(work, 0L) > 0, "the recordings no longer hold any \"" + work + "\"");
        }
        assertEquals(List.of(), Budget.over(shares), "Over budget. Do the cheap checks first (island, setting, "
                + "distance), read text once with TextMemo, publish only what changed: docs/own-cost.md");
    }

    /** A full inventory, its slots on screen, Diana's event and the Rift, which the recordings do not hold. */
    @Test
    void noFeatureCostsMoreThanItsBudgetInTheScenes() {
        // A round is short, so after two the code still runs slow and one busy moment counts. The limits stay as they are.
        Bench.Shares shares = Bench.scenes(folder, 8);
        for (String work : Budget.SCENES.keySet()) {
            assertTrue(shares.counts().getOrDefault(work, 0L) > 0, "the scenes no longer hold any \"" + work + "\"");
        }
        for (var seen : Map.of("diana burrow", "world.diana_burrows", "diana chat", "world.diana_mobs",
                "diana mobs", "world.diana_rare", "diana inventory", "world.diana_gear",
                "diana held item", Scenes.HELD.toString(), "rift mobs", "world.rift_shy",
                "rift sidebar", "world.rift_motes", "rift chat", "world.rift_vermin").entrySet()) {
            assertTrue(shares.owners().get(seen.getKey()).stream()
                    .anyMatch(cost -> cost.owner().toString().equals(seen.getValue()) && cost.bytes() > 0), seen.toString());
        }
        assertEquals(List.of(), Budget.over(shares), "Over budget in a made-up scene: docs/own-cost.md");
    }

    /** Reads every stack again on each change, looks at lore while drawing, and does heavy work for each mob update. */
    private static void wasteful(FeatureContext context) {
        context.on(InventorySnapshot.class, snapshot -> read(snapshot.slots().values()));
        context.on(MobsUpdated.class, event -> read(sample()));
        context.on(PricesUpdated.class, event -> read(sample()));
        context.on(ParticleSeen.class, event -> read(sample()));
        context.own(context.service(Values.class).observe(SkyblockValues.HELD_ITEM, item -> read(sample())));
        var slots = context.service(SlotOverlays.class);
        context.own(slots.addPlayerSlots(context.featureId(), (slot, item, surface) -> {
            read(item.stream().toList());
            return Optional.empty();
        }));
        context.own(slots.addPlayerSlotTints(context.featureId(), (slot, item, menu) -> {
            read(List.of(item));
            return OptionalInt.empty();
        }));
    }

    private static final List<SkyblockItem> SAMPLE = IntStream.range(0, 36).mapToObj(i -> Scenes.item(i, 0)).toList();
    private static int length;

    private static List<SkyblockItem> sample() {
        return SAMPLE;
    }

    private static void read(Collection<SkyblockItem> items) {
        for (var item : items) {
            for (String line : item.lore()) {
                length += line.toUpperCase(Locale.ROOT).length();
            }
        }
    }

    @Test
    void aWastefulFeatureIsOverBudgetInTheScenes() {
        var waste = new FeatureDescriptor(Id.of("test.waste"), Scope.skyblock(), RulesRating.SAFE, true,
                () -> BudgetTest::wasteful);
        var shares = Bench.scenes(folder, 0, new ModuleDescriptor(Id.of("test"), Set.of(), List.of(waste)));
        var bytes = new Bench.Shares(shares.counts(), shares.owners().entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey, e -> e.getValue().stream().map(c -> new CostMeter.Cost(c.owner(), c.calls(), 0, c.bytes()))
                        .toList())));
        List<String> over = Budget.over(bytes);
        for (String work : List.of("inventory change", "diana inventory", "rift inventory", "player slots",
                "player slots unchanged", "player slots, menu", "player slots, menu unchanged", "diana mobs", "rift mobs",
                "diana prices", "diana burrow")) {
            assertTrue(over.stream().anyMatch(line -> line.startsWith("test.waste, each \"" + work + "\"")), work + over);
        }
        assertTrue(over.stream().anyMatch(line -> line.startsWith(Scenes.HELD + ", each \"diana held item\"")),
                over.toString());
        assertTrue(length > 0);
    }

    /** One pause of the machine is nobody's fault; what is slow in every round, or wasteful, still counts. */
    @Test
    void aPauseInOneRoundIsNotOverBudgetButSlowWorkIs() {
        var ok = round(100_000, 100_000);
        var paused = round(100_000, 9_000_000);
        assertEquals(List.of(), Budget.over(Bench.fastest(List.of(ok, ok, paused))));
        assertEquals(List.of(), Budget.over(Bench.fastest(List.of(paused, ok, ok))));
        assertEquals(List.of("test.b, each \"fact scoreboard\": 3000.0 us of 200, 1,000 bytes of 8,000"),
                Budget.over(Bench.fastest(List.of(paused, paused, paused))));
    }

    private static Bench.Shares round(long a, long b) {
        return new Bench.Shares(Map.of("fact scoreboard", 3L), Map.of("fact scoreboard", List.of(
                new CostMeter.Cost(Id.of("test.a"), 3, a, 3_000), new CostMeter.Cost(Id.of("test.b"), 3, b, 3_000))));
    }
}
