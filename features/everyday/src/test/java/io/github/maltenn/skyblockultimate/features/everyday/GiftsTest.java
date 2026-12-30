package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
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

class GiftsTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;
    private final List<String> events = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> payloads = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        hand = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("gifts.")) {
                events.add(id.value());
                payloads.add(fields);
            }
        });
        values.observe(Id.of("sbu.alert.line"), value -> value.ifPresent(v -> lines.add(v.toString())));
        chat("You are playing on profile: Apple");
        identify(1);
        game.prices().name("SNOW_SUIT_HELMET", "Snow Suit Helmet").lowestBin("SNOW_SUIT_HELMET", 900)
                .lowestBin("WHITE_GIFT", 300).npc("WHITE_GIFT", 5).npc("SNOW_SUIT_HELMET", 60);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void identify(int n) {
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + n);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void sync(String count) {
        game.menuInTwoParts(1, "Generow", List.of(new SlotItem(7, "minecraft:paper", null, 1,
                GameText.of("Stats"), List.of(GameText.of("Unique Players Gifted: " + count)))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void hold(String id) {
        hand.set(ItemReader.read(Map.of("id", id), id, List.of(), 10).orElseThrow());
    }

    private void lose(String id) {
        game.kernel().events().post(new ItemLost(id, id, id, 1));
    }

    @Test
    void rewardsAndAlerts() {
        chat("RARE! +5,000 Coins gift with [MVP+] kizzazz!");
        assertEquals(List.of("gifts.reward"), events);
        assertEquals(Map.of("rarity", "rare", "kind", "coins", "item", "", "amount", 5000L,
                "coins", 5000L, "partner", "kizzazz", "session", 1L), payloads.getFirst());
        chat("COMMON! +500 Combat XP gift with CreationV3!");
        chat("EXTRA! +1 North Star");
        chat("SWEET! 2x Snow Suit Helmet gift with Alex!");
        assertEquals(1800L, payloads.getLast().get("coins"));
        assertTrue(lines.isEmpty());
        chat("SANTA TIER! Cryopowder Shard gift with MicrosoftDotInc!");
        chat("SANTA TIER! Cryopowder Shard gift with MicrosoftDotInc!");
        assertEquals(List.of("Santa gift · Cryopowder Shard"), lines);
        assertEquals(0L, payloads.getLast().get("coins"));
        assertEquals(1L, values.get(Gifts.UNPRICED).orElseThrow());
        assertTrue(GiftCard.content(values).toString().contains("1 without a price"));
        chat("PARTY TIER! Snow Suit Helmet gift with Alex!");
        game.readLines();
        assertEquals("Party gift · Snow Suit Helmet", lines.getLast());
        assertEquals(5L, values.get(Gifts.REWARDS).orElseThrow());
        assertEquals(1L, values.get(Gifts.REWARDS_RARE).orElseThrow());
        assertEquals(1L, values.get(Gifts.REWARDS_SWEET).orElseThrow());
        assertEquals(2L, values.get(Gifts.REWARDS_SANTA).orElseThrow());
        assertEquals(5000L, values.get(Gifts.COINS).orElseThrow());
        assertEquals(2700L, values.get(Gifts.ITEM_VALUE).orElseThrow());
        assertEquals(7700L, values.get(Gifts.NET).orElseThrow());
        assertEquals(500L, values.get(Gifts.XP).orElseThrow());
        assertEquals(1L, values.get(Gifts.NORTH_STARS).orElseThrow());
        assertEquals("Snow Suit Helmet", values.get(Gifts.LAST_REWARD).orElseThrow());
        assertEquals("party", values.get(Gifts.LAST_RARITY).orElseThrow());
        assertEquals(List.of("sound LEVEL_UP"), game.alerts(), "the helmet is new in the collection log");
    }

    @Test
    void useAndRefundOnlyOnce() {
        hold("WHITE_GIFT");
        assertEquals(Element.EMPTY, GiftCard.content(values));
        now = now.plusSeconds(45);
        lose("WHITE_GIFT");
        assertEquals(List.of("gifts.used"), events);
        assertEquals(Map.of("type", "white", "session", 1L, "total", 1L), payloads.getFirst());
        assertEquals(-300L, values.get(Gifts.NET).orElseThrow());
        hold("PARTY_GIFT");
        lose("PARTY_GIFT");
        assertTrue(GiftCard.content(values).toString().contains("1 Party"));
        chat("oBlazin disconnected, gift refunded!");
        game.kernel().events().post(new ItemGained("PARTY_GIFT", "PARTY_GIFT", "Party Gift", 1));
        assertEquals(1L, values.get(Gifts.USED_TOTAL).orElseThrow());
        assertEquals(0L, values.get(Gifts.USED_PARTY).orElseThrow());
        assertEquals(300L, values.get(Gifts.COST).orElseThrow());
        chat("This gift is for oBlazin, sorry!");
        assertEquals(0L, values.get(Gifts.NET_TOTAL).orElseThrow());
        assertEquals(Element.EMPTY, GiftCard.content(values));
    }

    @Test
    void npcAndVisibility() {
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "winter", null));
        game.prices().valuation(Valuation.NPC);
        game.kernel().settings().set(Gifts.HELD_ONLY, true);
        chat("SWEET! Snow Suit Helmet gift with Alex!");
        assertEquals(Element.EMPTY, GiftCard.content(values));
        hold("WHITE_GIFT");
        lose("WHITE_GIFT");
        assertEquals(55L, values.get(Gifts.NET).orElseThrow());
        assertNotEquals(Element.EMPTY, GiftCard.content(values));
        hand.clear();
        assertEquals(Element.EMPTY, GiftCard.content(values));
        game.kernel().settings().set(Gifts.HELD_ONLY, false);
        assertNotEquals(Element.EMPTY, GiftCard.content(values));
        now = now.plusSeconds(180);
        game.ticks(20);
        assertEquals(Element.EMPTY, GiftCard.content(values));
    }

    @Test
    void liveCrossingOnly() {
        game.kernel().settings().set(Gifts.GOAL, 124L);
        sync("123");
        assertEquals(123L, values.get(Gifts.UNIQUE).orElseThrow());
        chat("+1 Unique Gift given! To [VIP] oBlazin!");
        chat("+1 Unique Gift given! To Alex!");
        assertEquals(List.of("gifts.unique", "gifts.goal", "gifts.unique"), events);
        assertEquals(Map.of("count", 124L, "player", "oBlazin", "left", 0L), payloads.getFirst());
        assertEquals(List.of("Goal reached · gifts for 124 players"), lines);
        assertEquals(125L, values.get(Gifts.UNIQUE).orElseThrow());
        assertEquals(0L, values.get(Gifts.UNIQUE_LEFT).orElseThrow());
    }

    @Test
    void silentSyncAndReload() {
        sync("1,234");
        chat("You are playing on profile: Banana");
        identify(2);
        assertEquals(0L, values.get(Gifts.UNIQUE).orElseThrow());
        chat("You are playing on profile: Apple");
        identify(1);
        assertEquals(1234L, values.get(Gifts.UNIQUE).orElseThrow());
        assertTrue(lines.isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    void pendingProfileAndTrackerReset() {
        chat("You are playing on profile: Banana");
        hold("WHITE_GIFT");
        lose("WHITE_GIFT");
        chat("RARE! +5,000 Coins gift with Alex!");
        assertTrue(values.get(Gifts.NET_TOTAL).isEmpty());
        identify(2);
        assertEquals(4700L, values.get(Gifts.NET_TOTAL).orElseThrow());
        game.services().trackers().tracker(Id.of("everyday.gifts")).resetSession();
        game.ticks(20);
        assertEquals(0L, values.get(Gifts.NET).orElseThrow());
        assertTrue(values.get(Gifts.LAST_REWARD).isEmpty());
        assertEquals(1L, values.get(Gifts.USED_TOTAL).orElseThrow());
        chat("COMMON! +500 Combat XP gift with Alex!");
        chat("You are playing on profile: Apple");
        assertEquals(0L, values.get(Gifts.XP).orElseThrow());
        identify(1);
        assertEquals(0L, values.get(Gifts.NET_TOTAL).orElseThrow());
        chat("You are playing on profile: Banana");
        identify(2);
        assertEquals(4700L, values.get(Gifts.NET_TOTAL).orElseThrow());
    }

    private void connect(int profile) {
        hand.clear();
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        chat("You are playing on profile: " + (profile == 1 ? "Apple" : "Pear"));
        identify(profile);
    }

    @Test
    void sessionSurvivesALobbyHopButNotAProfileSwitch() {
        hold("WHITE_GIFT");
        lose("WHITE_GIFT");
        chat("RARE! +5,000 Coins gift with [MVP+] kizzazz!");
        connect(1);
        assertEquals(1L, values.get(Gifts.USED).orElseThrow());
        assertEquals(4700L, values.get(Gifts.NET).orElseThrow());
        hold("WHITE_GIFT");
        lose("WHITE_GIFT");
        assertEquals(2L, values.get(Gifts.USED).orElseThrow());
        assertEquals(2L, values.get(Gifts.USED_TOTAL).orElseThrow());
        assertEquals(4400L, values.get(Gifts.NET_TOTAL).orElseThrow());
        connect(2);
        assertEquals(0L, values.get(Gifts.USED).orElseThrow());
        assertEquals(0L, values.get(Gifts.USED_TOTAL).orElseThrow());
    }
}
