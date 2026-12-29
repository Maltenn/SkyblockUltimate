package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Now line over the real features that feed it. */
class NowTest {
    private static final String PROFILE = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    @TempDir Path folder;
    /** Twenty minutes past the hour: no event is near. */
    private Instant now = Instant.parse("2026-12-14T16:20:00Z");
    private ReplayHarness game;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", PROFILE);
        seconds(1);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            now = now.plusSeconds(1);
            game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1), Map.of(), null); // applies the layout
            game.ticks(20);
        }
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void command(String line) {
        var reply = game.services().modCommands().run(line);
        assertTrue(reply.done(), reply.text());
    }

    private <T> void set(Setting<T> setting, T value) {
        game.kernel().settings().set(setting, value);
    }

    private void items(int count) {
        var item = GriffinJudgeTest.item("COBBLESTONE", "");
        Map<Integer, SkyblockItem> slots = new HashMap<>();
        for (int i = 0; i < count; i++) slots.put(i, item);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private void slayer(boolean fight) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(fight ? "Slay the boss!" : "Boss slain!"))));
    }

    private void potion(String name, String time) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Active Effects"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(1, "minecraft:potion", null, 1, GameText.of(name),
                List.of(GameText.of("Remaining: " + time))))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void bid(String ends) {
        chat("Bid of 1,000,000 coins placed for Hyperion!");
        game.accept(new Facts.MenuOpened(1, GameText.of("Your Bids"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(13, "minecraft:iron_sword", "HYPERION", 1, GameText.of("Hyperion"),
                List.of(GameText.of("Top bid: 1,000,000 coins"), GameText.of("Your bid: 1,000,000 coins"), GameText.of("Ends in: " + ends))))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void outbid() {
        chat("[Auction] [MVP++] Alex outbid you by 100,000 coins for Hyperion CLICK");
    }

    private void add(String card) {
        Id id = Id.of(card);
        game.hud().layout().put(null, id, game.hud().defaultLayout(id).withHidden(false));
    }

    /** Everything the card holds, the shown line first: "label = value". */
    private String all() {
        return game.session().values().get(Now.VIEW).map(view -> String.join(" | ",
                view.rows().stream().map(r -> r.label() + " = " + r.value()).toList())).orElse("");
    }

    private String line() {
        return all().split(" \\| ")[0];
    }

    @Test
    void emptyUntilSomethingNeedsThePlayer() {
        seconds(5);
        assertEquals("", all());
        assertEquals(Element.EMPTY, Now.content(game.session().values()));
        assertTrue(game.hud().switchedOn(Id.of("everyday.now")));
        assertFalse(game.hud().switchedOn(Id.of("everyday.full_inventory")));
        assertFalse(game.hud().switchedOn(Id.of("everyday.reminders")));
    }

    @Test
    void aFullInventoryStandsUntilThereIsRoomAndIsOnlySaidOnceInAFight() {
        items(36);
        seconds(120);
        assertEquals("Inventory = full", all());
        slayer(true);
        seconds(5);
        assertEquals("Inventory = full", all());
        seconds(20);
        assertEquals("", all(), "nobody empties a bag in a fight");
        slayer(false);
        seconds(1);
        assertEquals("Inventory = full", all());
        items(35);
        seconds(1);
        assertEquals("", all());
        set(FullInventory.SKIP_ISLANDS, "hub");
        items(36);
        seconds(1);
        assertEquals("", all());
    }

    @Test
    void anOutbidIsReadOnceAndComesBackForTheLastFiveMinutes() {
        bid("10m 0s");
        outbid();
        seconds(1);
        assertEquals("Outbid · Hyperion = 1.1M coins", all());
        seconds(21);
        assertEquals("", all());
        seconds(290);
        assertEquals("Outbid · Hyperion = 4m left", all());
        seconds(300);
        assertEquals("", all(), "over");
    }

    @Test
    void biddingAgainTakesTheLineAway() {
        bid("4m 0s");
        outbid();
        seconds(1);
        assertEquals("Outbid · Hyperion = 3m left", all());
        chat("Bid of 1,300,000 coins placed for Hyperion!");
        seconds(1);
        assertEquals("", all());
    }

    @Test
    void remindersAndTimers() {
        command("remind 1m Check the Forge");
        command("timer 2m");
        seconds(59);
        assertEquals("", all());
        seconds(2);
        assertEquals("Check the Forge = now", all());
        seconds(21);
        assertEquals("", all());
        seconds(20);
        assertEquals("Timer B = 18s left", all(), "in its last quarter");
        seconds(18);
        assertEquals("Timer B = done", all());
        seconds(21);
        assertEquals("", all());
    }

    @Test
    void aShortRepeatingTimerIsNotUpAllTheTime() {
        set(Timers.B_REPEAT, true);
        command("timer 40s");
        seconds(20);
        assertEquals("", all());
        seconds(12);
        assertEquals("Timer B = 8s left", all());
        seconds(12);
        assertEquals("", all());
    }

    @Test
    void aPartyMemberWhoLostTheConnection() {
        chat("[MVP+] Sam joined the party.");
        chat("[MVP+] Sam has disconnected, they have 5 minutes to rejoin before they are removed from the party.");
        seconds(1);
        assertEquals("Sam = offline", all());
        chat("[MVP+] Sam has rejoined.");
        seconds(1);
        assertEquals("", all());
    }

    @Test
    void aPotionInItsLastFiveMinutesWaitsForTheEndOfAFight() {
        potion("God Potion", "6m 0s");
        seconds(1);
        assertEquals("", all());
        seconds(90);
        assertEquals("God Potion = 4m left", all());
        slayer(true);
        command("remind 1s Forge");
        seconds(2);
        assertEquals("Forge = now", all());
        slayer(false);
        seconds(1);
        assertEquals("Forge = now | God Potion = 4m left", all());
    }

    @Test
    void onlyEventsThePlayerChose() {
        now = Instant.parse("2026-12-14T16:51:30Z");
        seconds(1);
        assertEquals("", all());
        set(EventTimers.REMIND_DARK_AUCTION, true);
        seconds(1);
        assertEquals("Dark Auction = in 3m", all());
        slayer(true);
        seconds(1);
        assertEquals("", all());
        slayer(false);
        seconds(180);
        assertEquals("Dark Auction = in 28s", all());
        seconds(30);
        assertEquals("", all());
    }

    @Test
    void stonksOnlyWithoutABidAndWithItsReminderOn() {
        var values = game.session().values();
        // Its card, of another module, is off until the player adds it.
        game.hud().add(HudWidget.builder("items.stonks").hiddenByDefault().content(v -> Element.EMPTY).build());
        try (var left = values.publish(ValueKey.of("items.stonks_seconds", Long.class))) {
            left.set(301L);
            seconds(1);
            assertEquals("", all());
            left.set(245L);
            seconds(1);
            assertEquals("Stonks · no bid yet = 4m left", all());
            set(Setting.wholeNumber("items.stonks.remind_minutes", 5, 0, 30), 0L);
            seconds(1);
            assertEquals("", all());
            set(Setting.wholeNumber("items.stonks.remind_minutes", 5, 0, 30), 5L);
            try (var bid = values.publish(ValueKey.of("items.stonks_bid", Long.class))) {
                bid.set(100L);
                seconds(1);
                assertEquals("", all());
            }
        }
    }

    @Test
    void oneLineAndThreeMoreWithTheDetailsKey() {
        items(36);
        bid("4m 0s");
        outbid();
        command("remind 1s Forge");
        command("remind 1s Minions");
        potion("God Potion", "2m 0s");
        seconds(2);
        assertEquals("Outbid · Hyperion = 3m left | Inventory = full | Forge = now | Minions = now", all());
        String closed = Now.content(game.session().values()).toString();
        assertTrue(closed.contains("Hyperion") && !closed.contains("Inventory"), closed);
        var held = new ValueReader() {
            @Override public <T> Optional<T> get(ValueKey<T> key) {
                return key.equals(HudWidget.EXPANDED) ? Optional.of(key.type().cast(true)) : game.session().values().get(key);
            }

            @Override public Optional<Object> get(Id id) {
                return game.session().values().get(id);
            }
        };
        String open = Now.content(held).toString();
        assertTrue(open.contains("Hyperion") && open.contains("Inventory") && open.contains("Minions"), open);
        assertFalse(open.contains("God Potion"), open);
    }

    @Test
    void everyRankHasItsSwitch() {
        items(36);
        command("remind 1s Forge");
        now = Instant.parse("2026-12-14T16:52:30Z"); // before the party: a member is offline for five minutes only
        chat("[MVP+] Sam joined the party.");
        chat("[MVP+] Sam has disconnected, they have 5 minutes to rejoin before they are removed from the party.");
        potion("God Potion", "4m 0s");
        set(EventTimers.REMIND_DARK_AUCTION, true);
        seconds(1);
        assertEquals("Inventory = full", line());
        set(Now.LOSING, false);
        seconds(1);
        assertTrue(line().startsWith("Forge = "), all());
        set(Now.YOURS, false);
        seconds(1);
        assertEquals("Sam = offline", line());
        set(Now.PARTY, false);
        seconds(1);
        assertEquals("God Potion = 3m left", line());
        set(Now.EFFECTS, false);
        seconds(1);
        assertEquals("Dark Auction = in 2m", line());
        set(Now.EVENTS, false);
        seconds(1);
        assertEquals("", all());
    }

    @Test
    void silentAboutWhatACardOfThePlayersChoiceShows() {
        items(36);
        command("remind 1s Forge");
        seconds(2);
        assertEquals("Inventory = full | Forge = now", all());
        add("everyday.full_inventory");
        seconds(1);
        assertEquals("Forge = now", all());
        add("everyday.reminders");
        seconds(1);
        assertEquals("", all());
    }

    @Test
    void aFeatureThatIsOffIsNotHeard() {
        items(36);
        command("remind 1s Forge");
        seconds(2);
        set(Setting.toggle("everyday.full_inventory.enabled", true), false);
        game.kernel().features().refresh();
        seconds(1);
        assertEquals("Forge = now", all());
    }

    @Test
    void aWarpNeitherLosesNorRepeatsTheNews() {
        outbid();
        seconds(6);
        assertEquals("Outbid · Hyperion = now", all());
        game.warp("mini2", "garden", "Apple", PROFILE);
        seconds(2);
        assertEquals("Outbid · Hyperion = now", all(), "ten seconds are left to read it");
        seconds(20);
        assertEquals("", all());
        game.warp("mini3", "hub", "Apple", PROFILE);
        seconds(5);
        assertEquals("", all());
        outbid();
        seconds(1);
        assertEquals("Outbid · Hyperion = now", all(), "somebody bid again");
    }
}
