package io.github.maltenn.skyblockultimate.domain.fact;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem.PetIdentity;
import java.util.UUID;
import java.util.List;
import org.junit.jupiter.api.Test;

class FactCodecTest {
    @Test
    void oldMenuItemsDefaultToNoGlint() {
        var old = FactCodec.decode("""
                {"tick":1,"type":"menu_contents","fact":{"containerId":3,"items":[{"slot":10,"itemId":"minecraft:stone","count":1,"name":{"plain":"Stone","formatted":"Stone"},"lore":[]}]}}
                """);
        assertEquals(false, ((Facts.MenuContents) old.fact()).items().getFirst().glint());
    }

    @Test
    void petIdentitySurvivesReplay() {
        var pet = new SlotItem(10, "minecraft:player_head", "PET", 1, GameText.of("[Lvl 8] Squid"),
                List.of(), false, new PetIdentity(new UUID(0, 12), Rarity.RARE, true));
        var current = new TimedFact(2, new Facts.MenuContents(3, List.of(pet)));
        assertEquals(current, FactCodec.decode(FactCodec.encode(current)));
    }

    @Test
    void liveAuctionDataStaysOutOfRecordings() {
        var item = io.github.maltenn.skyblockultimate.domain.item.ItemReader.shown("Private", List.of());
        var slot = new SlotItem(13, "minecraft:stone", "STONE", 1, GameText.of("Stone"), List.of(), false, null, item);
        var line = FactCodec.encode(new TimedFact(2, new Facts.MenuContents(3, List.of(slot))));
        assertEquals(false, line.contains("Private"));
        assertEquals(null, ((Facts.MenuContents) FactCodec.decode(line).fact()).items().getFirst().auctionItem());
    }

    @Test
    void menuGlintSurvivesReplay() {
        var stone = new SlotItem(10, "minecraft:stone", null, 1, GameText.of("Stone"), List.of(), true);
        var current = new TimedFact(2, new Facts.MenuContents(3, List.of(stone)));
        assertEquals(current, FactCodec.decode(FactCodec.encode(current)));
    }

    @Test
    void chatHoverIsOptionalInOldRecordings() {
        TimedFact old = FactCodec.decode("""
                {"tick":1,"type":"chat","fact":{"text":{"plain":"Hi","formatted":"Hi"},"actionBar":false}}
                """);
        assertEquals(List.of(), ((Facts.Chat) old.fact()).hover());
        TimedFact current = new TimedFact(2, new Facts.Chat(GameText.of("Hi"), false, List.of("a", "b")));
        assertEquals(current, FactCodec.decode(FactCodec.encode(current)));
    }

    @Test
    void oldEntitiesHaveNoAge() {
        var line = """
                {"tick":2,"type":"entities","fact":{"self":"Me","entities":[{"id":1,"kind":"name_tag"}]}}
                """;
        var seen = (Facts.Entities) FactCodec.decode(line).fact();
        org.junit.jupiter.api.Assertions.assertNull(seen.entities().getFirst().age());
    }

    @Test
    void everyFactTypeSurvivesARoundTrip() {
        GameText title = new GameText("Bazaar ➜ Farming", "§8Bazaar ➜ Farming");
        List<Fact> facts = List.of(
                new Facts.Connection(true),
                new Facts.HypixelHello("PRODUCTION"),
                new Facts.Location("mini1", "SKYBLOCK", null, "garden", "Garden"),
                new Facts.Chat(GameText.of("Hello \"world\" <tag>"), false),
                new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 5"))),
                new Facts.TabList(GameText.EMPTY, GameText.of("footer"), List.of(GameText.of("Area: Garden"))),
                new Facts.MenuOpened(3, title, 54),
                new Facts.MenuContents(3, List.of(new SlotItem(
                        10, "minecraft:wheat", "WHEAT", 64, GameText.of("Wheat"), List.of(GameText.of("Sell: 6"))))),
                new Facts.MenuClosed(3));

        for (Fact fact : facts) {
            TimedFact timed = new TimedFact(42, fact);
            assertEquals(timed, FactCodec.decode(FactCodec.encode(timed)), fact.getClass().getSimpleName());
        }
    }

    @Test
    void unknownTypesAndBrokenLinesAreRejectedWithAReason() {
        assertThrows(IllegalArgumentException.class,
                () -> FactCodec.decode("{\"tick\":1,\"type\":\"teleport\",\"fact\":{}}"));
        assertThrows(IllegalArgumentException.class, () -> FactCodec.decode("not json"));
        assertThrows(IllegalArgumentException.class,
                () -> FactCodec.decode("{\"tick\":1,\"type\":\"hypixel_hello\",\"fact\":{}}"));
    }

    @Test
    void queueHandsFactsOverInOrder() {
        FactQueue queue = new FactQueue();
        queue.offer(new Facts.Connection(true));
        queue.offer(new Facts.Connection(false));
        List<Fact> drained = new java.util.ArrayList<>();
        queue.drain(drained::add);
        assertEquals(List.of(new Facts.Connection(true), new Facts.Connection(false)), drained);
    }
}
