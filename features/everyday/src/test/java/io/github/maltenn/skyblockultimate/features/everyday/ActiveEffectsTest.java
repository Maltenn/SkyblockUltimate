package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ActiveEffectsTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        island("hub");
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("effects.")) events.add(id.value());
        });
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void island(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private SlotItem item(int slot, String name, String time) {
        return new SlotItem(slot, "minecraft:potion", null, 1, GameText.of(name),
                List.of(GameText.of("Remaining: " + time)));
    }

    /** Live recording 2026-12-14: the footer says the God Potion in words, and the effects after a hint line. */
    @Test
    void godPotionAndEffectsFromTheRealFooter() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.of("\nActive Effects\nYou have a God Potion active! 4 days\n"
                + "You have 1 non-god effects.\nUse \"/effects\" to see them!\nCelestial Mason Jar I 8h\n\nCookie Buff\n"
                + "12 days, 10 hours\n\nUpgrades\nEnder Chest Pages IV 5 Days\n\nRanks, Boosters & MORE! STORE.HYPIXEL.NET"),
                List.of(GameText.of("Info"))));
        advance(1);
        assertEquals(345600L, values.get(ActiveEffects.GOD_SECONDS).orElseThrow(), 2);
        assertEquals("Celestial Mason Jar", values.get(ActiveEffects.NEXT_NAME).orElseThrow());
        assertNotEquals("god_off", values.get(ActiveEffects.STATE).orElseThrow());
    }

    @Test
    void tabThenExactMenuAndJump() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.of("You have 1 non-god effect."),
                List.of(GameText.of("Info"), GameText.of("Active Effects:"), GameText.of(" God Potion: 4d"),
                        GameText.of(" Pest Repellent 12:34"))));
        advance(1);
        assertEquals(1L, values.get(ActiveEffects.COUNT).orElseThrow());
        assertEquals(753L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        assertEquals(Element.EMPTY, ActiveEffects.content(values));
        game.accept(new Facts.MenuOpened(1, GameText.of("Active Effects"), 54));
        game.accept(new Facts.MenuContents(1, List.of(item(1, "God Potion", "4d 3h"),
                item(2, "Pest Repellent", "1m 10s"))));
        assertEquals(70L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        advance(50);
        advance(1);
        assertEquals("expiring", values.get(ActiveEffects.STATE).orElseThrow());
        assertEquals(List.of("effects.expiring"), events);
        assertEquals(List.of("title Pest Repellent · 20s left", "sound BELL"), game.alerts());
        assertNotEquals(Element.EMPTY, ActiveEffects.content(values));
        advance(19);
        assertEquals(List.of("effects.expiring", "effects.ended"), events);
    }

    @Test
    void quietSwitchesAndGodEnd() {
        game.kernel().settings().set(ActiveEffects.TITLE, false);
        game.kernel().settings().set(ActiveEffects.SOUND, false);
        chat("GULP! God Potion grants you powers for 30s!");
        advance(30);
        assertEquals(List.of("effects.expiring", "effects.ended", "effects.god_ended"), events);
        assertTrue(game.alerts().isEmpty());
        assertEquals("god_off", values.get(ActiveEffects.STATE).orElseThrow());
    }

    @Test
    void explicitExpiryAndClear() {
        chat("God Potion grants you powers for 2d!");
        chat("You drank an Agility Potion for 3m!");
        chat("Your Agility effect has expired!");
        chat("You cleared all of your active effects!");
        assertEquals(List.of("effects.ended", "effects.ended", "effects.god_ended"), events);
        assertEquals(List.of("title God Potion ended", "sound BELL"), game.alerts());
    }

    @Test
    void profileAndIncompleteFooter() {
        chat("God Potion grants you powers for 2d!");
        profile("Pear", 2);
        assertTrue(values.get(ActiveEffects.GOD_SECONDS).isEmpty());
        advance(90);
        profile("Apple", 1);
        assertEquals(172710L, values.get(ActiveEffects.GOD_SECONDS).orElseThrow());
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.of("You have 2 non-god effects."),
                List.of(GameText.of("Info"))));
        advance(1);
        assertEquals("incomplete", values.get(ActiveEffects.STATE).orElseThrow());
        assertNotEquals(Element.EMPTY, ActiveEffects.content(values));
    }

    /** Live 2026-12-17: the card said "God Potion Off" under a footer that says four days are left. */
    @Test
    void aGodPotionInTheFooterIsNotOff() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.of("\nActive Effects\nYou have a God Potion active! 4 days\n"
                + "You have 1 non-god effects.\nUse \"/effects\" to see them!\nCelestial Mason Jar I 7h\n\nCookie Buff\n"
                + "9 days, 4 hours"), List.of(GameText.of("Info"))));
        advance(1);
        assertEquals(345600L, values.get(ActiveEffects.GOD_SECONDS).orElseThrow());
        assertEquals("ok", values.get(ActiveEffects.STATE).orElseThrow());
        assertEquals(Element.EMPTY, ActiveEffects.content(values), "days left and nothing ends soon: quiet");
    }

    @Test
    void changeOfSidebarServerWithdrawsOldTimers() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"))));
        chat("God Potion grants you powers for 2d!");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m2B"))));
        assertTrue(values.get(ActiveEffects.GOD_SECONDS).isEmpty());
        assertEquals("idle", values.get(ActiveEffects.STATE).orElseThrow());
    }

    @Test
    void hiddenMixinWarnsIndependentlyAndOnlyOnce() {
        chat("God Potion grants you powers for 2d!");
        chat("BUFF! You have gained Hot Chocolate for 75s! Press TAB or type /effects to view your active effects!");
        advance(20);
        assertEquals(Element.EMPTY, ActiveEffects.content(values));
        assertEquals(List.of("title Hot Chocolate · 55s left", "sound BELL"), game.alerts());
        game.kernel().settings().set(ActiveEffects.SHOW_MIXINS, true);
        advance(1);
        assertNotEquals(Element.EMPTY, ActiveEffects.content(values));
        assertEquals(2, game.alerts().size());
    }

    @Test
    void repellentFromTheGardenPestsWidgetOnly() {
        island("garden");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Pests:"), GameText.of(" Alive: 2"), GameText.of(" Cooldown: 1m 30s"),
                GameText.of(" Repellent: MAX (58m)"))));
        advance(1);
        assertEquals(3479L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
    }

    @Test
    void mixinExtensionMessageStartsAHiddenMixinTimer() {
        chat("God Potion grants you powers for 2d!");
        chat("SCHLURP! The effects of the Hot Chocolate Mixin have been extended by 75s! They will pause if your God Potion expires.");
        advance(20);
        assertEquals(List.of("title Hot Chocolate Mixin · 55s left", "sound BELL"), game.alerts());
    }

    @Test
    void suppressedIslands() {
        chat("God Potion grants you powers for 70s!");
        for (String island : List.of("rift", "dungeon")) {
            island(island);
            chat("You drank a Spelunker Potion for 15s!");
            advance(50);
            assertEquals(Element.EMPTY, ActiveEffects.content(values));
            assertTrue(game.alerts().isEmpty());
            assertTrue(events.isEmpty());
        }
        island("hub");
        advance(1);
        assertTrue(game.alerts().isEmpty());
    }

    private static final String CONSUMED =
            "You consumed a Moby-Duck: Collector's Edition and gained +30☯ Fishing Wisdom for 60m!";

    @Test
    void duckCountdownCorrectsWithoutRepeating() {
        chat(CONSUMED);
        assertEquals("Moby-Duck", values.get(ActiveEffects.NEXT_NAME).orElseThrow());
        assertEquals(3600L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        advance(3540);
        assertEquals(List.of("effects.expiring"), events);
        chat("Moby-Duck expires in 60s");
        chat("Moby-Duck expires in 10s");
        assertEquals(10L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        chat("Moby-Duck has expired!");
        assertEquals(List.of("effects.expiring", "effects.ended"), events);
        assertEquals(List.of("title Moby-Duck · 1m left", "sound BELL"), game.alerts());
        assertEquals("", values.get(ActiveEffects.NEXT_NAME).orElseThrow());
    }

    @Test
    void duckWaitsForServer() {
        chat(CONSUMED);
        advance(3600);
        assertEquals("expiring", values.get(ActiveEffects.STATE).orElseThrow());
        assertEquals(1L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        assertTrue(ActiveEffects.content(values).toString().contains("soon"));
        assertTrue(events.isEmpty());
        advance(300);
        assertEquals(List.of("effects.ended"), events);
    }

    @Test
    void duckCountdownWithoutDrink() {
        chat("Moby-Duck expires in 10s");
        assertEquals(10L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        assertEquals(List.of("effects.expiring"), events);
        assertEquals(List.of("title Moby-Duck · 10s left", "sound BELL"), game.alerts());
    }

    private void salts(String... rows) {
        var lines = new ArrayList<>(List.of(GameText.of("Info"), GameText.of("Salts:")));
        for (String row : rows) lines.add(GameText.of(" " + row));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines));
    }

    @Test
    void saltListAndFallback() {
        var ends = new ArrayList<Object>();
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("effects.ended")) ends.add(fields.get("name"));
        });
        salts("Lushlilac Bonbon: 12h", "Oceandy: 45m");
        String rows = ActiveEffects.content(values).toString();
        assertTrue(rows.contains("Oceandy") && rows.contains("Lushlilac Bonbon"), rows);
        salts("Oceandy: 44m");
        assertEquals(List.of("Lushlilac Bonbon"), ends);
        advance(43 * 60);
        chat("SALT: Your Oceandy has expired!");
        assertEquals(List.of("title Oceandy · 1m left", "sound BELL"), game.alerts());
        chat("SALT: Your Candycomb has expired!");
        game.kernel().settings().set(ActiveEffects.WARN_OTHER, false);
        chat("SALT: Your Brine Tonic has expired!");
        assertEquals(List.of("Lushlilac Bonbon", "Oceandy", "Candycomb", "Brine Tonic"), ends);
        assertEquals(List.of("title Oceandy · 1m left", "sound BELL", "title Candycomb expired", "sound BELL"),
                game.alerts());
    }

    @Test
    void quietInRift() {
        island("rift");
        chat(CONSUMED);
        chat("Moby-Duck expires in 10s");
        chat("Moby-Duck has expired!");
        salts("Oceandy: 45m");
        chat("SALT: Your Candycomb has expired!");
        island("hub");
        assertTrue(values.get(ActiveEffects.NEXT_NAME).isEmpty());
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    private void footer(String text) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.of(text), List.of(GameText.of("Info"))));
    }

    /** The tab list and the menus can be read before the chat names the profile. */
    @Test
    void savedTimersSurviveATabReadBeforeTheProfileId() {
        chat("God Potion grants you powers for 2d!");
        chat("You drank an Agility Potion for 30m!");
        advance(60);
        game.services().flush();
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        footer("You have 1 non-god effect.");
        advance(1);
        chat("You drank a Dodge Potion for 10m!");
        profile("Apple", 1);
        advance(1);
        assertEquals(2L, values.get(ActiveEffects.COUNT).orElseThrow());
        assertEquals(172800L - 62, values.get(ActiveEffects.GOD_SECONDS).orElseThrow());
        String saved = game.services().trackers().tracker(Id.of("everyday.effects")).label("timers").orElse("");
        assertTrue(saved.contains("God Potion") && saved.contains("Agility") && saved.contains("Dodge"), saved);
    }

    @Test
    void anEffectAnnouncedBeforeAWarpIsNotAnnouncedAgain() {
        pests("50s");
        advance(1);
        assertEquals(List.of("effects.expiring"), events);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        pests("40s");
        advance(1);
        profile("Apple", 1);
        advance(1);
        assertEquals(List.of("effects.expiring"), events);
    }

    private void pests(String left) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Active Effects:"), GameText.of(" Pest Repellent " + left))));
    }

    @Test
    void theOwnersRepellentIsNotYoursOnAVisit() {
        island("garden");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Pests:"), GameText.of(" Alive: 2"), GameText.of(" Repellent: MAX (58m)"))));
        advance(1);
        assertTrue(values.get(ActiveEffects.NEXT_SECONDS).isEmpty());
    }

    @Test
    void refinedJyrreRunsAnHourAcrossWarpsAndMenus() {
        chat("You consumed a Refined Bottle of Jyrre and gained +300\uE003 Intelligence for 60m!");
        assertEquals("Refined Jyrre", values.get(ActiveEffects.NEXT_NAME).orElseThrow());
        assertEquals(3600L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        advance(600);
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(3000L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        // Whether /effects lists it is not known: a list without it must not end it, another name must not double it.
        game.accept(new Facts.MenuOpened(1, GameText.of("Active Effects"), 54));
        game.accept(new Facts.MenuContents(1, List.of(item(1, "Speed Potion", "2h"))));
        assertEquals(1L, values.get(ActiveEffects.COUNT).orElseThrow());
        game.accept(new Facts.MenuOpened(2, GameText.of("Active Effects"), 54));
        game.accept(new Facts.MenuContents(2, List.of(item(1, "Refined Bottle of Jyrre", "49m 10s"))));
        assertEquals(1L, values.get(ActiveEffects.COUNT).orElseThrow());
        assertEquals(2950L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        // Another bottle starts the hour again.
        chat("You consumed a Refined Bottle of Jyrre and gained +300 Intelligence for 60m!");
        assertEquals(3600L, values.get(ActiveEffects.NEXT_SECONDS).orElseThrow());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        advance(3545);
        assertEquals(List.of("effects.expiring"), events);
    }
}
