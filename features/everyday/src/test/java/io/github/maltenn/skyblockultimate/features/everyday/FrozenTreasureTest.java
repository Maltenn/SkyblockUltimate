package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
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

class FrozenTreasureTest {
    private static final String PREFIX = "FROZEN TREASURE! You found ";
    private static final String ICE = PREFIX + "Enchanted Ice!";
    private static final String PROC = "COMPACT! You found an Enchanted Ice!";
    private static final String HOODIE = PREFIX + "Einary's Red Hoodie!";
    private static final Id ID = Id.of("everyday.frozen_treasure");
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-21T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private Tracker tracker;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        tracker = game.services().trackers().tracker(ID);
        game.prices().name("ENCHANTED_ICE", "Enchanted Ice").bazaar("ENCHANTED_ICE", 12, 10);
        location("winter");
        profile("Apple", 1);
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().startsWith("frozen_treasure.")) {
                events.add(id.value());
                fields.add(data);
            }
        });
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void profile(String name, int number) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + number);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void gain(int amount) {
        game.kernel().events().post(new ItemGained("ENCHANTED_ICE", "ENCHANTED_ICE", "Enchanted Ice", amount));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(" ⏣ " + name))));
    }

    private Element card() {
        return TreasureCard.content(values);
    }

    private static Facts.SeenEntity encased(int x, String name, String block) {
        return new Facts.SeenEntity(x, Facts.SeenEntity.ENCASED_ITEM, name, x, 70, 0, 0, 0, block, null);
    }

    private void see(Facts.SeenEntity... seen) {
        game.accept(new Facts.Entities("Me", 0, 70, 0, List.of(seen)));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test
    void aPauseHoldsTheFindsAndStillTellsThem() {
        chat(ICE);
        game.services().trackers().setPaused(true);
        gain(4);
        advance(60);
        chat(ICE);
        gain(8);
        chat(PROC);
        advance(60);
        assertEquals(1, tracker.session("finds"));
        assertEquals(4, tracker.session("amount.ENCHANTED_ICE"));
        assertEquals(0, tracker.session("compact"));
        assertEquals(2, events.stream().filter("frozen_treasure.found"::equals).count(), events.toString());
        game.services().trackers().setPaused(false);
        advance(60);
        chat(ICE);
        advance(1);
        assertEquals(2, tracker.session("finds"));
        assertEquals(1, tracker.activeTime().toSeconds());
    }

    @Test
    void marksTreasureInSightOnlyInTheCave() {
        area("Jerry's Workshop");
        assertFalse(game.session().mobs().wanted());
        area("Glacial Cave");
        assertTrue(game.session().mobs().wanted());
        see(encased(3, "Packed Ice", "minecraft:ice"), encased(5, "Einary's Red Hoodie", "minecraft:packed_ice"),
                encased(7, "Somebody's Head", "minecraft:ice"), encased(9, "White Gift", "minecraft:glass"));
        assertEquals(2L, values.get(TreasureMarks.IN_SIGHT).orElseThrow());
        assertEquals(3, shapes().size());
        var plain = (Shape.Outline) shapes().getFirst();
        assertTrue(plain.throughWalls(), "over the ice around it");
        assertEquals(0xCC7AA2F7, plain.argb());
        assertEquals(TreasureMarks.RARE, ((Shape.Outline) shapes().get(1)).argb());
        assertEquals("Einary's Red Hoodie", ((Shape.Label) shapes().get(2)).text());
        assertTrue(((Shape.Label) shapes().get(2)).throughWalls());
        game.kernel().settings().set(TreasureMarks.COLOR, "00FF00");
        assertEquals(0xFF00FF00, ((Shape.Outline) shapes().getFirst()).argb());
        game.kernel().settings().set(TreasureMarks.COLOR, "nonsense");
        assertEquals(0xCC7AA2F7, ((Shape.Outline) shapes().getFirst()).argb());
        see();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(TreasureMarks.IN_SIGHT).isEmpty());
        see(encased(3, "Packed Ice", "minecraft:ice"));
        game.kernel().settings().set(TreasureMarks.HIGHLIGHT, false);
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedEncased().isEmpty());
        game.kernel().settings().set(TreasureMarks.HIGHLIGHT, true);
        see(encased(3, "Packed Ice", "minecraft:ice"));
        assertEquals(1, shapes().size());
        area("Jerry's Workshop");
        assertTrue(shapes().isEmpty());
    }

    @Test
    void measuresOnceAndRepricesAtActiveRate() {
        chat(ICE);
        chat(ICE);
        gain(9);
        gain(3);
        assertEquals(List.of("frozen_treasure.found", "frozen_treasure.measured"), events);
        assertEquals(Map.of("item", "Enchanted Ice", "id", "ENCHANTED_ICE", "session", 1L, "finds", 1L), fields.getFirst());
        assertEquals(Map.of("item", "Enchanted Ice", "amount", 9L), fields.getLast());
        assertEquals(1L, values.get(FrozenTreasure.FINDS).orElseThrow());
        assertEquals(90L, values.get(FrozenTreasure.COINS).orElseThrow());
        assertEquals(1440L, values.get(FrozenTreasure.ICE).orElseThrow());
        assertEquals(9, tracker.total("amount.ENCHANTED_ICE"));
        assertEquals(1, tracker.total("measured.ENCHANTED_ICE"));
        advance(59);
        assertTrue(values.get(FrozenTreasure.COINS_PER_HOUR).isEmpty());
        advance(1);
        assertEquals(5400L, values.get(FrozenTreasure.COINS_PER_HOUR).orElseThrow());
        game.prices().bazaar("ENCHANTED_ICE", 25, 20);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(180L, values.get(FrozenTreasure.COINS).orElseThrow());
        game.prices().npc("ENCHANTED_ICE", 3).valuation(Valuation.NPC);
        advance(1);
        assertEquals(27L, values.get(FrozenTreasure.COINS).orElseThrow());
    }

    @Test
    void learnsFromInventoryAcrossSessionsOnlyOnThisProfile() {
        chat(ICE);
        advance(3);
        gain(22);
        assertTrue(values.get(FrozenTreasure.COINS).isEmpty());
        assertTrue(card().toString().contains("1 without an amount"));
        assertEquals(1L, values.get(FrozenTreasure.UNPRICED).orElseThrow());
        chat(ICE);
        gain(7);
        assertEquals(140L, values.get(FrozenTreasure.COINS).orElseThrow());
        assertTrue(values.get(FrozenTreasure.UNPRICED).isEmpty());
        assertEquals(1L, values.get(FrozenTreasure.UNMEASURED).orElseThrow());
        profile("Banana", 2);
        assertTrue(values.get(FrozenTreasure.FINDS).isEmpty());
        chat(ICE);
        advance(3);
        assertTrue(values.get(FrozenTreasure.COINS).isEmpty());
        profile("Apple", 1);
        assertEquals(2L, values.get(FrozenTreasure.FINDS_TOTAL).orElseThrow());
        chat(ICE);
        advance(3);
        assertEquals(70L, values.get(FrozenTreasure.COINS).orElseThrow());
        tracker.resetSession();
        advance(1);
        assertEquals(Element.EMPTY, card());
        assertTrue(values.get(FrozenTreasure.FINDS).isEmpty());
        assertEquals(3L, values.get(FrozenTreasure.FINDS_TOTAL).orElseThrow());
    }

    @Test
    void limitedToCaveWhenKnownAndCompactIsNeverProfit() {
        assertEquals(Element.EMPTY, card());
        chat(PROC);
        assertEquals(1, tracker.session("compact_items.ENCHANTED_ICE"));
        assertEquals(160L, values.get(FrozenTreasure.ICE).orElseThrow());
        assertTrue(values.get(FrozenTreasure.COINS).isEmpty());
        assertEquals(List.of("frozen_treasure.compact"), events);
        assertEquals(Element.EMPTY, card());
        chat(PREFIX + "2x Enchanted Ice!");
        gain(15);
        assertEquals(20L, values.get(FrozenTreasure.COINS).orElseThrow());
        assertEquals(480L, values.get(FrozenTreasure.ICE).orElseThrow());
        assertNotEquals(Element.EMPTY, card());
        area("Village");
        assertEquals(Element.EMPTY, card());
        game.kernel().settings().set(FrozenTreasure.CAVE_ONLY, false);
        assertNotEquals(Element.EMPTY, card());
        game.kernel().settings().set(FrozenTreasure.CAVE_ONLY, true);
        area("Glacial Cave");
        assertTrue(values.get(FrozenTreasure.CAVE).orElseThrow());
        assertNotEquals(Element.EMPTY, card());
        game.kernel().settings().set(FrozenTreasure.HUD, false);
        assertEquals(Element.EMPTY, card());
        game.kernel().settings().set(FrozenTreasure.HUD, true);
        advance(300);
        assertEquals(Element.EMPTY, card());
    }

    @Test
    void rareAlertAndLateItemList() {
        chat(PREFIX + "White Gift!");
        assertTrue(game.alerts().isEmpty());
        chat(HOODIE);
        assertEquals("EINARYS_RED_HOODIE", fields.get(1).get("id"));
        assertEquals(List.of("title Einary's Red Hoodie!", "sound RARE"), game.alerts());
        assertEquals("frozen_treasure.rare", events.getLast());
        assertEquals(Map.of("item", "Einary's Red Hoodie", "session", 1L), fields.getLast());
        String id = "EINARY_RED_HOODIE";
        game.prices().name(id, "Einary's Red Hoodie").lowestBin(id, 50000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.NPC));
        game.kernel().events().post(new ItemGained(id, id, "Einary's Red Hoodie", 1));
        assertEquals(50000L, values.get(FrozenTreasure.COINS).orElseThrow());
        assertEquals(1, tracker.total("find." + id));
        assertEquals(0, tracker.total("find.EINARYS_RED_HOODIE"));
        game.kernel().settings().set(FrozenTreasure.ROWS, 1L);
        assertTrue(card().toString().contains("Hoodie"));
        assertFalse(card().toString().contains("White Gift"));
        game.kernel().settings().set(FrozenTreasure.RARE_ITEMS, "Other, white GIFT");
        game.kernel().settings().set(FrozenTreasure.RARE_TITLE, false);
        advance(3);
        chat(PREFIX + "White Gift!");
        assertEquals("frozen_treasure.rare", events.getLast());
        assertEquals(2, game.alerts().size());
    }

    @Test
    void filteringLeavesBothCountsIntact() {
        var filter = game.services().chatFilter();
        int count = 0;
        for (String mode : List.of("keep", "hide", "compact")) {
            game.kernel().settings().set(FrozenTreasure.CHAT, mode);
            count++;
            Decision expected = switch (mode) {
                case "keep" -> Decision.KEEP;
                case "hide" -> Decision.HIDE;
                default -> Decision.replace("Frozen Treasure: Enchanted Ice · " + count);
            };
            assertEquals(expected, filter.decide(ICE));
            assertEquals(mode.equals("keep") ? Decision.KEEP : Decision.HIDE, filter.decide(PROC));
            chat(ICE);
            assertEquals(expected, filter.decide(ICE));
            chat(PROC);
            assertEquals(count, tracker.session("finds"));
            assertEquals(count, tracker.session("compact"));
            advance(1);
        }
    }

    @Test
    void scopeReentryAndDisable() {
        game.kernel().settings().set(FrozenTreasure.CHAT, "hide");
        chat(ICE);
        for (String mode : List.of("hub", "mining_3")) {
            location(mode);
            chat(PROC);
            chat(HOODIE);
            assertEquals(Decision.KEEP, game.services().chatFilter().decide(ICE));
            assertClear();
        }
        location("jerrys_workshop");
        gain(3);
        assertEquals(1L, values.get(FrozenTreasure.FINDS).orElseThrow());
        assertTrue(values.get(FrozenTreasure.LAST_ITEM).isEmpty());
        assertTrue(values.get(FrozenTreasure.COMPACT).isEmpty());
        assertEquals(List.of("frozen_treasure.found"), events);
        assertTrue(game.alerts().isEmpty());
        chat(ICE);
        game.kernel().settings().set(Setting.toggle(ID.value() + ".enabled", true), false);
        game.kernel().features().refresh();
        gain(2);
        assertClear();
        assertEquals(Decision.KEEP, game.services().chatFilter().decide(ICE));
        assertEquals(0, tracker.total("amount.ENCHANTED_ICE"));
    }

    @Test
    void firstSidebarKeepsWaitButWorldChangeEndsIt() {
        chat(ICE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"))));
        gain(3);
        advance(1);
        chat(ICE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m2A"))));
        gain(9);
        assertEquals(3, tracker.session("amount.ENCHANTED_ICE"));
        assertEquals(2, tracker.session("finds"));
        assertTrue(values.get(FrozenTreasure.LAST_ITEM).isEmpty());
        assertEquals(Element.EMPTY, card());
        assertEquals(List.of("frozen_treasure.found", "frozen_treasure.measured", "frozen_treasure.found"), events);
    }

    @Test
    void profileHandoffBuffersNewFindsWithoutReplayingThem() {
        chat(ICE);
        chat("You are playing on profile: Banana");
        gain(3);
        assertTrue(values.get(FrozenTreasure.COINS).isEmpty());
        chat(ICE);
        gain(4);
        assertEquals(0, tracker.total("amount.ENCHANTED_ICE"));
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        assertEquals(4, tracker.total("amount.ENCHANTED_ICE"));
        assertEquals(1L, values.get(FrozenTreasure.FINDS_TOTAL).orElseThrow());
        assertEquals(40L, values.get(FrozenTreasure.COINS).orElseThrow());
        assertEquals(List.of("frozen_treasure.found", "frozen_treasure.found", "frozen_treasure.measured"), events);
    }

    private void assertClear() {
        assertEquals(Element.EMPTY, card());
        assertTrue(values.published().stream().noneMatch(id -> id.value().startsWith("frozen_treasure.")));
    }
}
