package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.value.Values;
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

class ChatCompactTest {
    private static final String BORDER = "▬".repeat(64);
    private static final String TITLE = "BESTIARY";
    private static final String BUFF = "BUFF! You have gained Agility IV! Press TAB or type /effects to view your active effects!";
    private final List<Map<String, Object>> events = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay(folder, "everyday.chat_compact");
    }

    private void replay(Path folder, String... ids) {
        var order = List.of(ids);
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> order.contains(f.id().value()))
                        .sorted(java.util.Comparator.comparingInt(f -> order.indexOf(f.id().value())))
                        .toList())).toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(ChatCompact.TIER, events::add);
    }

    @AfterEach
    void noErrors() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private Decision decide(String text) {
        return game.services().chatFilter().decide(text);
    }

    private void raw(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void open() {
        assertTrue(decide(TITLE).hide());
        assertTrue(decide("  Zombie").hide());
    }

    @Test
    void potionSettings() {
        var result = decide(BUFF);
        assertEquals("Potion Agility IV", result.replacement().orElseThrow());
        assertEquals(BUFF + "\nOpen /effects for exact times", result.hover().orElseThrow());
        String splash = "BUFF! You were splashed by [MVP+] Alex with Poisoned Candy I!";
        assertEquals("Potion Poisoned Candy I by Alex", decide(splash).replacement().orElseThrow());
        settings.set(ChatCompact.POTION_BY, false);
        settings.set(ChatCompact.HOVER, false);
        assertEquals("Potion Poisoned Candy I", decide(splash).replacement().orElseThrow());
        assertTrue(decide(splash).hover().isEmpty());
        settings.set(ChatCompact.POTIONS, false);
        assertTrue(decide(BUFF).keeps());
    }

    @Test
    void entireBlockIncludingRewardsAfterMilestone() {
        assertTrue(decide(BORDER).keeps());
        open();
        for (String line : List.of("", "  Rewards: XP", "  Milestone 13➡14", "  Extra")) assertTrue(decide(line).hide());
        var result = decide(BORDER);
        assertEquals("Bestiary Zombie · Milestone 13➡14", result.replacement().orElseThrow());
        assertEquals("BESTIARY\nZombie\n\nRewards: XP\nMilestone 13➡14\nExtra\nOpen /bestiary for details",
                result.hover().orElseThrow());
        raw(BORDER);
        raw(TITLE);
        raw(BORDER);
        game.ticks(20);
        var values = game.kernel().services().get(Values.class);
        assertEquals(1L, values.get(ChatCompact.COMPACTED).orElseThrow());
        assertEquals("bestiary", values.get(ChatCompact.LAST_KIND).orElseThrow());
        assertEquals(List.of(Map.of("line", "Zombie", "from", 13, "to", 14, "closed_by", "border")), events);
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void delayedOwnBorderDoesNotCloseNextBlock() {
        open();
        assertEquals("Bestiary Zombie", decide(BORDER).replacement().orElseThrow());
        open();
        raw(TITLE);
        raw(BORDER);
        raw(TITLE);
        assertTrue(game.alerts().isEmpty());
        assertEquals("Bestiary Zombie", decide(BORDER).replacement().orElseThrow());
        raw(BORDER);
        assertEquals(2, events.size());
    }

    @Test
    void hoverSwitchAndLastKindApplyToAllKinds() {
        settings.set(ChatCompact.HOVER, false);
        settings.set(ChatCompact.COINS, true);
        open();
        assertTrue(decide(BORDER).hover().isEmpty());
        assertTrue(decide(BUFF).hover().isEmpty());
        assertTrue(decide("ALLOWANCE! You earned 50,000 coins!").hover().isEmpty());
        game.ticks(20);
        var values = game.kernel().services().get(Values.class);
        assertEquals(3L, values.get(ChatCompact.COMPACTED).orElseThrow());
        assertEquals("coins", values.get(ChatCompact.LAST_KIND).orElseThrow());
    }

    @Test
    void sixteenthLineIsFree() {
        open();
        for (int i = 1; i < 15; i++) assertTrue(decide(" reward " + i).hide());
        assertTrue(decide("next").keeps());
        assertTrue(decide(BORDER).keeps());
        assertEquals(List.of("chat [SBU] Bestiary Zombie"), game.alerts());
        assertEquals(List.of(Map.of("line", "Zombie", "from", -1, "to", -1, "closed_by", "limit")), events);
    }

    @Test
    void timeoutRestoresSummaryOrLoneTitle() {
        open();
        now = now.plusSeconds(2);
        game.ticks(40);
        assertEquals("timeout", events.getFirst().get("closed_by"));
        assertTrue(decide("   BESTIARY").hide());
        now = now.plusSeconds(2);
        game.ticks(40);
        assertEquals(List.of("chat [SBU] Bestiary Zombie", "chat [SBU] BESTIARY"), game.alerts());
        assertEquals(1, events.size());
    }

    @Test
    void hiddenSeparatorsDispatchedLate(@TempDir Path folder) {
        replay(folder, "everyday.chat_filter", "everyday.chat_compact");
        settings.set(ChatFilters.BLANK_LINES_ON, true);
        assertTrue(decide(BORDER).hide());
        open();
        assertTrue(decide(BORDER).hide());
        raw(BORDER);
        assertTrue(events.isEmpty());
        raw(TITLE);
        raw("  Zombie");
        raw(BORDER);
        raw(BORDER);
        assertEquals(List.of("chat [SBU] Bestiary Zombie"), game.alerts());
        assertEquals("other_filter", events.getFirst().get("closed_by"));
        assertEquals(1, events.size());
    }

    @Test
    void playerInterruptsAndUnrelatedLinesPassThrough() {
        for (String line : List.of("Alex: hello", "[MVP+] Alex: hello", "Party > Alex: hi")) {
            open();
            assertTrue(decide(line).keeps());
        }
        assertEquals(3, game.alerts().size());
        assertTrue(decide("It's a Double Hook! Woot woot!").keeps());
        assertTrue(decide("Warping...").keeps());
    }

    @Test
    void contextAndSwitchesFlushOnce() {
        open();
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        assertEquals(1, game.alerts().size());
        open();
        settings.set(ChatCompact.BESTIARY, false);
        assertTrue(decide(TITLE).keeps());
        assertEquals(2, game.alerts().size());
        settings.set(ChatCompact.BESTIARY, true);
        open();
        settings.set(ChatCompact.ENABLED, false);
        game.ticks(2);
        assertEquals(3, game.alerts().size());
        assertTrue(decide(BUFF).keeps());
    }

    @Test
    void coinsOptInOnly() {
        String sale = "You sold Cicada Symphony Vinyl x1 for 650,000 Coins!";
        assertTrue(decide(sale).keeps());
        settings.set(ChatCompact.COINS, true);
        var result = decide(sale);
        assertEquals("You sold Cicada Symphony Vinyl x1 for 650k Coins!", result.replacement().orElseThrow());
        assertEquals(sale, result.hover().orElseThrow());
        assertTrue(decide("Alex: " + sale).keeps());
        assertTrue(decide("You have withdrawn 10.5k coins! You now have 991.1M coins in your account!").keeps());
    }
}
