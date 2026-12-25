package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

@Experimental
public final class HoppityEggPatterns {
    private HoppityEggPatterns() {}

    private static final String MEAL = "(?<meal>Breakfast|Lunch|Dinner|Brunch|Déjeuner?|Supper)";
    public static final TextPattern TITLE = TextPattern.of("menu.hoppity.meal_egg", "Chocolate " + MEAL + " Egg.*",
            "Chocolate Breakfast Egg", "Chocolate Lunch Egg", "Chocolate Dinner Egg", "Chocolate Brunch Egg",
            "Chocolate Déjeuner Egg", "Chocolate Supper Egg", "Chocolate Déjeune Egg");
    public static final TextPattern FISH = TextPattern.of("item.hoppity.rabbit_the_fish",
            "Rabbit the Fish\\s*", "Rabbit the Fish");
    public static final TextPattern FACTORY = TextPattern.of("lore.hoppity.factory",
            "Click to open Chocolate Factory!\\s*", "Click to open Chocolate Factory!");
    public static final TextPattern TAKEN = TextPattern.anchored("chat.hoppity.rabbit_the_fish", "HOPPITY'S HUNT ",
            "HOPPITY'S HUNT You found Rabbit the Fish!.*", "HOPPITY'S HUNT You found Rabbit the Fish!");

    /** Source: SkyHanni HoppityEggsManager.kt hoppity.visitor.accepted; OBSERVED */
    public static final TextPattern VISITOR = TextPattern.anchored("chat.everyday.hoppity_visitor", "[NPC] Hoppity:",
            "^\\[NPC\\] Hoppity: Simply exquisite.*$",
            "[NPC] Hoppity: Simply exquisite! I don't think I'll ever get tired of chocolate.");

    /** Source: SkyHanni HoppityEggsManager.kt rabbit.found.new; OBSERVED */
    public static final TextPattern NEW = TextPattern.anchored("chat.everyday.hoppity_new", "NEW RABBIT!",
            "^NEW RABBIT! (?:(?:\\+(?<chocolate>[0-9][0-9,]*) (?:\\p{Co} *)?Chocolate and )?\\+(?<multiplier>[0-9]+(?:\\.[0-9]+)?)x (?:\\p{Co} *)?Chocolate per second!|(?<other>.+))$",
            "NEW RABBIT! +2 Chocolate and +0.003x Chocolate per second!",
            "NEW RABBIT! +0.02x Chocolate per second!",
            "NEW RABBIT! Your Time Tower charge time is now 7h!");

    /** A page of Hoppity's Collection. Source: SkyHanni HoppityCollectionStats.kt page.current; OBSERVED */
    public static final TextPattern COLLECTION_TITLE = TextPattern.anchored("menu.everyday.hoppity_collection_title",
            "Hoppity's Collection", "(?:\\((?<page>\\d+)/(?<pages>\\d+)\\) )?Hoppity's Collection",
            "(1/17) Hoppity's Collection", "(12/17) Hoppity's Collection", "Hoppity's Collection");

    /** What a rabbit still asks for. Source: SkyHanni HoppityCollectionStats.kt rabbit.requirement.notmet.amount; OBSERVED */
    public static final TextPattern REQUIREMENT = TextPattern.anchored("menu.everyday.hoppity_requirement", "Requirement",
            "\\s*✖ Requirement (?<found>[0-9][0-9,]*)/(?<needed>[0-9][0-9,]*)\\s*",
            "✖ Requirement 0/15", "✖ Requirement 6/20", "✖ Requirement 651/1,000");

    /** Source: SkyHanni HoppityCollectionStats.kt rabbit.requirement.met; OBSERVED */
    public static final TextPattern REQUIREMENT_MET = TextPattern.anchored("menu.hoppity.requirement_met", "Requirement",
            "\\s*✔ Requirement\\s*", "✔ Requirement");

    /** The lines below a requirement, joined. Source: SkyHanni HoppityCollectionStats.kt rabbit.requirement.location; OBSERVED */
    public static final TextPattern EGG_LOCATIONS = TextPattern.anchored("world.egg_places.island", "unique egg locations",
            "Find (?<needed>\\d+) unique egg locations in (?:the )?(?<island>[^.]+)\\..*",
            "Find 15 unique egg locations in the Deep Caverns.");

    /** Source: SkyHanni CFBarnManager.kt rabbit.crushed; OBSERVED */
    public static final TextPattern CRUSHED = TextPattern.anchored("chat.everyday.hoppity_crushed", "BARN FULL!",
            "^BARN FULL! (?<name>.+) got crushed! \\+(?<amount>[0-9][0-9,]*) (?:\\p{Co} *)?Chocolate$",
            "BARN FULL! Arnie got crushed! +1,234 Chocolate",
            "BARN FULL! Olivette got crushed! +290,241 Chocolate");

    /**
     * Shares go out in public chat: a SkyBlock level, a profile emblem and ranks can stand before the name, a guild
     * rank or badge after it. Source: SkyHanni PlayerChatManager.kt global, privateislandrank, guild.
     */
    private static final String FROM = "(?:(?:Party|Guild|Co-op|All) > )?(?:(?:\\[[^\\]]+]|[^\\w\\s:\\[]{1,2}) )*"
            + "(?<sender>\\w{1,16})(?: (?:\\[[^\\]]+]|[^\\w\\s:\\[]))?: ";

    /** Source: SkyHanni HoppityEggsManager.kt egg.spawned and ChatFilter.kt hoppity-egg-appear; OBSERVED. */
    public static final TextPattern SPAWN = TextPattern.anchored("chat.hoppity.egg_spawned",
            "HOPPITY'S HUNT ", "HOPPITY'S HUNT A Chocolate " + MEAL + " Egg has appeared!",
            "HOPPITY'S HUNT A Chocolate Lunch Egg has appeared!",
            "HOPPITY'S HUNT A Chocolate Déjeune Egg has appeared!",
            "HOPPITY'S HUNT A Chocolate Dinner Egg has appeared!",
            "HOPPITY'S HUNT A Chocolate Déjeuner Egg has appeared!",
            "HOPPITY'S HUNT A Chocolate Brunch Egg has appeared!");

    /** Source: SkyHanni HoppityEggsManager.kt egg.found; OBSERVED. */
    public static final TextPattern FOUND = TextPattern.anchored("chat.hoppity.egg_found",
            "HOPPITY'S HUNT ", "HOPPITY'S HUNT You found a Chocolate " + MEAL + " Egg (?<note>.+)!",
            "HOPPITY'S HUNT You found a Chocolate Lunch Egg on a ledge next to the stairs up!",
            "HOPPITY'S HUNT You found a Chocolate Dinner Egg behind Emissary Sisko!",
            "HOPPITY'S HUNT You found a Chocolate Lunch Egg near the Diamond Essence Shop!",
            "HOPPITY'S HUNT You found a Chocolate Brunch Egg on a lower platform!",
            "HOPPITY'S HUNT You found a Chocolate Déjeuner Egg on the arms of the Amethyst statue!",
            "HOPPITY'S HUNT You found a Chocolate Supper Egg underneath the stairwell!");

    /** Source: SkyHanni HoppityEggsManager.kt egg.alreadycollected; OBSERVED. */
    public static final TextPattern ALREADY = TextPattern.anchored("chat.hoppity.egg_already",
            "You have already collected this Chocolate ", "You have already collected this Chocolate " + MEAL + " Egg! Try again when it respawns!",
            "You have already collected this Chocolate Breakfast Egg! Try again when it respawns!",
            "You have already collected this Chocolate Déjeune Egg! Try again when it respawns!");

    /** Source: SkyHanni HoppityEggsManager.kt egg.noneleft; OBSERVED. */
    public static final TextPattern NONE = TextPattern.anchored("chat.hoppity.no_eggs",
            "There are no hidden Chocolate Rabbit Eggs nearby! Try again later!", "There are no hidden Chocolate Rabbit Eggs nearby! Try again later!",
            "There are no hidden Chocolate Rabbit Eggs nearby! Try again later!");

    /** Source: SkyHanni HoppityEggsManager.kt egg.notevent; OBSERVED. */
    public static final TextPattern OFF = TextPattern.anchored("chat.hoppity.not_event",
            "This only works during Hoppity's Hunt!", "This only works during Hoppity's Hunt!",
            "This only works during Hoppity's Hunt!");

    /** Source: SkyHanni ChatFilter.kt hoppity-begin; OBSERVED. */
    public static final TextPattern BEGIN = TextPattern.anchored("chat.hoppity.hunt_begun",
            "Hoppity's Hunt has begun! Help Hoppity find his Chocolate Rabbit Eggs across SkyBlock each day during the Spring!", "Hoppity's Hunt has begun! Help Hoppity find his Chocolate Rabbit Eggs across SkyBlock each day during the Spring!",
            "Hoppity's Hunt has begun! Help Hoppity find his Chocolate Rabbit Eggs across SkyBlock each day during the Spring!");

    /** Source: SkyHanni HoppityEggsShared.kt egg.shared; OBSERVED. */
    public static final TextPattern HANNI = TextPattern.anchored("chat.hoppity.egg_shared_skyhanni",
            "[SkyHanni]", FROM + "\\[SkyHanni] " + MEAL + " Chocolate Egg located at x: (?<x>-?\\d{1,9}), y: (?<y>-?\\d{1,9}), z: (?<z>-?\\d{1,9})(?: \\((?<note>.*)\\))?",
            "CalMWolfs: [SkyHanni] Breakfast Chocolate Egg located at x: 142, y: 71, z: -453",
            "CalMWolfs: [SkyHanni] Breakfast Chocolate Egg located at x: 142, y: 71, z: -453 (hidden note)",
            "[264] ♫ [MVP+] Player1: [SkyHanni] Lunch Chocolate Egg located at x: 142, y: 71, z: -453 (on a lower platform)",
            "Party > [MVP+] CalMWolfs: [SkyHanni] Breakfast Chocolate Egg located at x: 142, y: 71, z: -453",
            "Guild > CalMWolfs: [SkyHanni] Breakfast Chocolate Egg located at x: 142, y: 71, z: -453");

    /** Source: Skyblocker EggFinder.java shareLocation, which writes this line itself; OBSERVED. */
    public static final TextPattern BLOCKER = TextPattern.anchored("chat.hoppity.egg_shared_skyblocker",
            "[Skyblocker]", FROM + "\\[Skyblocker] Chocolate " + MEAL + " Egg found at (?<x>-?\\d{1,9}), (?<y>-?\\d{1,9}), (?<z>-?\\d{1,9})",
            "Name: [Skyblocker] Chocolate Lunch Egg found at 12, 70, -40");
}
