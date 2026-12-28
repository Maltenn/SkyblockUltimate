package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class PickupLogTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;
    private Settings settings;
    private final List<String> fired = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        replay.prices().name("COAL", "Coal").npc("COAL", 10);
        var services = replay.kernel().services();
        settings = services.get(Settings.class);
        values = services.get(Values.class);
        services.get(Triggers.class).listenAll((id, data) -> {
            if (id.toString().startsWith("pickup.")) {
                fired.add(id.toString());
                fields.add(data);
            }
        });
        now = now.plusSeconds(3);
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void post(Event event) {
        replay.kernel().events().post(event);
    }

    private void sack(String amount) {
        post(new ChatReceived("[Sacks] " + amount + " items. (Last 30s.)",
                List.of(amount + " Coal (Mining Sack)")));
    }

    private void say(String line) {
        replay.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void half() {
        now = now.plusMillis(600);
        replay.ticks(20);
    }

    @Test void coinsFromMobsAreALineOfTheirOwn() {
        settings.set(PickupLog.SESSION, false);
        post(new PurseChanged(1000, 1500));
        post(new PurseChanged(1500, 2500));
        post(new PurseChanged(2500, 500));
        half();
        assertTrue(values.get(PickupLog.PANEL).isEmpty(), "coins do not open the card");
        post(new ItemGained("DIRT", "DIRT", "Dirt", 1));
        half();
        assertTrue(PickupDisplay.content(values).toString().contains("+1.5k"), PickupDisplay.content(values).toString());
        assertEquals(1500, values.get(PickupLog.TOTAL).orElseThrow());
        assertEquals(1, values.get(PickupLog.ITEMS).orElseThrow());
        assertEquals(List.of("pickup.item"), fired, "the dirt");
        now = now.plusSeconds(20);
        post(new PurseChanged(500, 600));
        half();
        assertFalse(PickupDisplay.content(values).toString().contains("+100"));
        replay.accept(new Facts.MenuOpened(1, GameText.of("Shop"), 54));
        post(new PurseChanged(500, 9000));
        half();
        assertEquals(1600, values.get(PickupLog.TOTAL).orElseThrow());
    }

    @Test void valuesTriggersAndCard() {
        settings.set(PickupLog.ALERT_VALUE, 30L);
        settings.set(PickupLog.SESSION, false);
        assertEquals(Element.EMPTY, PickupDisplay.content(values));
        post(new ItemGained("COAL", "COAL", "Coal", 3));
        assertEquals("Coal", values.get(PickupLog.LAST_ITEM).orElseThrow());
        assertEquals("COAL", values.get(PickupLog.LAST_ID).orElseThrow());
        assertEquals(3L, values.get(PickupLog.LAST_COUNT).orElseThrow());
        assertEquals(30, values.get(PickupLog.LAST_VALUE).orElseThrow());
        assertEquals(30, values.get(PickupLog.TOTAL).orElseThrow());
        assertEquals(3, values.get(PickupLog.ITEMS).orElseThrow());
        post(new ItemLost("DIRT", "DIRT", "Dirt", 12));
        assertEquals(List.of("pickup.item", "pickup.valuable", "pickup.lost"), fired);
        assertEquals(Map.of("item_id", "COAL", "item", "Coal", "count", 3L, "value", 30.0,
                "source", "inventory"), fields.getFirst());
        assertEquals(fields.getFirst(), fields.get(1));
        assertEquals(-12L, fields.getLast().get("count"));
        assertEquals(Ui.card(Ui.header("Pickups", Ui.value("30 coins", Tone.SUCCESS)), List.of(
                Ui.itemColumns("DIRT", "Dirt", Ui.value("−12", Tone.DANGER), Ui.value("", Tone.DANGER), Ui.value("")),
                Ui.itemColumns("COAL", "Coal", Ui.value("+3", Tone.SUCCESS), Ui.value("30 coins", Tone.SUCCESS), Ui.value("")))), PickupDisplay.content(values));
        now = now.plusSeconds(8);
        replay.ticks(20);
        assertEquals(0, values.get(PickupLog.WINDOW).orElseThrow());
        assertEquals(Element.EMPTY, PickupDisplay.content(values));
    }

    private void shard(String trigger, String name, long count, String source) {
        replay.services().triggers().fire(io.github.maltenn.skyblockultimate.api.Id.of(trigger),
                Map.of("name", name, "id", "SHARD_" + name.toUpperCase(Locale.ROOT), "count", count, "source", source));
    }

    @Test void shardsForTheHuntingBoxCountOnce() {
        replay.prices().bazaar("SHARD_CINDERBAT", 20, 10);
        shard("foraging.shard_gained", "Cinderbat", 2, "hunt");
        assertEquals("Cinderbat Shard", values.get(PickupLog.LAST_ITEM).orElseThrow());
        assertEquals("hunting_box", fields.getLast().get("source"));
        post(new ItemGained("ATTRIBUTE_SHARD", "ATTRIBUTE_SHARD", "Cinderbat Shard", 2));
        assertEquals(2, values.get(PickupLog.ITEMS).orElseThrow(), "the same catch, seen in the inventory");
        shard("foraging.shard_gained", "Cinderbat", 1, "fusion");
        assertEquals(1, fired.size(), "a fusion is no pickup");
        now = now.plusSeconds(5);
        post(new ItemGained("ATTRIBUTE_SHARD", "ATTRIBUTE_SHARD", "Birries Shard", 3));
        shard("foraging.shard_sent", "Birries", 3, "sent");
        post(new ItemLost("ATTRIBUTE_SHARD", "ATTRIBUTE_SHARD", "Birries Shard", 3));
        assertEquals(5, values.get(PickupLog.ITEMS).orElseThrow(), "sent to the box is not lost");
        assertFalse(fired.contains("pickup.lost"));
        settings.set(PickupLog.SHARDS, false);
        shard("foraging.shard_gained", "Cinderbat", 2, "hunt");
        assertEquals(5, values.get(PickupLog.ITEMS).orElseThrow());
    }

    @Test void aShardToldByTheInventoryFirst() {
        var shards = new ShardPickups();
        assertEquals(3, shards.gained(ShardPickups.Way.BAG, "moss", 3, 0));
        assertEquals(1, shards.gained(ShardPickups.Way.BOX, "moss", 4, 1_000), "one more than the inventory showed");
        assertEquals(2, shards.gained(ShardPickups.Way.BOX, "moss", 2, 1_500), "each is matched once");
        assertEquals(2, shards.gained(ShardPickups.Way.BAG, "moss", 2, 9_000), "later is another one");
        assertEquals(1, shards.lost("moss", 1, 9_000));
    }

    @Test void delayedTransfersAndSettings() {
        post(new InventoryShifted(Map.of("COAL", -4)));
        sack("+4");
        assertTrue(fired.isEmpty());
        post(new ItemGained("COAL", "COAL", "Coal", 5));
        now = now.plusSeconds(25);
        sack("-5");
        assertEquals(0, values.get(PickupLog.TOTAL).orElseThrow());
        assertEquals(0, values.get(PickupLog.ITEMS).orElseThrow());
        settings.set(PickupLog.SACKS, false);
        sack("+8");
        settings.set(PickupLog.REMOVED, false);
        post(new ItemLost("COAL", "COAL", "Coal", 2));
        assertTrue(values.get(PickupLog.PANEL).orElseThrow().rows().isEmpty());
        assertEquals(-20, values.get(PickupLog.TOTAL).orElseThrow());
        assertEquals(List.of("pickup.item"), fired);
        settings.set(PickupLog.SACKS, true);
        sack("+6");
        assertEquals(4L, fields.getLast().get("count"));
        assertEquals("sacks", fields.getLast().get("source"));
        assertEquals(40, values.get(PickupLog.WINDOW).orElseThrow());
    }

    @Test void itemsToLeaveOutByNameOrId() {
        settings.set(PickupLog.IGNORE, "enchanted coal, ICE");
        post(new ItemGained("ENCHANTED_COAL", "ENCHANTED_COAL", "Enchanted Coal", 1));
        post(new ItemGained("ICE", "ICE", "Ice", 1));
        assertTrue(fired.isEmpty());
        post(new ItemGained("COAL", "COAL", "Coal", 1));
        assertEquals(List.of("pickup.item"), fired);
    }

    @Test void sackCompactionReadsAsOneChange() {
        replay.prices().name("OAK_LOG", "Oak Log").npc("OAK_LOG", 2)
                .name("ENCHANTED_OAK_LOG", "Enchanted Oak Log").npc("ENCHANTED_OAK_LOG", 320);
        // #506: the sack fills and compacts inside one update.
        post(new ChatReceived("[Sacks] +2,092 items, -2,080 items. (Last 30s.)", List.of(
                "Added items:\n +2,079 Oak Log (Foraging Sack)\n +13 Enchanted Oak Log (Foraging Sack)",
                "Removed items:\n -2,080 Oak Log (Foraging Sack)")));
        var rows = values.get(PickupLog.PANEL).orElseThrow().rows();
        assertEquals(List.of("Enchanted Oak Log 13"), rows.stream().map(r -> r.name() + " " + r.amount()).toList());
        assertEquals(List.of("pickup.item"), fired);
        assertEquals(13 * 320 - 2, values.get(PickupLog.TOTAL).orElseThrow(), "the log it used still counts");

        // Same item both ways without its enchanted form: one netted row, never two opposite ones.
        post(new ChatReceived("[Sacks] +10 items, -4 items. (Last 30s.)", List.of(
                "Added items:\n +10 Coal (Mining Sack)", "Removed items:\n -4 Coal (Mining Sack)")));
        var coal = values.get(PickupLog.PANEL).orElseThrow().rows().stream()
                .filter(r -> r.id().equals("COAL")).map(PickupBook.Row::amount).toList();
        assertEquals(List.of(6L), coal);
    }

    @Test void travelAndProfile() {
        sack("+2");
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "garden", null));
        sack("+5");
        assertEquals(2, values.get(PickupLog.ITEMS).orElseThrow());
        now = now.plusSeconds(3);
        sack("+4");
        assertEquals(6, values.get(PickupLog.ITEMS).orElseThrow());
        post(new ProfileChanged(Optional.of("Apple"), "Pear"));
        sack("+7");
        replay.ticks(20);
        assertTrue(values.get(PickupLog.PANEL).isEmpty());
        assertTrue(values.get(PickupLog.LAST_ITEM).isEmpty());
        assertTrue(values.get(PickupLog.TOTAL).isEmpty());
    }

    @Test
    void npcValuation() {
        replay.prices().valuation(Valuation.NPC);
        replay.prices().bazaar("COAL", 30, 20).lowestBin("DIRT", 100);
        post(new ItemGained("COAL", "COAL", "Coal", 3));
        assertEquals(30, values.get(PickupLog.TOTAL).orElseThrow());
        assertTrue(PickupDisplay.content(values).toString().contains("NPC"));
        post(new ItemGained("DIRT", "DIRT", "Dirt", 1));
        assertTrue(values.get(PickupLog.LAST_VALUE).isEmpty());
        assertEquals(30, values.get(PickupLog.TOTAL).orElseThrow());
    }

    private void connect(int profile) {
        replay.accept(new Facts.Connection(true));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "mining_3", null));
        replay.accept(new Facts.Chat(GameText.of("You are playing on profile: P" + profile), false));
        replay.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + profile), false));
        now = now.plusSeconds(3);
    }

    @Test void sessionSurvivesAWarpButNotAProfileSwitch() {
        connect(1);
        post(new ItemGained("COAL", "COAL", "Coal", 3));
        connect(1);
        assertEquals(3L, values.get(PickupLog.ITEMS).orElseThrow());
        post(new ItemGained("COAL", "COAL", "Coal", 2));
        assertEquals(5L, values.get(PickupLog.ITEMS).orElseThrow());
        assertEquals(50, values.get(PickupLog.TOTAL).orElseThrow());
        connect(2);
        assertTrue(values.get(PickupLog.ITEMS).isEmpty());
        post(new ItemGained("COAL", "COAL", "Coal", 1));
        assertEquals(1L, values.get(PickupLog.ITEMS).orElseThrow());
    }

    /** Lines are used again, and never for another number, price kind or item. */
    @Test void reusedLinesMatchAFreshCard() {
        var display = new PickupDisplay();
        var coal = new PickupBook.Row("COAL", "Coal", 1_234_567, 30, false, 2);
        var dirt = new PickupBook.Row("DIRT", "Dirt", -1_000, 0, true, 0);
        var more = new PickupBook.Row("COAL", "Coal", 12, 40, false, 2);
        for (var panel : List.of(new PickupDisplay.Panel(List.of(coal, dirt), true, 5, 0, false),
                new PickupDisplay.Panel(List.of(dirt, more), true, 5, 0, false),
                new PickupDisplay.Panel(List.of(dirt, more), true, 5, 0, true),
                new PickupDisplay.Panel(List.of(more), false, 5, 0, true))) {
            var reader = new ValueReader() {
                @Override
                @SuppressWarnings("unchecked")
                public <T> Optional<T> get(ValueKey<T> key) {
                    return key == PickupLog.PANEL ? Optional.of((T) panel) : values.get(key);
                }
            };
            assertEquals(PickupDisplay.content(reader), display.draw(reader));
        }
        for (long n : new long[] {0, 7, -12, 999, 1_000, -1_000, 1_234_567, -98_765_432_100L}) {
            assertEquals(String.format(Locale.US, "%+,d", n).replace('-', '−'), Format.signed(n));
        }
    }
}
