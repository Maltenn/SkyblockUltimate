package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class FameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("items.fame.enabled", true);
    private static final List<String> LORE = List.of("Your rank: Councilor", "Your total: 86,820,000 Fame",
            "Next rank: Minister", "   86,820,000/100M", "Bits Multiplier: 2.592x", "Election Votes: 100");
    private static final List<String> SHOP = List.of("Fame Rank: Councilor");
    private final List<Map<String, Object>> triggers = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private long now = 100;

    @BeforeEach
    void start(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochSecond(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        game.services().triggers().listen(Id.of("items.fame_rank_up"), triggers::add);
    }

    @AfterEach
    void clean() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void menu(String title, List<String> lore) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(15, "minecraft:golden_helmet", null, 1, GameText.of(title.equals("Community Shop")
                        ? title : "Fame Rank"), lore.stream().map(GameText::of).toList()),
                new SlotItem(11, "minecraft:diamond", null, 1, GameText.of("Bits"),
                        List.of(GameText.of("Per Cookie: +12,442 bits available"))))));
    }

    private List<String> tips(List<String> lore, boolean shift) {
        return game.services().tooltips().iconLines(lore, shift).stream().map(TooltipLine::text).toList();
    }

    private void enable(boolean enabled) {
        game.kernel().settings().set(ENABLED, enabled);
        game.kernel().features().refresh();
    }

    @Test
    void hoverAndLifecycle() {
        menu("Booster Cookie", LORE);
        assertEquals(List.of("Minister in 13,180,000 Fame", "Spend 13,180,000 Bits or 65,900 Gems",
                "Bits from about 1,060 cookies", "Next: Bits ×2.640, +12,672 per cookie (+230)"), tips(LORE, false));
        assertEquals(7, tips(LORE, true).size());
        assertEquals("Premier · 135M · ×2.664", tips(LORE, true).get(4));
        assertTrue(tips(SHOP, false).isEmpty());
        assertEquals(13180000, values.get(Fame.TO_NEXT).orElseThrow());
        assertEquals(14.82 / 28, values.get(Fame.PROGRESS).orElseThrow(), 0.000001);
        assertTrue(values.get(Fame.NEXT_VOTES).isEmpty());
        game.kernel().settings().set(Fame.LADDER, false);
        assertEquals(4, tips(LORE, true).size());
        game.kernel().settings().set(Fame.TOOLTIP, false);
        assertTrue(tips(LORE, false).isEmpty());
        game.kernel().settings().set(Fame.TOOLTIP, true);
        enable(false);
        assertTrue(values.get(Fame.RANK).isEmpty());
        assertTrue(values.get(Fame.TOTAL).isEmpty());
        assertTrue(tips(LORE, false).isEmpty());
        enable(true);
        assertEquals(4, tips(LORE, false).size());
        menu("Chest", LORE);
        assertTrue(tips(LORE, true).isEmpty());
    }

    private List<String> alerts() {
        return game.services().alerts().log().since(0).stream().filter(e -> e.kind().equals("line"))
                .map(e -> e.text()).toList();
    }

    @Test
    void chatAloneAnnounces() {
        game.kernel().settings().set(Fame.LINE, true);
        menu("Community Shop", SHOP);
        assertEquals(List.of("Next: Minister at 100M Fame"), tips(SHOP, true));
        menu("Booster Cookie", LORE);
        chat("Party > Alice: FAME RANK UP Senator");
        assertTrue(triggers.isEmpty());
        chat("  FAME RANK UP Minister");
        assertTrue(values.get(Fame.TOTAL).isEmpty());
        assertEquals(List.of("Minister · Bits ×2.640 · next Premier at 135M"), alerts());
        menu("Community Shop", List.of("Fame Rank: Premier"));
        assertEquals("Premier", values.get(Fame.RANK).orElseThrow());
        assertEquals(1, alerts().size());
        assertEquals(1, triggers.size());
        assertEquals(35000000L, triggers.getFirst().get("to_next"));
        game.kernel().settings().set(Fame.LINE, false);
        chat("  FAME RANK UP Chancellor");
        assertEquals(1, alerts().size());
        assertEquals(2, triggers.size());
    }

    @Test
    void restoreSilently() {
        enable(false);
        game.kernel().settings().set(Fame.STATE, FameState.EMPTY.read(FameStateTest.FULL, "id", 1).encode());
        enable(true);
        assertEquals(86820000, values.get(Fame.TOTAL).orElseThrow());
        assertTrue(alerts().isEmpty());
        assertTrue(triggers.isEmpty());
    }

    @Test
    void purchasesAndBaselines() {
        menu("Booster Cookie", LORE);
        try (var bits = values.publish(SkyblockValues.BITS);
             var server = values.publish(SkyblockValues.SERVER)) {
            bits.set(16278L);
            bits.set(6278L);
            assertEquals(86820000, values.get(Fame.TOTAL).orElseThrow());
            menu("Community Shop", SHOP);
            bits.set(16278L);
            bits.set(6278L);
            assertEquals(86830000, values.get(Fame.TOTAL).orElseThrow());
            assertTrue(values.get(Fame.ESTIMATED).orElseThrow());
            assertTrue(tips(SHOP, false).getFirst().contains("~"));
            server.set("m1A");
            bits.set(5000L);
            chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
            bits.set(4000L);
            game.kernel().settings().set(Fame.TRACK, false);
            bits.set(3000L);
            game.kernel().settings().set(Fame.TRACK, true);
            assertEquals(86830000, values.get(Fame.TOTAL).orElseThrow());
            game.accept(new Facts.MenuClosed(1));
            now += 9;
            bits.set(2000L);
            now += 2;
            bits.set(1000L);
            assertEquals(86831000, values.get(Fame.TOTAL).orElseThrow());
            menu("Bits Shop", List.of());
            bits.set(500L);
            assertEquals(86831500, values.get(Fame.TOTAL).orElseThrow());
            menu("Booster Cookie", LORE);
            assertFalse(values.get(Fame.ESTIMATED).orElseThrow());
            assertEquals(86820000, values.get(Fame.TOTAL).orElseThrow());
        }
    }

    @Test
    void serverAndBitsChangingTogether() {
        menu("Booster Cookie", LORE);
        menu("Community Shop", SHOP);
        sidebar("m1A", 16278);
        sidebar("m1A", 6278);
        sidebar("m1B", 5000);
        assertEquals(86830000, values.get(Fame.TOTAL).orElseThrow());
    }

    /** The first purchase after a warp was lost: the profile id arrives after the purse and dropped its reading. */
    @Test
    void firstPurchaseAfterAWarpCounts() {
        menu("Booster Cookie", LORE);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        sidebar("m1B", 16278);
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        menu("Community Shop", SHOP);
        sidebar("m1B", 6278);
        assertEquals(86830000, values.get(Fame.TOTAL).orElseThrow());
    }

    private void sidebar(String server, long bits) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server), GameText.of("Bits: " + bits))));
    }
}
