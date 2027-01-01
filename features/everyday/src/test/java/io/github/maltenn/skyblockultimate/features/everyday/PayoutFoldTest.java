package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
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
    private boolean bingo;
    private final List<String> rows = new ArrayList<>();

    PayoutFoldTest() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        settings = new SettingsStore(thread);
        fold = new PayoutFold(settings, () -> now, ignored -> {}, () -> bingo);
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

    @Test void levelUpsKeepWhatTheyUnlock() {
        String[] skill = {EDGE, "  SKILL LEVEL UP Farming III➜IV", "", "  REWARDS", "   Farmhand IV", "   +8 ❤ Health",
                "   Access to The Barn", "   Harvesting Enchantment", EDGE};
        display(skill);
        assertEquals(List.of(skill), rows, "only on a Bingo profile unless the player wants it");
        rows.clear();
        bingo = true;
        display(skill);
        display(EDGE, "  SKYBLOCK LEVEL UP Level 11➜12", "", "  REWARDS", "   +5 ❤ Health", "   +1 ❁ Strength",
                "   Access to Bazaar", "   Access to Community Shop", "   +Auto-pickup block and mob drops", EDGE);
        display(EDGE, "      SKYBLOCK LEVEL UP", "         Level 402 ➡ [403]", "", "  REWARDS", "   +5 ❤ Health", EDGE);
        display(EDGE, "  COLLECTION LEVEL UP Cobblestone III➜IV", "", "  REWARDS", "   Cobblestone Minion", "     Recipe",
                "   Haste Ring", "     Recipe", "   +4 SkyBlock XP", EDGE);
        assertEquals(List.of("Farming III➜IV · The Barn · Harvesting Enchantment", "SkyBlock Level 11➜12",
                "SkyBlock Level 402 ➡ [403]",
                "Cobblestone III➜IV · Cobblestone Minion · Haste Ring"), rows);
        rows.clear();
        display(EDGE, "  SKILL LEVEL UP Farming III➜IV", "Steve: gg", EDGE);
        assertEquals(List.of(EDGE, "  SKILL LEVEL UP Farming III➜IV", "Steve: gg", EDGE), rows);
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

    @Test void contestAndOriginals() {
        String open = PayoutPatterns.CLAIM_OPEN.examples().getFirst();
        String heading = "  REWARDS";
        String bits = "    +2,293 Bits";
        var claim = List.of(EDGE, open, "   » Melon Slice Contest on Early Spring 17th, Year 473",
                heading, "    Jacob's Ticket x271", "    +8 gold medals", "    1x Turbo-Cacti I Book",
                "    3x Turbo-Rose I Book", "    Overclocker 3000 x4", bits, EDGE);
        for (String line : claim.subList(0, claim.size() - 1)) assertTrue(fold.accept(line).keeps());
        var result = fold.accept(EDGE);
        assertEquals(claim, result.block());
        assertEquals("Contest rewards · 8 gold · 271 tickets · 4 Turbo books · 2,293 Bits · 4 Overclocker",
                result.replacement().orElseThrow());
        display(open, heading, "    +1 gold medal", "    0x Turbo-Cacti I Book", "    New reward x5", bits,
                EDGE, open, heading, "    Carnival Ticket", "    Overclocker 3000", EDGE);
        assertEquals(List.of("Contest rewards · 1 gold · 2,293 Bits · New reward x5",
                "Contest rewards · 1 Carnival ticket · 1 Overclocker"), rows);
        check(ChatCompact.CONTEST, open, heading, "    +1 gold medal", bits);
        check(ChatCompact.CONTEST, claim.toArray(String[]::new));
        for (var pattern : List.of(PayoutPatterns.CLAIM_TICKET, PayoutPatterns.CLAIM_MEDAL,
                PayoutPatterns.CLAIM_BOOK, PayoutPatterns.CLAIM_OVERCLOCKER, PayoutPatterns.CLAIM_BITS)) {
            for (var example : pattern.examples()) {
                display(EDGE, open, heading, example, EDGE);
                assertTrue(rows.getLast().startsWith("Contest rewards · "), example);
            }
        }
    }

    @Test void crystalsVaultAndLoot() {
        String header = "  ✦ CRYSTAL FOUND (1/5)";
        String vault = "Pick it up near the Nucleus Vault!";
        String placed = "✦ You placed the Sapphire Crystal!";
        String hint = "  Keep exploring the Crystal Hollows to find the rest!";
        for (String name : NucleusPatterns.NAME.examples()) {
            display(EDGE, header, "", name, EDGE);
            assertEquals(name.strip() + " · 1/5", rows.getLast());
        }
        rows.clear();
        display(placed, hint, EDGE, vault, EDGE, EDGE, "  CRYSTAL NUCLEUS LOOT BUNDLE", "  REWARDS", POWDER, EDGE);
        assertEquals(List.of("Sapphire Crystal placed", "Nucleus run done", EDGE,
                "  CRYSTAL NUCLEUS LOOT BUNDLE", "  REWARDS", POWDER, EDGE), rows);
        check(ChatCompact.NUCLEUS, EDGE, header, "Amethyst Crystal", EDGE);
        check(ChatCompact.NUCLEUS, EDGE, vault, EDGE);
        check(ChatCompact.NUCLEUS, placed, hint);
        display(EDGE, header, EDGE, "Amethyst Crystal", EDGE);
        assertEquals(EDGE, rows.getLast());
    }

    @Test void interruptedClaimsNeverConsumePlayerTextOrTheNextClaim() {
        String open = PayoutPatterns.CLAIM_OPEN.examples().getFirst();
        String heading = "  REWARDS";
        String medal = "    +1 gold medal";
        String bits = "    +2,293 Bits";
        display(open, heading, medal, open, heading, medal, bits);
        assertEquals(List.of(open, heading, medal, "Contest rewards · 1 gold · 2,293 Bits"), rows);
        rows.clear();
        display(EDGE, open, heading, medal, bits);
        now = now.plusSeconds(4);
        display(EDGE);
        assertEquals(List.of(EDGE, open, heading, medal, bits, EDGE), rows);
        for (String line : List.of(open, heading, bits, "✦ CRYSTAL FOUND (1/5)", "Pick it up near the Nucleus Vault!")) {
            assertTrue(fold.accept("Player: " + line).keeps());
        }
    }

    @Test void robotAcknowledgementsOnly() {
        var examples = NucleusPatterns.PROFESSOR.examples();
        for (String line : examples) {
            var result = fold.accept(line);
            assertEquals(line, result.hover().orElseThrow());
            assertTrue(fold.accept("Alex: " + line).keeps());
            assertTrue(fold.accept(line + " Now go find the giant!").keeps());
        }
        assertEquals("Synthetic Heart handed in · 5 left", fold.accept(examples.getFirst()).replacement().orElseThrow());
        assertEquals("Electron Transmitter handed in · 1 left", fold.accept(examples.get(5)).replacement().orElseThrow());
        for (String line : NucleusPatterns.NPC.examples()) assertTrue(fold.accept(line).keeps());
        for (String line : List.of("[NPC] Professor Robot: That's not one of the components I need! Bring me one of the missing components:",
                "  FTX 3070", "  Electron Transmitter", "  Superlite Motor", "  Synthetic Heart", "  Control Switch",
                "  Robotron Reflector", "Whew! That was a close one, better get out of here...",
                "The Goblin King's foul stench has dissipated!", "[GUARD] Ooblak: THEY'RE STEALING THE CRYSTAL! GET THEM!")) {
            assertTrue(fold.accept(line).keeps(), line);
        }
        settings.set(ChatCompact.NUCLEUS, false);
        assertTrue(fold.accept(examples.getFirst()).keeps());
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
