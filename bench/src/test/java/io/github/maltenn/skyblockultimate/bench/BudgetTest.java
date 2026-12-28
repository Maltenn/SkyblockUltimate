package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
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
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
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
        var recordings = Bench.recordings(Path.of(System.getProperty("sbu.recordings")));
        var shares = Bench.lookedAt(look -> Bench.shares(recordings, folder.resolve("look-" + look), 2,
                game -> game.kernel().services().get(Settings.class).set(CustomProfit.TRACKERS, lists.toString())));
        assertEquals(List.of(), Budget.over(shares));
    }

    /** What a new player has on beside the defaults keeps to the same limits. */
    @Test
    void thePresetEverythingStaysWithinBudget() throws IOException {
        var recordings = Bench.recordings(Path.of(System.getProperty("sbu.recordings")));
        var shares = Bench.lookedAt(look -> Bench.shares(recordings, folder.resolve("look-" + look), 2,
                game -> Bench.preset(game, Presets.EVERYTHING)));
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
        var shares = Bench.lookedAt(look -> Bench.shares(List.of(new Recording(facts)), folder.resolve("look-" + look), 2));
        assertTrue(shares.owners().get("fact entities").stream()
                .anyMatch(cost -> cost.owner().toString().contains("foraging.critters")));
        assertEquals(List.of(), Budget.over(shares));
    }

    @Test
    void noFeatureCostsMoreThanItsBudget() throws IOException {
        var recordings = Bench.recordings(Path.of(System.getProperty("sbu.recordings")));
        Bench.Shares shares = Bench.lookedAt(look -> Bench.shares(recordings, folder.resolve("look-" + look), 2));
        for (String work : Budget.LIMITS.keySet()) {
            assertTrue(shares.counts().getOrDefault(work, 0L) > 0, "the recordings no longer hold any \"" + work + "\"");
        }
        assertEquals(List.of(), Budget.over(shares), "Over budget. Do the cheap checks first (island, setting, "
                + "distance), read text once with TextMemo, publish only what changed: docs/own-cost.md");
    }

    /** An inventory, Diana's event, the Rift, menus, Kuudra, crowds, a dungeon, a harvest: not in the recordings. */
    @Test
    void noFeatureCostsMoreThanItsBudgetInTheScenes() {
        // A round is short, so after two the code still runs slow and one busy moment counts. The limits stay as they are.
        Bench.Shares shares = Bench.lookedAt(look -> Bench.scenes(folder.resolve("look-" + look), 8));
        for (String work : Budget.SCENES.keySet()) {
            assertTrue(shares.counts().getOrDefault(work, 0L) > 0, "the scenes no longer hold any \"" + work + "\"");
        }
        for (String work : Budget.AREAS.keySet()) {
            assertTrue(shares.counts().getOrDefault(work, 0L) > 0, "the scenes no longer hold any \"" + work + "\"");
        }
        for (var seen : List.of(Map.entry("hunting box", "foraging.hunting_box"), Map.entry("attributes", "foraging.attributes"),
                Map.entry("confirm fusion", "foraging.fusion"), Map.entry("fusion box", "foraging.fusion"),
                Map.entry("forest tree", "foraging.hotf"), Map.entry("bestiary", "combat.bestiary"),
                Map.entry("mountain tree", "mining.hotm_cost"), Map.entry("croesus", "dungeons.croesus"),
                Map.entry("party finder", "dungeons.party_finder"), Map.entry("kuudra mobs", "combat.kuudra_supplies"),
                Map.entry("isle purse", "combat.kuudra_keys"), Map.entry("sludge mobs", "performance.sludge"),
                Map.entry("crowd mobs", "performance.distance"), Map.entry("dungeon mobs", "dungeons.starred"),
                Map.entry("dungeon sidebar", "dungeons.teammates"), Map.entry("dungeon frame", "dungeons.splits"),
                Map.entry("garden harvest", "garden.weight"), Map.entry("mined block", "mining.weight"))) {
            assertTrue(shares.owners().get(seen.getKey()).stream()
                    .anyMatch(cost -> cost.owner().toString().equals(seen.getValue()) && cost.bytes() > 0), seen.toString());
        }
        for (var seen : Map.of("diana burrow", "world.diana_burrows", "diana chat", "world.diana_mobs",
                "diana mobs", "world.diana_rare", "diana inventory", "world.diana_gear",
                "diana held item", Scenes.HELD.toString(), "rift mobs", "world.rift_shy",
                "rift sidebar", "world.rift_motes", "rift chat", "world.rift_vermin").entrySet()) {
            assertTrue(shares.owners().get(seen.getKey()).stream()
                    .anyMatch(cost -> cost.owner().toString().equals(seen.getValue()) && cost.bytes() > 0), seen.toString());
        }
        // A fight in a crowd: the clear view and the hidden names each stay within what Sludge crowds may cost.
        long fights = shares.counts().getOrDefault("slayer fight mobs", 0L);
        for (String owner : List.of("combat.slayer_focus", "combat.quest_cleanup")) {
            var cost = shares.owners().getOrDefault("slayer fight mobs", List.of()).stream()
                    .filter(share -> share.owner().toString().equals(owner) && share.bytes() > 0).findFirst()
                    .orElseThrow(() -> new AssertionError(owner + " did nothing in the slayer fight"));
            double micros = cost.nanos() / 1e3 / fights;
            long bytes = cost.bytes() / fights;
            assertTrue(micros <= 440 && bytes <= 7_700, owner + " in a crowded fight: " + micros + " us, " + bytes + " bytes");
        }
        assertEquals(List.of(), Budget.over(shares), "Over budget in a made-up scene: docs/own-cost.md");
    }

    /**
     * What runs in the SkyBlock calendar decides what the clock card and the eggs do. Of twelve begins spread over a year,
     * these two cost them the most (#1522): events near while other cards change, and eggs called out in the Hunt.
     */
    @Test
    void noFeatureCostsMoreThanItsBudgetAtOtherHoursOfTheCalendar() {
        for (int hours : List.of(42, 117)) {
            var shares = Bench.lookedAt(look -> Bench.tour(folder.resolve("at-" + hours + "-" + look), 2,
                    Bench.START + java.time.Duration.ofMinutes(hours * 60L + (hours == 42 ? 28 : -13)).toMillis()));
            assertEquals(List.of(), Budget.over(shares), hours + " hours on");
        }
    }

    /** Everything stops and starts again within one frame, on each of Hypixel's islands. */
    @Test
    void noFeatureCostsMoreThanItsBudgetAtAWarp() {
        Bench.Shares shares = Bench.lookedAt(look -> Warps.shares(folder.resolve("look-" + look), 3));
        assertEquals(Warps.ISLANDS.size(), shares.owners().keySet().stream().filter(Warps::isWarp).count());
        assertTrue(shares.owners().get("warp to garden").stream()
                .anyMatch(cost -> cost.owner().toString().equals("garden.farm_start")), "the meter names who starts");
        assertEquals(List.of(), Budget.over(shares), "Over budget at a warp. Read bundled data once, compile "
                + "expressions once, make what a menu needs when it opens: docs/own-cost.md");
    }

    @Test
    void aFeatureThatStartsWastefullyIsOverBudgetAtAWarp() {
        var waste = new FeatureDescriptor(Id.of("test.waste"), Scope.skyblock(), RulesRating.SAFE, true,
                () -> context -> everyExpression());
        var shares = Warps.shares(folder, 1, new ModuleDescriptor(Id.of("test"), Set.of(), List.of(waste)));
        assertTrue(Budget.over(shares).stream().anyMatch(line -> line.startsWith("test.waste, each \"warp to hub\"")));
    }

    /** Every guide along the ground, a speedrun role, what players add themselves, every island and every line of chat. */
    @Test
    void noFeatureCostsMoreThanItsBudgetOnTheTour() {
        Bench.Shares shares = Bench.lookedAt(look -> Bench.tour(folder.resolve("look-" + look), 1));
        for (String work : Budget.PLAY.keySet()) {
            assertTrue(shares.counts().getOrDefault(work, 0L) > 0, "the scenes no longer hold any \"" + work + "\"");
        }
        for (String work : Budget.MOMENTS.keySet()) {
            assertTrue(shares.counts().getOrDefault(work, 0L) > 0, "the scenes no longer hold any \"" + work + "\"");
        }
        for (String terminal : MomentScenes.TERMINALS) {
            for (String kind : Budget.TERMINALS.keySet()) {
                assertTrue(shares.counts().getOrDefault(MomentScenes.TERMINAL + terminal + kind, 0L) > 0, terminal + kind);
            }
        }
        for (String island : TourScenes.ISLANDS) {
            for (String kind : Budget.ISLANDS.keySet()) {
                assertTrue(shares.counts().getOrDefault(TourScenes.AT + island + " " + kind, 0L) > 0, island + " " + kind);
            }
        }
        assertTrue(shares.counts().keySet().stream().filter(work -> work.startsWith(TourScenes.LINE)).count() > 700,
                "hardly a line of chat was heard");
        for (var seen : List.of(Map.entry("line", "world.guide_line"), Map.entry("souls", "world.fairy_souls"),
                Map.entry("radar", "fishing.hotspots"), Map.entry("area", "world.areas"),
                Map.entry("park", "foraging.quests"), Map.entry("critters", "foraging.critters"),
                Map.entry("hives", "foraging.honeyhive"), Map.entry("next tree", "foraging.tree_regrow"),
                Map.entry("hideyho", "foraging.safari"),
                Map.entry("floor drops", "foraging.floor_drops"), Map.entry("area round", "world.areas"),
                Map.entry("commission", "mining.commission_route"), Map.entry("gems", "mining.tunnel_gems"),
                Map.entry("relics", "world.relics"), Map.entry("enigma", "world.enigma_souls"),
                Map.entry("quest", "combat.crimson_quests"), Map.entry("rescue", "combat.rescue"))) {
            for (String kind : Budget.GUIDES.keySet()) {
                // Standing still takes a few bytes at most, and none at all once the compiler knows the code well.
                // That the guide leads somewhere is checked while its scene plays.
                String work = GuideScenes.GUIDE + seen.getKey() + " " + kind;
                assertTrue(shares.owners().getOrDefault(work, List.of()).stream()
                        .anyMatch(cost -> cost.owner().toString().equals(seen.getValue()) && cost.calls() > 0), work);
            }
        }
        for (var seen : List.of(Map.entry("terminal order", "dungeons.terminal_order"),
                Map.entry("terminal colour", "dungeons.terminal_color"), Map.entry("terminal starts with", "dungeons.terminal_text"),
                Map.entry("terminal panes", "dungeons.terminal_lights"),
                Map.entry("terminal same colour", "dungeons.terminal_same_color"), Map.entry("puzzle ice fill", "dungeons.ice_fill"),
                Map.entry("puzzle ice path", "dungeons.silverfish"), Map.entry("puzzle creeper", "dungeons.creeper"),
                Map.entry("puzzle boulder", "dungeons.boulder"), Map.entry("goldor block", "dungeons.simon_says"),
                Map.entry("goldor mobs", "dungeons.devices"), Map.entry("goldor tick", "dungeons.tick_timers"),
                Map.entry("dragon tick", "dungeons.m7_dragons"), Map.entry("commission tab", "mining.commissions"),
                Map.entry("commission mobs", "mining.commission_target"), Map.entry("commission tick", "mining.pickobulus"),
                Map.entry("shaft mobs", "mining.mineshaft_marks"), Map.entry("hotspot mobs", "fishing.hotspots"),
                Map.entry("hotspot tick", "combat.deployables"), Map.entry("egg tick", "world.hoppity_eggs"),
                Map.entry("build mobs", "combat.kuudra_build"), Map.entry("nest sidebar", "combat.dragon_profit"),
                Map.entry("hover", "items.pet_xp"))) {
            assertOwner(shares, seen.getKey(), seen.getValue());
        }
        assertOwner(shares, "role tick", "dungeons.roles");
        assertOwner(shares, "role tick", "dungeons.map");
        assertOwner(shares, "own frame", "custom.purse_and_bank0");
        assertOwner(shares, "own chat", PlayScenes.OWN.toString());
        assertOwner(shares, "replace line", PlayScenes.REPLACE.toString());
        assertOwner(shares, "marks moved", PlayScenes.MARKS.toString());
        // A trigger, a chat filter and a value: whoever listens pays for what he does then.
        for (String owner : List.of("everyday.collection_log", "garden.pest_profit", "fishing.species", "everyday.chat_alerts")) {
            assertTrue(shares.owners().entrySet().stream().filter(work -> work.getKey().startsWith(TourScenes.LINE))
                    .flatMap(work -> work.getValue().stream()).anyMatch(cost -> cost.owner().toString().equals(owner)
                            && cost.bytes() > 0), owner);
        }
        assertEquals(List.of(), Budget.over(shares), "Over budget on the tour: docs/own-cost.md");
    }

    private static void assertOwner(Bench.Shares shares, String work, String owner) {
        assertTrue(shares.owners().getOrDefault(work, List.of()).stream()
                .anyMatch(cost -> cost.owner().toString().equals(owner) && cost.bytes() > 0), work + ": " + owner);
    }

    /** Reads every stack again on each change, looks at lore while drawing, and does heavy work for each mob update. */
    private static void wasteful(FeatureContext context) {
        context.on(InventorySnapshot.class, snapshot -> read(snapshot.slots().values()));
        context.on(MobsUpdated.class, event -> {
            read(sample());
            read(sample());
        });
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
        context.own(slots.addMenuSlots(context.featureId(), (slot, menu) -> {
            read(sample().subList(0, 1));
            return Optional.empty();
        }));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents -> {
            everyExpression();
            return Element.EMPTY;
        }));
        context.on(MenuChanged.class, event -> everyExpression());
        context.own(context.service(ChatFilter.class).add(context.featureId(), line -> {
            everyExpression();
            return ChatFilter.Decision.KEEP;
        }));
        context.on(SidebarChanged.class, event -> read(sample()));
        context.on(TabWidgetChanged.class, event -> read(sample()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(),
                TextPattern.of("chat.test.waste", ".*", "Anything"), match -> everyExpression()));
        context.on(BlockBroken.class, event -> read(sample()));
        context.on(BlockChanged.class, event -> read(sample()));
        context.on(BlockUsed.class, event -> read(sample()));
        context.on(ParticleSent.class, event -> read(sample()));
        context.own(context.service(Tooltips.class).add(context.featureId(), item -> {
            read(sample());
            return List.of();
        }));
        // A card made again each tick, since a value it reads never stays the same.
        var ticks = context.own(context.service(Values.class).publish(TICKS));
        context.scheduler().every(1, () -> {
            read(sample());
            ticks.set((long) length);
        });
        context.own(context.service(Hud.class).add(HudWidget.builder("test.waste").name("Waste")
                .content(reader -> {
                    read(sample());
                    return Element.text(reader.get(TICKS).map(String::valueOf).orElse(""));
                }).preview(TICKS, 1L).build()));
    }

    private static final List<SkyblockItem> SAMPLE = IntStream.range(0, 36).mapToObj(i -> Scenes.item(i, 0)).toList();
    private static final ValueKey<Long> TICKS = ValueKey.of("test.waste_ticks", Long.class);
    private static int length;

    private static List<SkyblockItem> sample() {
        return SAMPLE;
    }

    /** A menu read line by line, with each of twenty expressions, for every icon. */
    private static void everyExpression() {
        for (int i = 0; i < 20; i++) {
            read(sample());
        }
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
        List<String> over = overInBytes(Bench.scenes(folder, 0, waste()));
        for (String work : List.of("inventory change", "diana inventory", "rift inventory", "player slots",
                "player slots unchanged", "player slots, menu", "player slots, menu unchanged", "diana mobs", "rift mobs",
                "diana prices", "diana burrow")) {
            assertTrue(over.stream().anyMatch(line -> line.startsWith("test.waste, each \"" + work + "\"")), work + over);
        }
        assertTrue(over.stream().anyMatch(line -> line.startsWith(Scenes.HELD + ", each \"diana held item\"")),
                over.toString());
        for (String work : Budget.AREAS.keySet()) {
            String owner = work.endsWith(", panel") ? AreaScenes.PANELS.toString() : "test.waste";
            assertTrue(over.stream().anyMatch(line -> line.startsWith(owner + ", each \"" + work + "\"")), work + over);
        }
        assertTrue(length > 0);
    }

    @Test
    void aWastefulFeatureIsOverBudgetOnTheTour() {
        var shares = Bench.tour(folder, 0, waste());
        List<String> over = overInBytes(shares);
        List<String> missed = new ArrayList<>();
        for (String work : shares.counts().keySet()) {
            // What follows belongs to the player or to nobody: a feature cannot take part in it.
            if (work.startsWith("marks ") || work.equals("replace line")) {
                continue;
            }
            if (over.stream().noneMatch(line -> line.startsWith("test.waste, each \"" + work + "\""))) {
                missed.add(work);
            }
        }
        assertEquals(List.of(), missed);
        assertTrue(shares.owners().values().stream().flatMap(List::stream)
                .anyMatch(cost -> cost.owner().equals(ReplayHarness.BACKGROUND)));
        assertTrue(over.stream().noneMatch(line -> line.startsWith(ReplayHarness.BACKGROUND.toString())));
    }

    private static ModuleDescriptor waste() {
        return new ModuleDescriptor(Id.of("test"), Set.of(), List.of(new FeatureDescriptor(Id.of("test.waste"),
                Scope.skyblock(), RulesRating.SAFE, true, () -> BudgetTest::wasteful)));
    }

    private static List<String> overInBytes(Bench.Shares shares) {
        return Budget.over(new Bench.Shares(shares.counts(), shares.owners().entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey, e -> e.getValue().stream().map(c -> new CostMeter.Cost(c.owner(), c.calls(), 0, c.bytes()))
                        .toList()))));
    }

    /** One pause of the machine is nobody's fault; what is slow in every round, or wasteful, still counts. */
    @Test
    void aPauseInOneRoundIsNotOverBudgetButSlowWorkIs() {
        var ok = round(100_000, 100_000);
        var paused = round(100_000, 9_000_000);
        assertEquals(List.of(), Budget.over(Bench.fastest(List.of(ok, ok, paused))));
        assertEquals(List.of(), Budget.over(Bench.fastest(List.of(paused, ok, ok))));
        assertEquals(List.of("test.b, each \"fact scoreboard\": 3000.0 us of 200, 1,000 bytes of 1,500"),
                Budget.over(Bench.fastest(List.of(paused, paused, paused))));
    }

    private static Bench.Shares round(long a, long b) {
        return new Bench.Shares(Map.of("fact scoreboard", 3L), Map.of("fact scoreboard", List.of(
                new CostMeter.Cost(Id.of("test.a"), 3, a, 3_000), new CostMeter.Cost(Id.of("test.b"), 3, b, 3_000))));
    }
}
