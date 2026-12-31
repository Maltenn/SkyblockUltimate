package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.Sacrifice.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class SacrificeTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String BOOTS = "SACRIFICE! You turned Ender Boots into 3 Dragon Essence!";
    private static final String HELMET = "SACRIFICE! You turned Ender Helmet into 3 Dragon Essence!";
    private static final String OLD = "SACRIFICE! You turned Old Dragon Helmet into 25 Dragon Essence!";
    private static final String WISE = "SACRIFICE! You turned Wise Dragon Helmet into 25 Dragon Essence!";
    private static final String FRAGS = "BONUS LOOT! You also received 17x Wise Dragon Fragment from your sacrifice!";
    private static final String RESIDUE = "BONUS LOOT! You also received Ritual Residue from your sacrifice!";
    private final List<Map<String, Object>> own = new ArrayList<>();
    private final List<Map<String, Object>> bonus = new ArrayList<>();
    @TempDir Path dir;
    private ReplayHarness game;
    private Tracker store;
    private Values values;
    private Instant now = Instant.EPOCH;

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(dir, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().value().equals("combat.sacrifice")).toList()));
        values = game.session().values();
        store = game.kernel().services().get(Trackers.class).tracker(Id.of("combat.sacrifice"));
        game.services().triggers().listen(Id.of("combat.sacrifice"), own::add);
        game.services().triggers().listen(Id.of("combat.sacrifice_bonus"), bonus::add);
        game.prices().bazaar("ESSENCE_DRAGON", 20, 10)
                .name("BOOTS", "Ender Boots").npc("BOOTS", 100)
                .name("WISE", "Wise Dragon Helmet").lowestBin("WISE", 300)
                .name("FRAG", "Wise Dragon Fragment").bazaar("FRAG", 30, 20)
                .name("RESIDUE", "Ritual Residue").lowestBin("RESIDUE", 500);
        game.warp("mini1A", "combat_3", "Apple", PROFILE);
    }

    @Test void aRecombobulatedPieceIsNotSoldLikeAPlainOne() {
        var prices = new io.github.maltenn.skyblockultimate.testkit.FixedPrices().bazaar("ESSENCE_DRAGON", 20, 10)
                .lowestBin("WISE_DRAGON_HELMET", 100).lowestBin("WISE_DRAGON_HELMET+RECOMB", 9_000);
        var plain = item("WISE_DRAGON_HELMET", "Wise Dragon Helmet");
        var better = new SkyblockItem(plain.id(), plain.uuid(), plain.name(), plain.lore(), 1, plain.rarity(), plain.type(),
                true, plain.reforge(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        assertEquals(150, AltarEstimate.of(plain, OptionalDouble.empty(), prices).net().orElseThrow());
        assertEquals(-8_750, AltarEstimate.of(better, OptionalDouble.empty(), prices).net().orElseThrow());
    }

    @Test void estimateBeforeThePieceIsGone() {
        var at = new Vec3[]{new Vec3(-595, 5, -270)};
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(at[0]); }
        });
        game.prices().lowestBin("WISE_DRAGON_HELMET", 400).lowestBin("END_BOOTS", 10);
        var hand = values.publish(SkyblockValues.HELD_ITEM);
        hand.set(item("ASPECT_OF_THE_END", "Aspect of the End"));
        assertTrue(values.get(BEFORE).isEmpty());
        hand.set(item("WISE_DRAGON_HELMET", "Wise Dragon Helmet"));
        // 25 essence at 10 less a sale at 400. Without fragment prices nothing is said about a bonus.
        String text = values.get(BEFORE).orElseThrow().toString();
        assertTrue(text.contains("25 essence · −150"), text);
        assertFalse(text.contains("bonus"), text);
        assertTrue(values.get(RECENT).orElseThrow());
        game.prices().lowestBin("WISE_FRAGMENT", 100).lowestBin("RITUAL_RESIDUE", 0).lowestBin("SUMMONING_EYE", 0)
                .lowestBin("DRAGON_HORN", 0);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        // 45% of 82% of 17.5 fragments at 100.
        assertTrue(values.get(BEFORE).orElseThrow().toString().contains("+496"), values.get(BEFORE).toString());
        var lines = game.services().tooltips().lines(item("WISE_DRAGON_HELMET", "Wise Dragon Helmet"));
        assertEquals(List.of("Draconic Altar: 25 essence · −150", "With an average bonus: +496"),
                lines.stream().map(TooltipLine::text).toList());
        // Your own altar knows better than the table.
        chat(WISE.replace("25", "35"));
        assertTrue(values.get(BEFORE).orElseThrow().toString().contains("35 essence"));
        at[0] = new Vec3(-560, 5, -270);
        game.ticks(20);
        assertTrue(values.get(BEFORE).isEmpty());
        assertTrue(values.get(RECENT).isPresent(), "The result stays its minute");
        at[0] = new Vec3(-595, 5, -270);
        hand.set(item("END_BOOTS", "Ender Boots"));
        assertTrue(values.get(BEFORE).orElseThrow().toString().contains("3 essence · +20"));
        game.kernel().settings().set(ESTIMATE, false);
        assertTrue(values.get(BEFORE).isEmpty());
        game.kernel().settings().set(TOOLTIP, false);
        assertEquals(List.of(), game.services().tooltips().lines(item("END_BOOTS", "Ender Boots")));
    }

    @Test void altarAmountsByKind() {
        assertEquals(List.of(25L, 40L, 80L, 45L, 60L, 3L, 0L, 0L), java.util.stream.Stream.of("OLD_DRAGON_HELMET",
                "YOUNG_DRAGON_CHESTPLATE", "SUPERIOR_DRAGON_CHESTPLATE", "HOLY_DRAGON_LEGGINGS",
                "ASPECT_OF_THE_DRAGON", "ENDER_MONOCLE", "FROZEN_DRAGON_HELMET", "ENDER_DRAGON_SWORD")
                .map(AltarEstimate::essence).toList());
    }

    private static SkyblockItem item(String id, String name) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private static boolean loss(Element card) {
        return card.toString().contains(Tone.DANGER.text().toString());
    }

    private void chat(String... lines) {
        for (String line : lines) game.accept(new Facts.Chat(GameText.of(line), false));
    }

    @Test void onlyOwnWholeLinesInTheEnd() {
        chat("SACRIFICE! [MVP++] Mikecraft1224 turned Young Dragon Boots into 40 Dragon Essence!",
                "BONUS LOOT! They also received Ritual Residue from their sacrifice!", "Bob: " + BOOTS, WISE + " extra");
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(RECENT).isEmpty());
        game.warp("mini2A", "hub", "Apple", PROFILE);
        chat(BOOTS, RESIDUE);
        assertTrue(own.isEmpty());
        assertTrue(bonus.isEmpty());
        assertEquals(0, store.total("count"));
    }

    @Test void secondItemGetsBonusAndLossIsVisibleUntilThen() {
        chat(BOOTS, WISE);
        assertEquals(-50L, values.get(LAST).orElseThrow());
        assertTrue(loss(values.get(CARD).orElseThrow().content()));
        assertEquals(Map.of("item", "Wise Dragon Helmet", "essence", 25L, "net", -50L), own.getLast());
        assertTrue(values.get(RECENT).orElseThrow());
        chat(FRAGS);
        assertEquals(290L, values.get(LAST).orElseThrow());
        assertFalse(loss(values.get(CARD).orElseThrow().content()));
        assertEquals(220L, values.get(NET).orElseThrow());
        assertEquals(28L, values.get(ESSENCE).orElseThrow());
        assertEquals(2L, values.get(COUNT).orElseThrow());
        assertEquals(-70, store.total("net:Ender Boots"));
        assertEquals(290, store.session("net:Wise Dragon Helmet"));
        assertEquals(Map.of("item", "Wise Dragon Fragment", "amount", 17L), bonus.getFirst());
        now = now.plusSeconds(61);
        game.ticks(20);
        assertTrue(values.get(RECENT).isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test void unattachedLootNeverChangesTheLastResult() {
        chat(RESIDUE);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(1L, bonus.getFirst().get("amount"));
        chat(BOOTS);
        now = now.plusSeconds(6);
        chat(RESIDUE);
        assertEquals(2, store.session("loot:Ritual Residue"));
        assertEquals(-70L, values.get(NET).orElseThrow());
        assertEquals(-70L, values.get(LAST).orElseThrow());
    }

    @Test void missingAndAmbiguousPricesDoNotBecomeZero() {
        chat(HELMET, OLD);
        assertFalse(own.getFirst().containsKey("net"));
        assertEquals("Old Dragon Helmet", store.label("last_missing").orElseThrow());
        game.prices().name("DUP", "Ender Boots").npc("DUP", 1);
        chat(BOOTS);
        assertTrue(values.get(LAST).isEmpty());
        chat(WISE, "BONUS LOOT! You also received Mystery from your sacrifice!");
        assertEquals(1, store.total("loot:Mystery"));
        assertEquals("Mystery", store.label("last_missing").orElseThrow());
        assertTrue(values.get(NET).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        assertEquals(56L, values.get(ESSENCE).orElseThrow());
    }

    @Test void decoratedNamesAndGroupedAmounts() {
        String name = "⚚ Ancient Wise Dragon Helmet ✪✪✪ ➊";
        game.accept(new Facts.Chat(new GameText("SACRIFICE! You turned " + name + " into 1,250 Dragon Essence!",
                "§c§lSACRIFICE! §r§eYou turned §r§6" + name + " §r§einto §r§d1,250 Dragon Essence§r§e!"), false));
        chat(FRAGS.replace("17x", "1,017x"));
        assertEquals(1250, store.total("essence:" + name));
        assertEquals(1017, store.total("loot:Wise Dragon Fragment"));
        assertTrue(values.get(LAST).isEmpty());
    }

    @Test void noNpcPriceForEssenceMeansNoNet() {
        game.prices().valuation(Valuation.NPC);
        chat(BOOTS);
        assertTrue(values.get(NET).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        assertEquals("Dragon Essence", store.label("last_missing").orElseThrow());
        assertEquals(3L, values.get(ESSENCE).orElseThrow());
    }

    @Test void detailsRankFiveWithoutDroppingOtherTotals() {
        chat(BOOTS, HELMET, OLD, WISE, WISE, WISE.replace("Wise", "Young"), OLD.replace("Old", "Strong"));
        var book = new SacrificeBook(store, game.prices());
        for (boolean session : List.of(true, false)) {
            var top = book.top(session);
            assertEquals(5, top.size());
            assertEquals("Wise Dragon Helmet", top.getFirst().name());
            assertEquals(2, top.getFirst().count());
            assertEquals(50, top.getFirst().essence());
            assertEquals(-100, top.getFirst().net().orElseThrow());
            assertEquals(7, book.stats("", session).count());
        }
    }

    @Test void npcValuationForAllThreeParts() {
        game.prices().valuation(Valuation.NPC).npc("ESSENCE_DRAGON", 2).npc("WISE", 90).npc("RESIDUE", 3);
        chat(WISE, RESIDUE);
        assertEquals(-37L, values.get(NET).orElseThrow());
        game.kernel().settings().set(SHOW_NET, false);
        assertFalse(loss(values.get(CARD).orElseThrow().content()));
        game.kernel().settings().set(CARD_ON, false);
        chat(BOOTS);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(-131L, values.get(NET).orElseThrow());
    }

    @Test void warpAndRestartNeverReplayOrAttachOldLoot() {
        chat(BOOTS);
        game.warp("mini2A", "combat_3", "Apple", PROFILE);
        assertTrue(values.get(RECENT).isEmpty());
        chat(RESIDUE);
        assertEquals(-70L, values.get(LAST).orElseThrow());
        assertEquals(1, store.session("count"));
        game.services().flush();
        healthy();
        start();
        assertEquals(1, store.total("count:Ender Boots"));
        assertEquals(1, store.total("loot:Ritual Residue"));
        assertTrue(values.get(COUNT).isEmpty());
        assertTrue(values.get(RECENT).isEmpty());
        assertEquals(-70L, values.get(LAST).orElseThrow());
        assertEquals(1, own.size());
        assertEquals(1, bonus.size());
    }

    @Test void profilesAreIndependent() {
        chat(BOOTS);
        game.warp("mini3A", "combat_3", "Pear", "691d6a3b-23ea-4541-80b5-771facc73b11");
        assertTrue(values.get(LAST).isEmpty());
        chat(WISE);
        assertEquals(25, store.total("essence"));
        game.warp("mini4A", "combat_3", "Apple", PROFILE);
        assertEquals(3, store.total("essence"));
        assertEquals(-70L, values.get(LAST).orElseThrow());
        assertTrue(values.get(RECENT).isEmpty());
    }
}
