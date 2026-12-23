package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.everyday.HoppityCollectionPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

class PayoutFoldTest {
    private static final String EDGE = "▬".repeat(64);
    private static final String LOCK = "  CHEST LOCKPICKED ";
    private static final String POWDER = "    Gemstone Powder x537";
    private static final String CLAIM = PayoutPatterns.CLAIMED.examples().getFirst();
    private static final String XP = " +149k Enchanting Exp";
    private static final String HIT = HITMAN.examples().getFirst();
    private static final String ARNIE = RABBIT.examples().getFirst();
    private static final String DUP = DUPLICATE.examples().getFirst();
    private static final String FRESH = NEW.examples().getFirst();
    private final SettingsStore settings;
    private final PayoutFold fold;
    private Instant now = Instant.EPOCH;
    private final List<String> rows = new ArrayList<>();

    PayoutFoldTest() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        settings = new SettingsStore(thread);
        fold = new PayoutFold(settings, () -> now, ignored -> {});
    }

    private void display(String... lines) {
        for (String line : lines) {
            var decision = fold.accept(line);
            rows.add(line);
            if (decision.keeps()) continue;
            var tail = rows.subList(rows.size() - decision.block().size(), rows.size());
            assertEquals(tail, decision.block());
            tail.clear();
            rows.add(decision.replacement().orElseThrow());
            decision.onHoverCompact().orElseThrow().run();
        }
    }

    @Test void chestsAndOtherBlocks() {
        for (String title : List.of("BESTIARY", "  UMBER CORPSE LOOT! ", "  CRYSTAL NUCLEUS LOOT BUNDLE",
                "  EXCAVATION COMPLETE ", "TREE GIFT", "  FARMING CONTEST REWARDS CLAIMED")) {
            display(EDGE, title, "  REWARDS", POWDER, EDGE);
            assertEquals(List.of(EDGE, title, "  REWARDS", POWDER, EDGE), rows);
            rows.clear();
        }
        display(EDGE, LOCK, "", "  REWARDS ", POWDER, "    ⸕ Fine Amber Gemstone", "    Goblin Egg x2",
                "    ❈ Flawed Amethyst Gemstone x4", "    \uE015 Rough Amber Gemstone x24", "    Gold Essence x3", EDGE,
                EDGE, "  LOOT CHEST COLLECTED ", "    Unknown Treasure", "    Green Goblin Egg", "    FTX 3070", EDGE);
        assertEquals(List.of("Chest · 537 Gemstone Powder · Fine Amber · 4 more",
                "Loot chest · Unknown Treasure · Green Goblin Egg · FTX 3070"), rows);
        for (String line : PayoutPatterns.REWARD.examples()) {
            if (!line.startsWith("    ")) continue;
            display(EDGE, LOCK, line, EDGE);
            assertTrue(rows.getLast().startsWith("Chest · "), line);
        }
        display(EDGE, LOCK);
        for (int i = 0; i < Decision.MAX_HOVER_LINES; i++) display(POWDER);
        display(EDGE);
        assertEquals(EDGE, rows.getLast());
    }

    @Test void rabbitSourcesAndResults() {
        display(EGG.examples().getFirst(), ARNIE, FRESH, HIT, ARNIE, DUP,
                "HOPPITY'S HUNT You found Olivette (COMMON)!", CRUSHED.examples().getLast(),
                "You bought Casanova for 970,000 Coins!", "HOPPITY'S HUNT You found Casanova (RARE)!",
                NEW.examples().getLast(), "HOPPITY'S HUNT You found Bubbles (RARE)!", NEW.examples().get(1),
                "You bought Bubbles!", "You bought Something!", ARNIE, DUP);
        assertEquals(List.of("Lunch egg · New: Arnie (Common) · +2, +0.003x",
                "Hitman egg · Arnie again · +6.76M chocolate", "Barn full: Olivette · +290k chocolate",
                "Bought · New: Casanova (Rare) · Your Time Tower charge time is now 7h!",
                "Bought · New: Bubbles (Rare) · +0.02x", "You bought Something!", "Arnie again · +6.76M chocolate"), rows);
        display(ARNIE, "You bought Arnie!", DUP);
        assertEquals("Bought · Arnie again · +6.76M chocolate", rows.getLast());
        display(ARNIE, CRUSHED.examples().getLast());
        assertEquals(CRUSHED.examples().getLast(), rows.getLast());
    }

    @Test void hitmanBatchesCountOnlyCompletedFinds() {
        for (int count : List.of(1, 8, 9, 28)) {
            rows.clear();
            fold.clear();
            for (int i = 0; i < count; i++) display(HIT, ARNIE, DUP);
            assertEquals((count + 7) / 8, rows.size());
            if (count >= 8) assertEquals("Hitman · 8 eggs · +54.1M chocolate", rows.getFirst());
            if (count == 28) assertEquals("Hitman · 4 eggs · +27M chocolate", rows.getLast());
        }
        now = now.plusSeconds(3);
        display(HIT, ARNIE, FRESH, HIT, ARNIE, FRESH, HIT, ARNIE, FRESH, HIT, RABBIT.examples().get(2), FRESH);
        assertEquals("Hitman · 4 eggs · 4 new: Arnie, Arnie, Solomon, …", rows.getLast());
    }

    @Test void experiments() {
        display(XP);
        assertEquals(List.of(XP), rows);
        for (String claim : PayoutPatterns.CLAIMED.examples()) {
            display(claim, XP);
            assertTrue(rows.getLast().endsWith(" · 149k XP"));
            display(" +600k Enchanting Exp", " +Grand Experience Bottle", " +Thunderlord V");
            assertTrue(rows.getLast().endsWith(" · Thunderlord V · Grand Experience Bottle · 749k XP"));
        }
        for (int count : List.of(5, 12)) {
            display(CLAIM);
            for (int i = 1; i < count; i++) display(" +Metaphysical Serum");
            display("+[Lvl 1] Guardian");
            assertTrue(rows.getLast().startsWith("Superpairs · Guardian"));
            assertTrue(rows.getLast().endsWith((count - 4) + " more"));
        }
        display(CLAIM, " +6.5k Enchanting Exp", " +1.2M Enchanting Exp", " +3,500 Enchanting Exp");
        assertEquals("Superpairs · 1.21M XP", rows.getLast());
        now = now.plusSeconds(4);
        display(XP);
        assertEquals(XP, rows.getLast());
    }

    @Test void amountsRoundIntoTheNextUnit() {
        for (var pair : Map.of("999", "999", "1000", "1k", "999499", "999k", "999999", "1M", "999999999", "1B",
                "6759912", "6.76M", "0", "0").entrySet()) {
            assertEquals(pair.getValue(), PayoutFold.amount(new java.math.BigDecimal(pair.getKey())));
        }
    }

    @Test void otherPlusLinesAreNoExperimentRewards() {
        String event = FilterPatterns.GUILD_EXP.examples().get(1);
        display(CLAIM, XP, event);
        assertEquals(List.of("Superpairs · 149k XP", event), rows);
    }

    @Test void incompleteInterruptedExpiredDisabledAndRejected() {
        check(ChatCompact.CHESTS, EDGE, LOCK, POWDER, EDGE);
        check(ChatCompact.RABBITS, HIT, ARNIE, FRESH);
        check(ChatCompact.EXPERIMENTS, CLAIM, XP);
        display(CLAIM, XP);
        assertFalse(fold.accept(XP).keeps());
        assertTrue(fold.accept(XP).keeps());
        display(HIT, ARNIE, FRESH, HIT, ARNIE);
        assertFalse(fold.accept(DUP).keeps());
        display(HIT, ARNIE, DUP);
        assertEquals("Hitman egg · Arnie again · +6.76M chocolate", rows.getLast());
    }

    private void check(Setting<Boolean> key, String... lines) {
        for (String mode : List.of("player", "timeout", "disabled", "rejected")) {
            fold.clear();
            settings.set(key, !mode.equals("disabled"));
            for (int i = 0; i < lines.length - 1; i++) assertTrue(fold.accept(lines[i]).keeps());
            if (mode.equals("player")) assertTrue(fold.accept("Alex: hello").keeps());
            if (mode.equals("timeout")) now = now.plusSeconds(4);
            assertEquals(!mode.equals("rejected"), fold.accept(lines[lines.length - 1]).keeps(), mode);
        }
    }
}
