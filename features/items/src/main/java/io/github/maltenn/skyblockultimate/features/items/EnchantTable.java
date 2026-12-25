package io.github.maltenn.skyblockultimate.features.items;

import java.util.*;

final class EnchantTable {
    enum Kind { NORMAL, ULTIMATE, STACKING }
    enum Grade { ULTIMATE, MAX, HIGH, TABLE, LOW, UNKNOWN }

    record Rule(String id, int max, int table, Kind kind, String confidence) {
        Grade grade(int level) {
            if (kind == Kind.ULTIMATE) return Grade.ULTIMATE;
            if (level >= max) return Grade.MAX;
            if (kind == Kind.STACKING || level == table) return Grade.TABLE;
            return level > table ? Grade.HIGH : Grade.LOW;
        }
    }

    // Top levels: SkyHanni-REPO constants/Enchants.json (MIT, notice in data/items/enchant_levels.LICENSE.txt), compared
    // with the books in NotEnoughUpdates-REPO. Counters of the stacking ones: docs/game/items-gear.md, unverified.
    private static final Map<String, Integer> CAPS = new HashMap<>();
    private static final List<Integer> COMBAT = List.of(50000, 100000, 250000, 500000, 1000000,
            1500000, 2000000, 2500000, 3000000);
    static final Map<String, List<Integer>> MILESTONES = Map.of(
            "champion", COMBAT, "toxophilite", COMBAT,
            "absorb", List.of(1000, 5000, 25000, 100000, 300000, 1500000, 5000000, 25000000, 50000000),
            "compact", List.of(100, 500, 1500, 5000, 15000, 50000, 150000, 500000, 1000000),
            "cultivating", List.of(1000, 5000, 25000, 100000, 300000, 1500000, 5000000, 20000000, 100000000),
            "expertise", List.of(50, 100, 250, 500, 1000, 2500, 5500, 10000, 15000),
            "hecatomb", List.of(2, 5, 10, 20, 30, 40, 60, 80, 100));

    static {
        // Items keep today's Looting as looting_new and Prosecute in capitals (SBO AchievementManager.kt, Skyblocker ItemUtilsTest.java).
        seed(10, "efficiency feather_falling infinite_quiver ferocious_mana hardened_mana mana_vampire strong_mana");
        seed(7, "looting_new sharpness smite bane_of_arthropods critical ender_slayer giant_killer power protection "
                + "growth luck thunderlord titan_killer blast_protection butcher fire_protection frail luck_of_the_sea "
                + "piscary projectile_protection spiked_hook thunderbolt turbo_cactus turbo_cane turbo_carrot turbo_coco "
                + "turbo_melon turbo_moonflower turbo_mushrooms turbo_potato turbo_pumpkin turbo_rose turbo_sunflower "
                + "turbo_warts turbo_wheat venomous");
        seed(6, "execute prosecute PROSECUTE vampirism cleave lethality cubism harvesting angler caster lure magnet "
                + "blessing arcane charm dragon_hunter forest_pledge Karma magmarizer pesterminator scavenger scuba "
                + "stealth sunder");
        seed(5, "first_strike triple_strike life_steal syphon looting experience rejuvenate big_brain overload chance "
                + "aiming bug_blender cayenne corruption counter_strike delicate feast green_thumb ice_cold impaling "
                + "lapidary paleontologist petalfall pristine prosperity quantum quick_bite reflection respite "
                + "small_brain smarty_pants smoldering transylvanian vicious");
        seed(4, "fortune respiration snipe dedication thorns");
        seed(3, "fire_aspect depth_strider sugar_rush mana_steal divine_gift rainbow tabasco tidal");
        seed(2, "knockback punch flame frost_walker");
        seed(1, "aqua_affinity silk_touch smelting_touch true_protection replenish great_spook piercing");
    }

    private static void seed(int max, String names) {
        for (String id : names.split(" ")) CAPS.put(id, max);
    }

    /**
     * Highest level two equal books reach at an Anvil. Each was read on its own community wiki page
     * (hypixelskyblock.minecraft.wiki, 2026-12-24). An enchantment without such a line is not in here.
     */
    private static final Map<String, Integer> COMBINE = new HashMap<>();
    /** Combine from VI to X only. */
    private static final Set<String> LATE = Set.of("feather_falling", "infinite_quiver");
    /** No wiki line, but the Enchantment Table ends here and higher books only come from elsewhere. */
    private static final Map<String, Integer> TABLE_ENDS = Map.of("syphon", 3, "drain", 3, "chance", 3, "fortune", 3,
            "respiration", 3, "looting", 3, "fire_aspect", 2);

    static {
        combine(3, "experience life_steal dedication scavenger snipe thorns mana_steal sugar_rush tabasco tidal "
                + "ultimate_flowstate");
        combine(4, "first_strike triple_strike");
        combine(5, "arcane bane_of_arthropods big_brain bug_blender cayenne charm corruption cubism dragon_hunter "
                + "ender_slayer execute feast fire_protection forest_pledge frail giant_killer green_thumb growth "
                + "ice_cold impaling karma lapidary lethality luck_of_the_sea lure magmarizer magnet overload "
                + "paleontologist pesterminator petalfall piscary power pristine prosecute prosperity protection "
                + "quantum quick_bite reflection rejuvenate respite scuba sharpness small_brain smarty_pants smite "
                + "stealth thunderbolt thunderlord titan_killer transylvanian vampirism vicious turbo_cactus turbo_cane "
                + "turbo_carrot turbo_coco turbo_melon turbo_moonflower turbo_mushrooms turbo_potato turbo_pumpkin "
                + "turbo_rose turbo_sunflower turbo_warts turbo_wheat");
        combine(5, "ultimate_bank ultimate_bobbin_time ultimate_chimera ultimate_combo ultimate_crop_fever "
                + "ultimate_fatal_tempo ultimate_first_impression ultimate_flash ultimate_habanero_tactics "
                + "ultimate_inferno ultimate_jerry ultimate_last_stand ultimate_legion ultimate_missile "
                + "ultimate_no_pain_no_gain ultimate_refrigerate ultimate_reiterate ultimate_rend ultimate_soul_eater "
                + "ultimate_sunset ultimate_swarm ultimate_the_one ultimate_wisdom ultimate_wise");
        combine(10, "ferocious_mana hardened_mana mana_vampire strong_mana");
    }

    private static void combine(int top, String names) {
        for (String id : names.split(" ")) COMBINE.put(id, top);
    }

    /** Whether a source says that two books of this level make the next one. */
    static boolean combines(String id, int level) {
        String key = id.toLowerCase(Locale.ROOT);
        if (LATE.contains(key)) return level >= 6 && level < 10;
        return level >= 1 && level < COMBINE.getOrDefault(key, 0);
    }

    /** Where equal levels stop adding up, for the Anvil's forecast: the source's level, else the table's. */
    static int anvilTop(Rule rule) {
        String key = rule.id().toLowerCase(Locale.ROOT);
        Integer known = COMBINE.getOrDefault(key, TABLE_ENDS.get(key));
        return known != null ? known : rule.kind() == Kind.ULTIMATE ? rule.max() : rule.table();
    }

    static Optional<Rule> rule(String id, String type, OptionalInt top) {
        Kind kind = Kind.NORMAL;
        int max = CAPS.getOrDefault(id, 0);
        if (id.startsWith("ultimate_")) {
            kind = Kind.ULTIMATE;
            max = switch (id) {
                case "ultimate_one_for_all" -> 1;
                case "ultimate_flowstate" -> 3;
                default -> 5;
            };
        } else if (MILESTONES.containsKey(id)) {
            kind = Kind.STACKING;
            max = 10;
        } else if (id.equals("efficiency") && !type.contains("PICKAXE") && !type.contains("DRILL")
                && !type.contains("GAUNTLET") && !type.contains("SHOVEL")) {
            max = 5;
        }
        boolean raised = top.orElse(0) > max;
        if (raised) max = top.getAsInt();
        if (max == 0) return Optional.empty();
        return Optional.of(new Rule(id, max, kind == Kind.STACKING ? 0 : Math.min(5, max),
                kind, raised ? "bazaar" : "unverified"));
    }

    static Grade classify(String id, int level, String itemType, OptionalInt bazaarTop) {
        return rule(id, itemType, bazaarTop).map(rule -> rule.grade(level)).orElse(Grade.UNKNOWN);
    }
}
