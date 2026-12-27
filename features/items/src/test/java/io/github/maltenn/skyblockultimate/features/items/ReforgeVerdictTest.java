package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.items.ReforgeVerdict.State;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class ReforgeVerdictTest {
    /**
     * Pieces as players in our recordings wear them, by the stats that decide. Every one was chosen by its owner, so
     * none may be called worse. The numbers are written by hand after what the game showed.
     */
    private static final String WORN = """
            BURNING_CRIMSON_CHESTPLATE | MYTHIC CHESTPLATE | Ancient | Health: +560 (+40) (+7); Strength: +92.6 (+35); Crit Damage: +82.4% (+24%) (+20%); Intelligence: +34.6 (+25)
            POWER_WITHER_CHESTPLATE | MYTHIC DUNGEON CHESTPLATE | Ancient | Health: +427 (+44) (+7) (+1,515.78); Strength: +91 (+35) (+12) (+328.86)
            FINAL_DESTINATION_BOOTS | LEGENDARY BOOTS | Ancient | Health: +107 (+7); Defense: +57 (+7); Intelligence: +120 (+20)
            SORROW_HELMET | LEGENDARY HELMET | Ancient | Mining Speed: +50; Mining Fortune: +20; Strength: +25 (+25)
            WEREWOLF_HELMET | MYTHIC DUNGEON HELMET | Renowned | Health: +85 (+10) (+321.3); Strength: +12 (+12) (+45.36)
            WISE_WITHER_HELMET | MYTHIC DUNGEON HELMET | Necrotic | Intelligence: +640 (+200) (+2,268)
            WITHER_GOGGLES | EPIC DUNGEON HELMET | Wise | Health: +127 (+40) (+12) (+480.06); Intelligence: +430 (+100) (+1,512)
            THUNDER_CHESTPLATE | LEGENDARY CHESTPLATE | Submerged | Strength: +30; Sea Creature Chance: +5.4% (+0.9%)
            SILVER_HUNTER_HELMET | EPIC HELMET | Festive | Fishing Speed: +16 (+6)
            DIVER_HELMET | EPIC HELMET | Calcified | Defense: +90 (+10); Fishing Speed: +2.5 (+2.5)
            FERMENTO_HELMET | LEGENDARY HELMET | Mossy | Farming Fortune: +77 (+25) (+10); Speed: +12 (+7)
            DIVAN_HELMET | MYTHIC HELMET | Jaded | Mining Speed: +290 (+60) (+150); Mining Fortune: +145 (+30) (+85)
            HELIX_ARMOR_HELMET | LEGENDARY HELMET | Groovy | Foraging Fortune: +92 (+5) (+20) (+10)
            HONEYCOMB_NECKLACE | RARE NECKLACE | Marshy | Fishing Speed: +1 (+1); Foraging Fortune: +32.5 (+2.5) (+5)
            DAVIDS_CLOAK | MYTHIC CLOAK | Marshy | Strength: +50; Foraging Fortune: +4.5 (+4.5)
            DAVIDS_CLOAK | MYTHIC CLOAK | Strengthened | Defense: +10 (+10); Strength: +57 (+7)
            MOLTEN_NECKLACE | EPIC NECKLACE | Strengthened | Defense: +26 (+6); Strength: +25 (+5)
            MITHRIL_BELT | UNCOMMON BELT | Royal | Mining Speed: +26 (+6); Mining Fortune: +6 (+1)
            BACKWATER_NECKLACE | EPIC NECKLACE | Snowy | Fishing Speed: +8 (+2); Sea Creature Chance: +2.7% (+0.7%)
            SUNS_GRASP | LEGENDARY GLOVES | Thorny | Farming Fortune: +30 (+10)
            SUNS_GRASP | LEGENDARY GLOVES | Squeaky | Farming Fortune: +30 (+10); Bonus Pest Chance: +2% (+2%)
            GEMSTONE_DRILL_4 | LEGENDARY DRILL | Fleet | Block Fortune: +55 (+55)
            GIANT_FISHING_ROD | EPIC FISHING ROD | Pitchin' | Fishing Speed: +22 (+5) (+10); Sea Creature Chance: +17% (+5%)
            HELIX_CHOPPER | LEGENDARY AXE | Moonglade | Foraging Fortune: +167.28 (+25) (+12) (+32) (+20)
            GEMSTONE_GAUNTLET | MYTHIC GAUNTLET | Withered | Strength: +274 (+30) (+194)
            DAEDALUS_AXE | MYTHIC SWORD | Withered | Strength: +439.95 (+30) (+194)
            STARRED_SHADOW_FURY | LEGENDARY DUNGEON SWORD | Withered | Strength: +375 (+30) (+159) (+10) (+1,357.02)
            ATOMSPLIT_KATANA | MYTHIC SLAYER SWORD | Fabled | Strength: +309.55 (+30) (+75) (+12)
            POOCH_SWORD | LEGENDARY SLAYER SWORD | Suspicious | Damage: +213 (+20) (+13); Strength: +20
            HYPERION | MYTHIC DUNGEON SWORD | Heroic | Strength: +250 (+30) [+5] (+50) (+888.3); Intelligence: +618 (+125) (+60) (+2,203.74)
            TERMINATOR | MYTHIC BOW | Hasty | Strength: +110 (+30) [+5] (+20)
            """;

    /**
     * What a player has at each stage, and what the named guide gives it: "fits", "-" for no word, or the one the
     * line must name. Pages are tutorials on hypixelskyblock.minecraft.wiki, read on 2026-12-27; "ours" is a doc here.
     */
    private static final String SETUPS = """
            Berserk Guide, early | UNSTABLE_DRAGON_CHESTPLATE | LEGENDARY CHESTPLATE | none | 10 | 0 | Strength: +10; Crit Damage: +15%; Health: +120 | Fierce
            Berserk Guide, middle | SHADOW_ASSASSIN_CHESTPLATE | EPIC DUNGEON CHESTPLATE | Fierce | 30 | 24 | Strength: +33 (+8); Crit Damage: +41% (+16%) | Ancient
            Berserk Guide, late | POWER_WITHER_LEGGINGS | LEGENDARY DUNGEON LEGGINGS | Ancient | 40 | 35 | Strength: +65 (+25); Crit Damage: +65% (+35%) | fits
            Berserk Guide, cloak | VANQUISHED_BLAZE_BELT | LEGENDARY BELT | Blended | 30 | 24 | Strength: +12 (+2) | fits
            ours: item-upgrades.md, a mage's belt | MOLTEN_BELT | EPIC BELT | Brilliant | 10 | 3 | Health: +58 (+3); Strength: +20; Intelligence: +6 (+6) | -
            ours: item-upgrades.md, a tank's belt | MOLTEN_BELT | EPIC BELT | Colossal | 10 | 3 | Health: +63 (+8); Defense: +43 (+8); Strength: +20 | fits
            ours: gear-progression.md, F6 tank | NECROMANCER_LORD_CHESTPLATE | LEGENDARY DUNGEON CHESTPLATE | none | 10 | 12 | Health: +320; Defense: +250; Intelligence: +40 | Titanic
            A sword, not a staff | ZOMBIE_SOLDIER_CUTLASS | EPIC DUNGEON SWORD | none | 5 | 5 | Damage: +110; Strength: +60 | Spicy
            Berserk Guide, Catacombs too low for Ancient | SHADOW_ASSASSIN_CHESTPLATE | EPIC DUNGEON CHESTPLATE | Fierce | 24 | 5 | Strength: +33 (+8); Crit Damage: +39% (+14%) | fits
            Ultimate Guide, equipment | ARACHNE_BELT | EPIC BELT | none | 10 | 3 | Strength: +10 | Menacing
            Reforging Guide, first sword | UNDEAD_SWORD | COMMON SWORD | none | 5 | 0 | Strength: +10 | Spicy
            Reforging Guide, early Catacombs | LIVID_DAGGER | LEGENDARY DUNGEON SWORD | Spicy | 25 | 20 | Strength: +70 (+10) | Fabled
            Maxing Items, late sword | GIANTS_SWORD | LEGENDARY DUNGEON SWORD | Sharp | 40 | 40 | Strength: +50 | fits
            Maxing Items, above Catacombs 32 | GIANTS_SWORD | LEGENDARY DUNGEON SWORD | Epic | 40 | 40 | Strength: +90 (+40) | Withered
            Slayer, early Voidgloom | VOIDEDGE_KATANA | RARE SLAYER SWORD | Spicy | 15 | 5 | Strength: +68 (+8) | fits
            Slayer, late Voidgloom | ATOMSPLIT_KATANA | LEGENDARY SLAYER SWORD | Spicy | 25 | 24 | Strength: +110 (+10); Intelligence: +100 | Fabled
            Slayer, cheap stone | AXE_OF_THE_SHREDDED | LEGENDARY SLAYER SWORD | Suspicious | 30 | 24 | Strength: +115 | fits
            Archer Guide, early | HURRICANE_BOW | EPIC BOW | Rapid | 20 | 10 | Strength: +57 (+7) | fits
            Archer Guide, first bow | RUNAANS_BOW | LEGENDARY BOW | none | 20 | 10 | Strength: +50 | Rapid
            Archer Guide, Terminator | TERMINATOR | LEGENDARY BOW | Hasty | 40 | 30 | Strength: +65 (+15) | fits
            Archer Guide, late | TERMINATOR | LEGENDARY BOW | Spiritual | 40 | 40 | Strength: +78 (+28) | fits
            Mage Guide, early | WISE_DRAGON_CHESTPLATE | LEGENDARY CHESTPLATE | Wise | 10 | 10 | Intelligence: +200 (+125) | fits
            Mage Guide, middle | WISE_WITHER_LEGGINGS | LEGENDARY DUNGEON LEGGINGS | Wise | 25 | 28 | Intelligence: +375 (+125) | Necrotic
            Mage Guide, chestplate | WISE_WITHER_CHESTPLATE | LEGENDARY DUNGEON CHESTPLATE | Loving | 40 | 40 | Intelligence: +350 (+100) | fits
            Mage Guide, blade | HYPERION | LEGENDARY DUNGEON SWORD | none | 40 | 40 | Strength: +150; Intelligence: +350 | Heroic
            Mage Guide, Midas | STARRED_MIDAS_STAFF | LEGENDARY SWORD | Gilded | 40 | 40 | Strength: +225 (+75); Intelligence: +50 | fits
            Tank Guide, middle | TANK_WITHER_CHESTPLATE | LEGENDARY DUNGEON CHESTPLATE | none | 30 | 26 | Health: +310; Defense: +275; Intelligence: +20 | Titanic
            Tank Guide, late | TANK_WITHER_CHESTPLATE | LEGENDARY DUNGEON CHESTPLATE | Giant | 40 | 40 | Health: +490 (+180); Defense: +275 | fits
            Tank Guide, clear set | TANK_WITHER_CHESTPLATE | LEGENDARY DUNGEON CHESTPLATE | Ancient | 40 | 40 | Strength: +25 (+25); Intelligence: +40 (+20) | fits
            Healer Guide, mask | REAPER_MASK | LEGENDARY HELMET | Giant | 40 | 30 | Health: +280 (+180); Intelligence: +100 | fits
            ours: diana.md, armor | MYTHOS_CHESTPLATE | LEGENDARY CHESTPLATE | Ancient | 30 | 24 | Strength: +35 (+25); Crit Damage: +34% (+24%) | fits
            ours: diana.md, belt | IMPLOSION_BELT | EPIC BELT | Bloodshot | 30 | 24 | Strength: +4 (+4) | fits
            ours: diana.md, spade | DEIFIC_SPADE | LEGENDARY | none | 30 | 24 | Speed: +5 | Erudite
            Farming Guide, stage 2 | CROPIE_CHESTPLATE | EPIC CHESTPLATE | Bustling | 23 | 0 | Farming Fortune: +36 (+6) | Mossy
            Farming Guide, before Mining 23 | CROPIE_CHESTPLATE | EPIC CHESTPLATE | Bustling | 12 | 0 | Farming Fortune: +36 (+6) | fits
            Farming Guide, tool | THEORETICAL_HOE_WHEAT_3 | LEGENDARY FARMING TOOL | Bountiful | 30 | 0 | Farming Fortune: +57 (+7) | fits
            ours: item-upgrades.md, tool | THEORETICAL_HOE_WHEAT_3 | LEGENDARY FARMING TOOL | none | 12 | 0 | Farming Fortune: +50 | Earthy
            Farming Guide, equipment | LOTUS_NECKLACE | EPIC NECKLACE | Blooming | 24 | 0 | Farming Fortune: +10 (+4) | Rooted
            Farming Guide, pests | PESTHUNTERS_BELT | EPIC BELT | none | 24 | 0 | Bonus Pest Chance: +10%; Farming Fortune: +5 | -
            Mining Guide, drill | DIVAN_DRILL | MYTHIC DRILL | Refined | 40 | 0 | Mining Speed: +1,800 | fits
            Maxing Items, drill | TITANIUM_DRILL_4 | EPIC DRILL | none | 30 | 0 | Mining Speed: +900 | Auspicious
            Mining Guide, armor | DIVAN_CHESTPLATE | LEGENDARY CHESTPLATE | none | 30 | 0 | Mining Speed: +80; Mining Fortune: +30 | Jaded
            Ironman Guide, equipment | MITHRIL_CLOAK | UNCOMMON CLOAK | Royal | 14 | 0 | Mining Speed: +26 (+6) | fits
            Dungeon tool | STONK_PICKAXE | EPIC PICKAXE | none | 40 | 40 | Mining Speed: +510 | -
            Fishing Guide, rod | ROD_OF_THE_SEA | LEGENDARY FISHING ROD | none | 25 | 0 | Fishing Speed: +80; Sea Creature Chance: +15% | Pitchin'
            Fishing Guide, treasure | ROD_OF_THE_SEA | LEGENDARY FISHING ROD | Lucky | 25 | 0 | Fishing Speed: +85 (+5) | fits
            Fishing Guide, armor | SHARK_SCALE_CHESTPLATE | LEGENDARY CHESTPLATE | Fierce | 25 | 0 | Sea Creature Chance: +2.5%; Strength: +10 (+10) | Submerged
            Fishing Guide, trophies | BRONZE_HUNTER_HELMET | UNCOMMON HELMET | none | 25 | 0 | Fishing Speed: +5 | -
            Ironman Guide, axe | JUNGLE_AXE | UNCOMMON AXE | Double-Bit | 5 | 0 | Sweep: +10; Foraging Fortune: +3 (+3) | fits
            Foraging Guide, axe | FIG_AXE | EPIC AXE | Double-Bit | 12 | 0 | Sweep: +25; Foraging Fortune: +34 (+4) | Moonglade
            Foraging Guide, armor | FIG_CHESTPLATE | EPIC CHESTPLATE | none | 30 | 0 | Foraging Fortune: +20 | Groovy
            Teleport sword | ASPECT_OF_THE_VOID | EPIC SWORD | Heroic | 30 | 30 | Strength: +132 (+32) | -
            Healing sword | FLORID_ZOMBIE_SWORD | LEGENDARY SWORD | none | 30 | 30 | Strength: +80; Intelligence: +100 | -
            Unknown armor | IRON_CHESTPLATE | RARE CHESTPLATE | none | 5 | 0 | Defense: +60 | -
            """;

    static StoneSource source(Prices prices) {
        return new StoneSource(prices, new ValueReader() {
            @Override public <T> Optional<T> get(ValueKey<T> key) { return Optional.empty(); }
        });
    }

    static SkyblockItem piece(String id, String reforge, String type, String stats) {
        var data = new HashMap<String, Object>(Map.of("id", id, "uuid", id + reforge));
        if (!reforge.equals("none")) data.put("modifier", reforge.toLowerCase(Locale.ROOT));
        var lore = new ArrayList<>(List.of(stats.split("; ")));
        lore.addAll(List.of("", "This item can be reforged!", type));
        return ItemReader.read(data, id, lore, 1).orElseThrow();
    }

    private final FixedPrices prices = new FixedPrices();

    private ReforgeVerdict verdict(SkyblockItem item, long mining, int cata) {
        return ReforgeVerdict.of(item, prices, OptionalLong.of(mining), OptionalInt.of(cata));
    }

    @Test void nobodyIsToldToLoseWhatTheyWear() {
        for (String line : WORN.lines().toList()) {
            String[] c = line.split(" \\| ");
            var item = piece(c[0], c[2], c[1], c[3]);
            assertEquals(c[2], ReforgeAdvice.current(item).orElseThrow().name(), line);
            var known = List.of(verdict(item, 50, 24), verdict(item, 5, 24),
                    ReforgeVerdict.of(item, prices, OptionalLong.empty(), OptionalInt.empty()));
            for (var verdict : known) {
                if (c[2].equals("Wise")) assertNotEquals(State.UNSURE, verdict.state(), line);
                else assertEquals(State.FITS, verdict.state(), line);
                assertTrue(c[2].equals("Wise") || verdict.roll().isEmpty()
                        || verdict.roll().equals(verdict.current()), "nothing to roll over " + line);
            }
        }
    }

    @Test void setupsFromTheGuides() {
        for (String line : SETUPS.lines().toList()) {
            String[] c = line.split(" \\| ");
            var item = piece(c[1], c[3], c[2], c[6]);
            var verdict = verdict(item, Long.parseLong(c[4]), Integer.parseInt(c[5]));
            String said = switch (verdict.state()) {
                case FITS -> "fits";
                case UNSURE -> "-";
                case BETTER -> verdict.better().getFirst().reforge().name();
            };
            assertEquals(c[7], said, line);
            if (ReforgeAdvice.current(item).flatMap(ReforgeTable.Reforge::stone).isPresent()) {
                assertTrue(verdict.better().stream().allMatch(o -> o.reforge().stone().isPresent()), "no roll over a stone: " + line);
                assertTrue(verdict.roll().isEmpty(), line);
            }
        }
    }

    @Test void catacombsLevelIsReadFromThePiece() {
        var levels = new HashMap<String, OptionalInt>();
        for (String line : WORN.lines().toList()) {
            String[] c = line.split(" \\| ");
            levels.put(c[0], ReforgeJobs.cata(piece(c[0], c[2], c[1], c[3])));
        }
        assertEquals(OptionalInt.of(24), levels.get("BURNING_CRIMSON_CHESTPLATE"));
        assertEquals(OptionalInt.of(24), levels.get("GEMSTONE_GAUNTLET"));
        assertEquals(OptionalInt.of(24), levels.get("DAEDALUS_AXE"));
        assertEquals(OptionalInt.of(24), levels.get("STARRED_SHADOW_FURY"));
        assertEquals(OptionalInt.empty(), levels.get("ATOMSPLIT_KATANA"));
        assertEquals(OptionalInt.empty(), levels.get("POWER_WITHER_CHESTPLATE"), "no Crit Damage line, no guess");
    }

    @Test void growingStatsCountOrAreNamed() {
        var fierce = piece("POWER_WITHER_BOOTS", "Fierce", "LEGENDARY DUNGEON BOOTS", "Strength: +50 (+10); Crit Damage: +48% (+18%)");
        var known = verdict(fierce, 40, 24).better().getFirst();
        assertEquals("Ancient", known.reforge().name());
        assertEquals(Map.of("strength", 15.0, "crit_damage", 6.0), known.diff());
        assertEquals("", known.extra());
        var open = ReforgeVerdict.of(fierce, prices, OptionalLong.empty(), OptionalInt.empty()).better().getFirst();
        assertEquals(Map.of("strength", 15.0), open.diff(), "no loss that is none");
        assertEquals("+1 Crit Damage per Catacombs level", open.extra());
        var spicy = piece("LIVID_DAGGER", "Spicy", "LEGENDARY DUNGEON SWORD", "Strength: +70 (+10)");
        assertEquals("Fabled", ReforgeVerdict.of(spicy, prices, OptionalLong.empty(), OptionalInt.empty())
                .better().getFirst().reforge().name(), "Withered needs a known level");
    }

    @Test void aStatThePlayerPickedStillKeepsStonesThatDoMore() {
        var ancient = piece("POWER_WITHER_BOOTS", "Ancient", "LEGENDARY DUNGEON BOOTS", "Strength: +65 (+25); Crit Damage: +54% (+24%)");
        for (String stat : List.of("damage", "strength", "crit_damage", "health", "intelligence", "ehp")) {
            var verdict = ReforgeVerdict.by(stat, ancient, prices, OptionalLong.empty(), OptionalInt.empty());
            assertNotEquals(State.BETTER, verdict.state(), stat);
            assertTrue(verdict.roll().isEmpty() || verdict.roll().equals(verdict.current()), stat);
        }
        var necrotic = piece("WISE_WITHER_BOOTS", "Necrotic", "LEGENDARY DUNGEON BOOTS", "Intelligence: +300 (+150)");
        var health = ReforgeVerdict.by("health", necrotic, prices, OptionalLong.empty(), OptionalInt.empty());
        assertEquals("Giant", health.better().getFirst().reforge().name(), "Necrotic does nothing else");
        assertEquals(State.FITS, ReforgeVerdict.by("intelligence", necrotic, prices, OptionalLong.empty(), OptionalInt.empty()).state());
    }

    @Test void noCoinsWithoutAMarket() {
        var fierce = piece("POWER_WITHER_BOOTS", "Fierce", "LEGENDARY DUNGEON BOOTS", "Strength: +50 (+10); Crit Damage: +48% (+18%)");
        prices.name("PRECURSOR_GEAR", "Precursor Gear").bazaar("PRECURSOR_GEAR", 420_000, 400_000);
        var market = ReforgeCard.tooltip(verdict(fierce, 40, 24), source(prices), 3);
        assertTrue(market.get(1).text().contains("670k"), market.toString());
        prices.valuation(Valuation.NPC);
        var none = ReforgeCard.tooltip(verdict(fierce, 40, 24), source(prices), 3);
        assertFalse(none.toString().contains("670k"), none.toString());
        assertFalse(none.toString().contains("no price"), none.toString());
        assertTrue(none.get(1).text().contains("from Necron"), none.toString());
    }

    /** Hypixel's item list writes FROGGLES_DIAMOND where the data's source writes DIAMOND_FROGGLES. */
    @Test void aReforgeOfOneItemGoesByTheIdTheGameUses() {
        var geometric = ReforgeTable.named("Geometric").orElseThrow();
        for (String id : List.of("FROGGLES", "FROGGLES_SILVER", "FROGGLES_GOLD", "FROGGLES_DIAMOND")) {
            assertTrue(ReforgeTable.specific(id), id);
            assertTrue(ReforgeTable.valid(piece(id, "none", "LEGENDARY HELMET", "Fishing Speed: +10")).contains(geometric), id);
        }
        assertFalse(ReforgeTable.valid(piece("DIVER_HELMET", "none", "EPIC HELMET", "Defense: +90")).contains(geometric));
    }

    @Test void everyRowOfTheTablesIsUsable() {
        for (var reforge : ReforgeTable.all()) {
            ReforgeJobs.bonus(reforge).ifPresent(bonus -> {
                assertTrue(reforge.stone().isPresent(), reforge.name());
                assertFalse(bonus.text().isBlank(), reforge.name());
            });
        }
        assertEquals("crit_damage", ReforgeJobs.bonus(ReforgeTable.named("Ancient").orElseThrow()).orElseThrow().stat());
        assertEquals("strength", ReforgeJobs.bonus(ReforgeTable.named("Withered").orElseThrow()).orElseThrow().stat());
    }
}
