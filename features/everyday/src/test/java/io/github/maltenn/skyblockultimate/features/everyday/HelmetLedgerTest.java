package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HelmetLedgerTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-25T12:00:00Z");
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.prices().name("ISOPOD_HUSK", "Isopod Husk").lowestBin("ISOPOD_HUSK", 1_000_000)
                .bazaar("ENCHANTMENT_ULTIMATE_FLASH_1", 300, 200).lowestBin("FLYING_FISH;4", 50_000_000)
                .name("DYE_NECRON", "Necron Dye").lowestBin("DYE_NECRON", 90_000_000);
        location("mini1");
        profile(1);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String server) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, "hub", null));
    }

    private void profile(int number) {
        chat("You are playing on profile: " + (number == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + number);
    }

    private void chat(String formatted) {
        game.accept(new Facts.Chat(new GameText(formatted.replaceAll("§.", ""), formatted), false));
    }

    private HelmetLedger.Sheet sheet() {
        return values.get(HelmetLedger.VIEW).orElseThrow().sheet();
    }

    private Element card() {
        return HelmetLedger.content(values);
    }

    @Test
    void itemsAreCountedAndPriced() {
        assertEquals(Element.EMPTY, card());
        chat("JACKPOT! You just DOUBLED a Isopod Husk x3!");
        chat("WOMP WOMP! Your High Class Archfiend Helmet just DELETED a Isopod Husk!");
        chat("WOMP WOMP! You just DELETED a Enchanted Book (Flash I)!");
        chat("JACKPOT! You just DOUBLED a §7[Lvl 1] §6Flying Fish§r!");
        chat("JACKPOT! You just DOUBLED a Mystery Thing!");
        assertEquals(5, sheet().doubled());
        assertEquals(2, sheet().deleted());
        assertEquals(1, sheet().unpriced());
        assertEquals(53_000_000, sheet().gained());
        assertEquals(1_000_200, sheet().lost());
        assertEquals(51_999_800, values.get(HelmetLedger.NET).orElseThrow());
        assertEquals("Isopod Husk", sheet().rows().get(1).name());
        assertTrue(sheet().rows().stream().anyMatch(row -> row.name().equals("Flash I")));
        String shown = card().toString();
        assertTrue(shown.contains("+3 −1") && shown.contains("No price"), shown);
        assertTrue(shown.contains("This mayor"), shown);
    }

    @Test
    void shardsHaveTheirOwnIds() {
        game.prices().bazaar("SHARD_SEA_ARCHER", 30, 20);
        chat("JACKPOT! You just DOUBLED a Bogged Shard x2!");
        assertEquals(40, sheet().gained());
        // Items like any other, although their names end the same way.
        game.prices().name("PRISMARINE_SHARD", "Prismarine Shard").bazaar("PRISMARINE_SHARD", 9, 5);
        chat("JACKPOT! You just DOUBLED a Prismarine Shard x2!");
        assertEquals(50, sheet().gained());
        assertEquals(0, sheet().unpriced());
    }

    @Test
    void typedLinesDoNotCount() {
        chat("[MVP+] Finch: JACKPOT! You just DOUBLED a Isopod Husk!");
        chat("Party > Finch: WOMP WOMP! You just DELETED a Isopod Husk!");
        assertTrue(values.get(HelmetLedger.VIEW).isEmpty());
    }

    @Test
    void onlyYourOwnDye() {
        game.kernel().events().post(new MobsUpdated(List.of(), "River_7"));
        values.publish(SkyblockValues.ARMOR_HELMET).set(helmet());
        chat("WOW! Finch found a Necron Dye!");
        chat("Miraculously, this item was DOUBLED by their High Class Archfiend Helmet!");
        game.ticks(80);
        assertTrue(values.get(HelmetLedger.VIEW).isEmpty());
        chat("WOW! River_7 found a Necron Dye!");
        chat("Tragically, this item was DELETED by their High Class Archfiend Helmet!");
        assertEquals(1, sheet().deleted());
        assertEquals(90_000_000, sheet().lost());
    }

    @Test
    void warpsProfilesAndResets() {
        chat("JACKPOT! You just DOUBLED a Isopod Husk!");
        game.accept(new Facts.Connection(true));
        location("mini2");
        profile(1);
        assertEquals(Element.EMPTY, card(), "old results stay off the screen");
        assertEquals(1, sheet().doubled());
        chat("WOMP WOMP! You just DELETED a Isopod Husk!");
        assertNotEquals(Element.EMPTY, card());
        profile(2);
        assertTrue(values.get(HelmetLedger.VIEW).isEmpty());
        assertEquals(Element.EMPTY, card());
        profile(1);
        assertEquals(1, sheet().deleted());
        game.kernel().settings().set(HelmetLedger.PERIOD, "session");
        chat("JACKPOT! You just DOUBLED a Isopod Husk!");
        game.services().trackers().tracker(Id.of("everyday.helmet_ledger")).resetSession();
        assertTrue(values.get(HelmetLedger.VIEW).isEmpty());
        game.kernel().settings().set(HelmetLedger.PERIOD, "total");
        assertEquals(TrackPeriod.TOTAL, values.get(HelmetLedger.VIEW).orElseThrow().period());
        assertEquals(2, sheet().doubled());
    }

    @Test
    void aNewMayorStartsEmpty() {
        chat("JACKPOT! You just DOUBLED a Isopod Husk!");
        now = now.plus(Duration.ofHours(125));
        game.ticks(1200);
        assertTrue(values.get(HelmetLedger.VIEW).isEmpty());
        chat("WOMP WOMP! You just DELETED a Isopod Husk!");
        assertEquals(0, sheet().doubled());
        assertEquals(1, values.get(HelmetLedger.VIEW).orElseThrow().ever().doubled());
    }

    private static SkyblockItem helmet() {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + HelmetDrops.HELMET + "\"}"),
                "High Class Archfiend Helmet", List.of(), 1).orElseThrow();
    }
}
