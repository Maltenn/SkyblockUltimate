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

    private static final String ITEMS = "You have 1,000 items stashed away!";
    private static final String TYPES = "(This totals 2 types of items stashed!)";
    private static final String PICKUP = "                >>> CLICK HERE to pick them up! <<<";

    private List<String> fold(String... lines) {
        List<String> result = new ArrayList<>();
        for (String text : lines) {
            game.services().chatFilter().fold(text, (previous, clickable, label) -> {
                if (previous.isEmpty()) {
                    assertEquals("Click here", clickable);
                } else {
                    assertEquals(4, previous.size());
                    assertTrue(previous.getFirst().isBlank());
                    assertEquals("CLICK HERE", clickable);
                    assertTrue(previous.getLast().contains(clickable));
                    assertTrue(text.isBlank());
                }
                result.add(label);
                return true;
            });
        }
        return result;
    }

    @Test
    void stashRequiresTheEntireBlockAndNeverClaimsQuotes() {
        settings.set(ChatCompact.STASH, false);
        assertTrue(fold("", ITEMS, TYPES, PICKUP, "").isEmpty());
        settings.set(ChatCompact.STASH, true);
        assertTrue(fold("Alex: " + ITEMS, TYPES, PICKUP, "").isEmpty());
        assertTrue(fold("", ITEMS, TYPES, "unknown", PICKUP, "").isEmpty());
        assertTrue(fold("", ITEMS, PICKUP, "").isEmpty());
        assertTrue(fold("", ITEMS, TYPES.replace("items", "materials"), PICKUP, "").isEmpty());
        assertTrue(fold("", ITEMS, TYPES, PICKUP, "Alex: hi").isEmpty());
        assertTrue(fold(ITEMS, TYPES, PICKUP, "").isEmpty());
        assertTrue(fold("", ITEMS, TYPES, PICKUP).isEmpty());
        game.services().chatFilter().fold("", (lines, link, label) -> false);
        assertEquals(List.of("Stash · 1000 items · 2 types · Pick up"), fold("", ITEMS, TYPES, PICKUP, ""));
    }

    @Test
    void separateCountsDeltasRepeatsAndMinimum() {
        settings.set(ChatCompact.STASH, true);
        settings.set(ChatFilters.STASH_MIN, 1000L);
        assertEquals(List.of(""), fold("", ITEMS.replace("1,000", "999"), TYPES, PICKUP, ""));
        assertTrue(fold("", ITEMS, TYPES, PICKUP, "").getFirst().contains("(+1)"));
        assertEquals(List.of(""), fold("", ITEMS, TYPES, PICKUP, ""));
        settings.set(ChatFilters.STASH_REPEATS, false);
        assertFalse(fold("", ITEMS, TYPES, PICKUP, "").getFirst().isEmpty());
        settings.set(ChatFilters.STASH_MIN, 0L);
        assertFalse(fold("", ITEMS, TYPES, PICKUP, "").getFirst().isEmpty());
        // Chat filter hides, or nothing does.
        var filter = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("everyday.chat_filter.enabled", true);
        settings.set(ChatFilters.STASH_REPEATS, true);
        assertTrue(fold("", ITEMS, TYPES, PICKUP, "").getFirst().isEmpty());
        settings.set(filter, false);
        assertFalse(fold("", ITEMS, TYPES, PICKUP, "").getFirst().isEmpty());
        settings.set(filter, true);
        assertEquals(List.of("Stash · 1 material · 1 type · Pick up"),
                fold(" ", " You have 1 material stashed away!", "(This totals 1 type of material stashed!)",
                        ">>> CLICK HERE to pick it up! <<<", ""));
        assertTrue(fold("", ITEMS.replace("1,000", "109"), TYPES, PICKUP, "").getFirst().contains("(−891)"));
    }

    @Test
    void warpForgetsBothPartialAndCompletedStashes() {
        settings.set(ChatCompact.STASH, true);
        assertFalse(fold("", ITEMS, TYPES, PICKUP, "").getFirst().isEmpty());
        assertTrue(fold("", ITEMS, TYPES).isEmpty());
        game.warp("mini2", "garden", "Apple", "0123456789abcdef0123456789abcdef");
        assertTrue(fold(PICKUP, "").isEmpty());
        assertFalse(fold("", ITEMS, TYPES, PICKUP, "").getFirst().isEmpty());
    }

    @Test
    void genericOverflowIsIndependent() {
        for (String line : io.github.maltenn.skyblockultimate.api.skyblock.StashPatterns.ADDED.examples()) {
            settings.set(ChatCompact.STASH_ADDED, false);
            assertTrue(fold(line).isEmpty());
            settings.set(ChatCompact.STASH_ADDED, true);
            assertTrue(fold("Alex: " + line).isEmpty());
            assertTrue(fold(line).getFirst().contains(line.contains("materials") ? "material stash" : "item stash"));
        }
    }

    private Decision decide(String text) {
        return game.services().chatFilter().decide(text);
    }

    private void raw(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    @Test void payoutsResetAcrossWarpsAndSettings() {
        for (String[] block : List.of(new String[]{BORDER, "  CHEST LOCKPICKED", "    Mithril Powder x153", BORDER},
                new String[]{"You claimed the Superpairs rewards!", " +Thunderlord V"},
                new String[]{"HOPPITY'S HUNT You found Arnie (COMMON)!", "DUPLICATE RABBIT! +512 Chocolate"})) {
            for (int i = 0; i < block.length - 1; i++) assertTrue(decide(block[i]).keeps());
            game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
            assertTrue(decide(block[block.length - 1]).keeps());
            game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        }
        decide("You claimed the Superpairs rewards!");
        settings.set(ChatCompact.EXPERIMENTS, false);
        settings.set(ChatCompact.EXPERIMENTS, true);
        assertTrue(decide(" +Thunderlord V").keeps());
    }

    @Test void filtersInEitherOrderRequireAnExactVisibleSuffix(@TempDir Path folder) {
        String compact = "everyday.chat_compact";
        String filter = "everyday.chat_filter";
        for (boolean first : List.of(true, false)) {
            replay(folder.resolve("order" + first), first ? new String[]{compact, filter}
                    : new String[]{filter, compact});
            settings.set(ChatCompact.HOVER, false);
            settings.set(ChatFilters.BLANK_LINES_ON, true);
            settings.set(ChatRepeat.ON, true);
            settings.set(ChatRepeat.ADJACENT, true);
            if (!first) settings.set(ChatCompact.ENABLED, false);
            game.kernel().features().refresh();
            if (!first) {
                settings.set(ChatCompact.ENABLED, true);
                game.kernel().features().refresh();
            }
            assertTrue(decide("repeat check").keeps());
            assertTrue(decide("repeat check").hide());
            var visible = new ArrayList<String>();
            for (String line : List.of(BORDER, "  CHEST LOCKPICKED", "", "  REWARDS", "    Mithril Powder x153",
                    BORDER, "You claimed the Superpairs rewards!", " +Thunderlord V", " +Thunderlord V")) {
                var d = decide(line);
                raw(line);
                if (d.hide()) continue;
                visible.add(line);
                if (d.block().isEmpty() || visible.size() < d.block().size()) continue;
                var tail = visible.subList(visible.size() - d.block().size(), visible.size());
                if (!tail.equals(d.block())) continue;
                tail.clear();
                visible.add(d.replacement().orElseThrow());
                d.onHoverCompact().orElseThrow().run();
            }
            assertTrue(visible.contains("    Mithril Powder x153"));
            assertTrue(visible.contains("  CHEST LOCKPICKED"));
            assertTrue(visible.stream().anyMatch(line -> line.startsWith("Superpairs · Thunderlord V")));
            assertTrue(game.errors().isEmpty());
        }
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
    void blankLinesHiddenByChatFilterStillCloseTheBlock(@TempDir Path folder) {
        replay(folder, "everyday.chat_filter", "everyday.chat_compact");
        settings.set(ChatFilters.BLANK_LINES_ON, true);
        assertTrue(decide(BORDER).hide());
        open();
        assertEquals("Bestiary Zombie", decide(BORDER).replacement().orElseThrow());
        assertTrue(decide("").hide());
        for (String line : List.of(BORDER, TITLE, "  Zombie", BORDER, "")) raw(line);
        assertEquals(List.of(), game.alerts());
        assertEquals(1, events.size());
    }

    @Test
    void hiddenSeparatorsDispatchedLate(@TempDir Path folder) {
        replay(folder, "everyday.chat_compact");
        // Any filter that comes first and takes the border. Our own blank_lines comes last.
        game.accept(new Facts.Location("lobby1", "MAIN", "lobby1", null, null));
        game.ticks(2);
        game.services().chatFilter().add(io.github.maltenn.skyblockultimate.api.Id.of("other"),
                line -> line.equals(BORDER) ? Decision.HIDE : Decision.KEEP);
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.ticks(2);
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
