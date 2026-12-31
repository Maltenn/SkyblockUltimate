package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/**
 * Keys of the core SkyBlock values, readable through {@code Values} by features, custom HUD
 * widgets and rules. Except for network values, each is present only while the player is on SkyBlock and the game shows it.
 *
 * <p>Where a value comes from is listed in docs/game-state.md, together with the exact text it is
 * read from and whether that text has been confirmed in a live recording.
 */
@Experimental
public final class SkyblockValues {
    /** Present and true only when the Hypixel location packet names Limbo. */
    @Experimental
    public static final ValueKey<Boolean> LIMBO = ValueKey.of("hypixel.limbo", Boolean.class);

    /**
     * The kind of Hypixel lobby the player is in, from the location packet's lobby name without its number: {@code lobby}
     * for the main lobby, {@code bedwarslobby}, {@code swlobby} and so on. Absent in games, in Limbo and on SkyBlock.
     */
    @Experimental
    public static final ValueKey<String> LOBBY = ValueKey.of("hypixel.lobby", String.class);

    /** On Hypixel from hello to disconnect, even outside SkyBlock. The sidebar can also confirm Alpha. */
    public static final ValueKey<Boolean> ALPHA = ValueKey.of("skyblock.alpha", Boolean.class);
    /** Lowercase Hypixel environment from hello to disconnect, including time outside SkyBlock. */
    public static final ValueKey<String> ENVIRONMENT = ValueKey.of("skyblock.environment", String.class);

    /** Absent until the current world's sidebar title is known. */
    public static final ValueKey<Boolean> GUEST = ValueKey.of("skyblock.guest", Boolean.class);

    /** The island id from the Hypixel Mod API, such as {@code hub} or {@code garden}. */
    public static final ValueKey<String> ISLAND = ValueKey.of("skyblock.island", String.class);

    /** Measured by fishing.air. LOW_AIR is absent when the feature is off, false between warnings. */
    public static final ValueKey<Long> AIR_SECONDS = ValueKey.of("fishing.air_seconds", Long.class);
    public static final ValueKey<Boolean> LOW_AIR = ValueKey.of("fishing.low_air", Boolean.class);
    /** Whether the player's body is in water, on every SkyBlock island. Absent when everyday.in_water is off. */
    @Experimental
    public static final ValueKey<Boolean> IN_WATER = ValueKey.of("player.in_water", Boolean.class);

    // From the sidebar.

    /** Coins in the purse, whole coins. */
    public static final ValueKey<Long> PURSE = ValueKey.of("skyblock.purse", Long.class);
    /** Bits available. */
    public static final ValueKey<Long> BITS = ValueKey.of("skyblock.bits", Long.class);
    /** Name of the area inside the island as the sidebar shows it, for example {@code Village}. */
    public static final ValueKey<String> AREA = ValueKey.of("skyblock.area", String.class);
    /** Day of the SkyBlock year, from the sidebar's date line. */
    public static final ValueKey<SkyblockDate> DATE = ValueKey.of("skyblock.date", SkyblockDate.class);
    /** SkyBlock time of day as shown, for example {@code 10:40pm}. */
    public static final ValueKey<String> TIME = ValueKey.of("skyblock.time", String.class);
    /** Whether the latest sidebar contains a clock. TIME itself survives sidebar flicker. */
    public static final ValueKey<Boolean> TIME_VISIBLE = ValueKey.of("skyblock.time_visible", Boolean.class);
    /** Server id from the sidebar's first line, for example {@code m1A}. */
    public static final ValueKey<String> SERVER = ValueKey.of("skyblock.server", String.class);
    /** Layout of the Glacite Mineshaft you are in, as the sidebar writes it after the server id: {@code JASP_1}. */
    @Experimental
    public static final ValueKey<String> MINESHAFT_LAYOUT = ValueKey.of("skyblock.mineshaft_layout", String.class);
    /** The current objective text under the sidebar's {@code Objective} header. */
    public static final ValueKey<String> OBJECTIVE = ValueKey.of("skyblock.objective", String.class);
    /** Profile game mode shown in the sidebar: {@code Ironman}, {@code Stranded} or {@code Bingo}; absent on a normal profile. */
    public static final ValueKey<String> PROFILE_MODE = ValueKey.of("skyblock.profile_mode", String.class);
    /** Garden Brass. */
    public static final ValueKey<Long> BRASS = ValueKey.of("skyblock.brass", Long.class);
    /** Legacy Garden currency key for existing widgets. */
    public static final ValueKey<Long> COPPER = ValueKey.of("skyblock.copper", Long.class);
    /** Sowdust, the Garden's currency for upgrading Garden Chips. */
    public static final ValueKey<Long> SOWDUST = ValueKey.of("skyblock.sowdust", Long.class);
    /** Rift motes with the fractional balance shown in game. */
    public static final ValueKey<Double> MOTES_EXACT = ValueKey.of("skyblock.motes_exact", Double.class);
    /** Whole Rift motes for existing widgets. */
    public static final ValueKey<Long> MOTES = ValueKey.of("skyblock.motes", Long.class);
    /** North Stars (Season of Jerry). */
    public static final ValueKey<Long> NORTH_STARS = ValueKey.of("skyblock.north_stars", Long.class);

    // From the tab list.

    /** Island name as the tab list shows it, for example {@code Hub} or {@code Dungeon Hub}. */
    public static final ValueKey<String> TAB_AREA = ValueKey.of("skyblock.tab.area", String.class);
    /** Profile name, for example {@code Banana}. Also read from chat when joining. */
    public static final ValueKey<String> PROFILE = ValueKey.of("skyblock.profile", String.class);
    /**
     * Profile UUID from chat, published as {@code alpha-<uuid>} on Alpha. A second account on this computer that plays
     * in the same co-op as the first gets a key of its own ({@link Profiles#member}).
     */
    public static final ValueKey<String> PROFILE_ID = ValueKey.of("skyblock.profile_id", String.class);
    /**
     * Whether other members play on this profile too, from the line at joining. Absent when that line does not tell, as
     * on an Ironman profile.
     */
    @Experimental
    public static final ValueKey<Boolean> COOP = ValueKey.of("skyblock.coop", Boolean.class);
    /** SkyBlock level. */
    public static final ValueKey<Long> SKYBLOCK_LEVEL = ValueKey.of("skyblock.level", Long.class);
    /** Gems. */
    public static final ValueKey<Long> GEMS = ValueKey.of("skyblock.gems", Long.class);
    /** Fairy souls found on the island the tab list is from (live: 80 of 81 in the Hub), not in all of SkyBlock. */
    public static final ValueKey<Long> FAIRY_SOULS = ValueKey.of("skyblock.fairy_souls", Long.class);
    /** Bank balance as the tab list shows it, often abbreviated, for example {@code 1.2B}. */
    public static final ValueKey<String> BANK = ValueKey.of("skyblock.bank", String.class);
    /** The player's own account beside a co-op's {@link #BANK}, as the tab list shows it. Absent without a second amount. */
    @Experimental
    public static final ValueKey<String> PERSONAL_BANK = ValueKey.of("skyblock.personal_bank", String.class);

    // From the action bar.
    /** Number of stacks shown for the active armor bonus. */
    public static final ValueKey<Long> ARMOR_STACKS = ValueKey.of("skyblock.armor_stacks", Long.class);
    /** Armor bonus glyph paired with {@link #ARMOR_STACKS}. */
    public static final ValueKey<String> ARMOR_STACK_SYMBOL = ValueKey.of("skyblock.armor_stack_symbol", String.class);
    /** Rift seconds remaining on the latest readable bar. */
    public static final ValueKey<Long> RIFT_SECONDS = ValueKey.of("skyblock.rift_seconds", Long.class);
    /** Secrets found in the dungeon room you are in, by anyone, while the action bar shows them. */
    public static final ValueKey<Long> ROOM_SECRETS_FOUND = ValueKey.of("skyblock.room_secrets_found", Long.class);
    /** All secrets of the dungeon room you are in, beside {@link #ROOM_SECRETS_FOUND}. */
    public static final ValueKey<Long> ROOM_SECRETS_TOTAL = ValueKey.of("skyblock.room_secrets_total", Long.class);
    /** Title-cased race name while the timer is visible. */
    public static final ValueKey<String> RACE = ValueKey.of("skyblock.race", String.class);
    /** Elapsed milliseconds shown on the race timer. */
    public static final ValueKey<Long> RACE_MILLIS = ValueKey.of("skyblock.race_millis", Long.class);
    public static final ValueKey<Long> HEALTH = ValueKey.of("skyblock.health", Long.class);
    public static final ValueKey<Long> MAX_HEALTH = ValueKey.of("skyblock.max_health", Long.class);
    /** Current Vitality reported on the action bar. */
    public static final ValueKey<Long> VITALITY = ValueKey.of("skyblock.vitality", Long.class);
    /** Maximum Vitality paired with the current reading. */
    public static final ValueKey<Long> MAX_VITALITY = ValueKey.of("skyblock.max_vitality", Long.class);
    public static final ValueKey<Long> DEFENSE = ValueKey.of("skyblock.defense", Long.class);
    public static final ValueKey<Long> MANA = ValueKey.of("skyblock.mana", Long.class);
    public static final ValueKey<Long> MAX_MANA = ValueKey.of("skyblock.max_mana", Long.class);
    public static final ValueKey<Long> OVERFLOW_MANA = ValueKey.of("skyblock.overflow_mana", Long.class);
    // From menus.

    /** Type of the open SkyBlock menu, for example {@code bazaar}; absent while no known menu is open. */
    public static final ValueKey<String> MENU = ValueKey.of("skyblock.menu", String.class);

    // What the profile did before, from pages the player opened since the game started. Kept over a warp.

    /** SkyBlock XP tasks with their steps, from SkyBlock Leveling. */
    public static final ValueKey<XpTasks> XP_TASKS = ValueKey.of("skyblock.xp_tasks", XpTasks.class);

    /**
     * Island chapters and quests, task by task. Kept per profile; absent before the profile is known and while the feature
     * {@code world.quests} is off.
     */
    public static final ValueKey<ChapterProgress> CHAPTERS = ValueKey.of("skyblock.chapters", ChapterProgress.class);
    /** Unlocked and locked warps, from Fast Travel and its island pages. */
    public static final ValueKey<WarpAccess> WARP_ACCESS = ValueKey.of("skyblock.warp_access", WarpAccess.class);
    /** Dungeon boss and Kuudra counts, from Boss Collections. */
    public static final ValueKey<BossCollections> BOSS_COLLECTIONS =
            ValueKey.of("skyblock.boss_collections", BossCollections.class);
    /** Unique minions crafted, from Crafted Minions. */
    public static final ValueKey<Long> CRAFTED_MINIONS = ValueKey.of("skyblock.crafted_minions", Long.class);
    /** Minions that can be placed, from Crafted Minions. */
    public static final ValueKey<Long> MINION_LIMIT = ValueKey.of("skyblock.minion_limit", Long.class);

    /**
     * Tenths of a second since your fishing bobber settled in water or lava ({@code 123} is 12.3 s);
     * absent while no bobber is out.
     */
    public static final ValueKey<Long> BOBBER_TENTHS = ValueKey.of("fishing.bobber_tenths", Long.class);
    /** Liquid at first contact, absent in flight or without platform support. */
    public static final ValueKey<String> BOBBER_LIQUID = ValueKey.of("fishing.bobber_liquid", String.class);
    /** Positive time remaining on your bobber's countdown, absent at the bite. */
    public static final ValueKey<Long> BITE_COUNTDOWN_TENTHS = ValueKey.of("fishing.bite_countdown_tenths", Long.class);
    /** True while the {@code !!!} bite marker shows over your bobber. */
    public static final ValueKey<Boolean> BITE = ValueKey.of("fishing.bite", Boolean.class);

    // From the player.

    /**
     * The SkyBlock item in the main hand, read again whenever it changes (a farming tool's counter
     * included); absent for an empty hand or a plain Minecraft item.
     */
    public static final ValueKey<SkyblockItem> HELD_ITEM = ValueKey.of("skyblock.held_item", SkyblockItem.class);

    /**
     * Worn SkyBlock item in the helmet slot, set when the item changes; absent for empty or vanilla
     * stacks and when the slot cannot be read. The other three armor slots work the same.
     */
    public static final ValueKey<SkyblockItem> ARMOR_HELMET =
            ValueKey.of("skyblock.armor_helmet", SkyblockItem.class);

    /** Worn SkyBlock item in the chestplate slot, absent for empty or vanilla stacks. */
    public static final ValueKey<SkyblockItem> ARMOR_CHESTPLATE =
            ValueKey.of("skyblock.armor_chestplate", SkyblockItem.class);

    /** Worn SkyBlock item in the leggings slot, absent for empty or vanilla stacks. */
    public static final ValueKey<SkyblockItem> ARMOR_LEGGINGS =
            ValueKey.of("skyblock.armor_leggings", SkyblockItem.class);

    /** Worn SkyBlock item in the boots slot, absent for empty or vanilla stacks. */
    public static final ValueKey<SkyblockItem> ARMOR_BOOTS =
            ValueKey.of("skyblock.armor_boots", SkyblockItem.class);

    /** SkyBlock item in the ninth hotbar slot, absent for an empty or vanilla stack. */
    public static final ValueKey<SkyblockItem> QUIVER_ITEM = ValueKey.of("skyblock.quiver_item", SkyblockItem.class);

    private SkyblockValues() {
    }
}
