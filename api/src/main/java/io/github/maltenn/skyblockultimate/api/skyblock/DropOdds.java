package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a drop chance means for the player: with their Magic Find, and in kills. The one place for this math and its
 * words; docs/drop-chances.md has the sources. Chances are fractions from 0 to 1.
 *
 * <p>Since patch 0.27.3 (2026-11-17) a mob drops {@code base × (1 + Magic Find / 100)} copies on average, up to 500
 * Magic Find. A whole copy is certain, the rest is the chance of one more.
 */
@Experimental
public final class DropOdds {
    /** More Magic Find does nothing since patch 0.27.3; before that it was 900. */
    public static final double MAGIC_FIND_CAP = 500;
    /** The feature that says whether pages show the player's own chances. Off, they show the base chance. */
    public static final Setting<Boolean> SHOWN = Setting.toggle("everyday.drop_odds.enabled", true);
    /** Below this many kills nobody learns anything from what other players would have. */
    public static final long ENOUGH_KILLS = 10;

    /** What decides a drop besides its base chance. */
    @Experimental
    public enum Luck {
        /** Magic Find counts. */
        MAGIC_FIND,
        /** Magic Find counts, and an RNG meter for the drop the player picked: show it separately. */
        METER,
        /** Magic Find is known not to count. */
        IGNORED,
        /** Something else decides, or nobody knows: only the base chance can be said. */
        UNKNOWN
    }

    /** Kills of the player by {@link #counter}, written by the feature {@code everyday.drop_odds}. */
    public static final Id KILLS = Id.of("mob_kills");
    private static final Id SLAYER = Id.of("slayer");
    /** The slayer bosses, and what the slayer card calls them in {@code bosses_<word>_<tier>}. */
    private static final Map<String, String> SLAYERS = Map.of("revenant horror", "revenant", "tarantula broodfather", "tarantula",
            "sven packmaster", "sven", "voidgloom seraph", "voidgloom", "inferno demonlord", "inferno");
    /** The boss and the Slayer level it counts for, by the word of the level lines ({@link PlayerProgress#slayer}). */
    private static final Map<String, String> LINES = Map.of("revenant horror", "Zombie", "tarantula broodfather", "Spider",
            "sven packmaster", "Wolf", "voidgloom seraph", "Enderman", "inferno demonlord", "Blaze", "riftstalker bloodfiend", "Vampire");
    /** Opens Tier V, except in the Rift; no drop asks for more. docs/game/guides/slayers.md, docs/game/combat-slayers.md. */
    private static final int TOP_LEVEL = 7, VAMPIRE_LEVEL = 5;
    private static final List<String> TIERS = List.of("", "i", "ii", "iii", "iv", "v");
    /** Every drop but dyes; docs/game/guides/magic-find-pet-growth.md, "What it does not touch". */
    private static final Set<String> IMMUNE = Set.of("bladesoul", "ashfang", "barbarian duke x", "mage outlaw", "magma boss",
            "revenant sycophant", "revenant champion", "deformed revenant", "atoned champion", "atoned revenant",
            "tarantula vermin", "tarantula beast", "mutant tarantula", "pack enforcer", "sven follower", "sven alpha",
            "voidling devotee", "voidling radical", "voidcrazed maniac", "flare demon", "kindleheart demon", "burningsoul demon");
    private static final Set<String> SINGLES = Set.of("special zealot/SUMMONING_EYE", "vanquisher/CORRUPTED_NETHER_STAR",
            "vanquisher/NETHER_STAR", "arachne/ESSENCE_SPIDER", "arachne/DARK_QUEENS_SOUL_DROP", "broodmother/SPIDER_TALISMAN");
    /** Places with luck of their own: score and chests, the Rift's own stats, Overbloom. */
    private static final Set<String> OTHER_PLACES = Set.of("", "The Catacombs", "The Rift", "Garden");

    private DropOdds() {}

    /**
     * @param mob its name as in our tables, {@code Revenant Horror V}
     * @param place its island as in our tables, empty when unknown
     * @param item the SkyBlock id of the drop
     */
    public static Luck luck(String mob, String place, String item) {
        String name = mob.toLowerCase(Locale.ROOT);
        int tier = tier(name);
        // Dyes have years and boosts of their own (/sbu dyes); shards outside a slayer boss follow Hunting Fortune.
        if (OTHER_PLACES.contains(place) || item.startsWith("DYE_") || item.startsWith("SHARD_") && tier == 0) return Luck.UNKNOWN;
        // Picked from a list by weight, or no mob at all.
        if (name.endsWith(" gift") || name.endsWith(" corpse") || name.endsWith(" ender dragon") || name.equals("shiny pig")) return Luck.UNKNOWN;
        if (IMMUNE.contains(name) || SINGLES.contains(name + "/" + item) || item.equals("RUNEBOOK")) return Luck.IGNORED;
        // The meter fills from Tier III on.
        return tier >= 3 ? Luck.METER : Luck.MAGIC_FIND;
    }

    public static final String METER_EXCLUDED = "The RNG meter is not counted";

    /** Separate from the chance, even for drops whose Magic Find rules are unknown (dyes and the Rift). */
    public static Optional<String> meter(Values values, String mob, String id, String name) {
        String boss = mob.toLowerCase(Locale.ROOT);
        if (tier(boss, LINES) < 3) return Optional.empty();
        return values.get(RngMeter.current(line(boss).toLowerCase(Locale.ROOT)))
                .filter(m -> m.goal() > 0 && m.xp() >= 0 && m.chosen(id, name))
                .map(DropOdds::meterLine);
    }

    private static String meterLine(RngMeter meter) {
        if (meter.xp() >= meter.goal()) return "RNG meter full, guaranteed on the next boss that can drop it";
        String line = "RNG meter " + Math.min(99, (int) meter.percent()) + "%";
        long left = meter.bossesLeft();
        if (left < 1) return line;
        return line + String.format(Locale.ROOT, ", full in about %,d %s like your last", left, left == 1 ? "boss" : "bosses");
    }

    /** Of a slayer boss, 0 for any other mob. */
    private static int tier(String name) { return tier(name, SLAYERS); }

    private static int tier(String name, Map<String, String> bosses) {
        int space = name.lastIndexOf(' ');
        return space > 0 && bosses.containsKey(name.substring(0, space)) ? Math.max(0, TIERS.indexOf(name.substring(space + 1))) : 0;
    }

    private static String line(String name) { return LINES.get(name.substring(0, name.lastIndexOf(' '))); }

    /**
     * {@code Needs Zombie Slayer 7} for a slayer tier that is not open to everybody. Empty for any other mob, and once the
     * player is known to have the level.
     */
    public static String needs(String mob, PlayerProgress progress) {
        String name = mob.toLowerCase(Locale.ROOT);
        if (tier(name, LINES) < 5 || line(name).equals("Vampire")) return "";
        return progress.slayer(line(name)).orElse(0) >= TOP_LEVEL ? "" : "Needs " + line(name) + " Slayer " + TOP_LEVEL;
    }

    /** Whether {@link #needs} asks for a level the player is known not to have. */
    public static boolean locked(String mob, PlayerProgress progress) {
        return !needs(mob, progress).isEmpty() && progress.slayer(line(mob.toLowerCase(Locale.ROOT))).isPresent();
    }

    /**
     * Whether this slayer boss may hold back drops from the player: many ask for a Slayer level, and our tables do not say
     * which. No drop asks for more than the highest of them.
     */
    public static boolean heldBack(String mob, PlayerProgress progress) {
        String name = mob.toLowerCase(Locale.ROOT);
        if (tier(name, LINES) == 0) return false;
        return progress.slayer(line(name)).orElse(0) < (line(name).equals("Vampire") ? VAMPIRE_LEVEL : TOP_LEVEL);
    }

    /**
     * What a slayer drop asks for, {@code From Tier V, needs Zombie Slayer 7} or {@code From Tier IV, may need a Slayer level}.
     * Empty when every tier has it, when it comes from another mob too, and for everything else.
     *
     * @param mobs every mob that drops it, as in our tables
     */
    public static String from(Collection<String> mobs, PlayerProgress progress) {
        String lowest = "";
        int least = TIERS.size();
        for (String mob : mobs) {
            int tier = tier(mob.toLowerCase(Locale.ROOT), LINES);
            if (tier == 0) return "";
            if (tier >= least) continue;
            least = tier;
            lowest = mob;
        }
        if (lowest.isEmpty() || least == 1) return "";
        String needs = needs(lowest, progress);
        return "From Tier " + TIERS.get(least).toUpperCase(Locale.ROOT) + (!needs.isEmpty() ? ", n" + needs.substring(1)
                : heldBack(lowest, progress) ? ", may need a Slayer level" : "");
    }

    /** What a mob of our tables is counted as in {@link #KILLS}: {@code stridersurfer} for "Stridersurfer (Sea Creature)". */
    public static String counter(String mob) {
        int note = mob.indexOf(" (");
        return (note > 0 ? mob.substring(0, note) : mob).strip().toLowerCase(Locale.ROOT);
    }

    /** How many of a mob the player kills in an hour this session, 0 while too few were counted to say. */
    public static double pace(Trackers trackers, String mob) {
        String name = mob.toLowerCase(Locale.ROOT);
        int tier = tier(name);
        var tracker = trackers.tracker(tier > 0 ? SLAYER : KILLS);
        String counter = tier > 0 ? "bosses_" + SLAYERS.get(name.substring(0, name.lastIndexOf(' '))) + "_" + tier : counter(mob);
        return tracker.session(counter) < (tier > 0 ? 3 : ENOUGH_KILLS) ? 0 : tracker.perHour(counter);
    }

    /** 2.5 for 150 Magic Find. */
    public static double factor(double magicFind) {
        return 1 + Math.clamp(magicFind, 0, MAGIC_FIND_CAP) / 100;
    }

    /** Copies per kill on average, more than 1 when some are certain. */
    public static double copies(double base, double magicFind) {
        return base * factor(magicFind);
    }

    /** The chance of at least one. */
    public static double chance(double base, double magicFind) {
        return Math.min(1, copies(base, magicFind));
    }

    /** The chance that so many tries brought none. */
    public static double none(double chance, double tries) {
        return Math.pow(1 - chance, tries);
    }

    /** After how many tries that share of players has one. */
    public static long tries(double chance, double share) {
        if (chance <= 0) return Long.MAX_VALUE;
        return chance >= 1 ? 1 : Math.max(1, (long) Math.ceil(Math.log1p(-share) / Math.log1p(-chance) - 1e-9));
    }

    /** {@code 1 in 1,639}, or {@code 26%} for what drops often. */
    public static String odds(double chance) {
        return chance >= .1 ? Math.round(100 * chance) + "%" : "1 in " + number(1 / chance);
    }

    /** {@code 1 in 390 to 640} for an item that several mobs drop, {@code 2.6 times} for what is certain. */
    public static String range(double lowest, double highest, double magicFind) {
        double low = copies(lowest, magicFind);
        double high = copies(highest, magicFind);
        if (low >= 1) return String.format(Locale.ROOT, "%.1f", low).replace(".0", "") + " times";
        if (odds(low).equals(odds(high))) return odds(low);
        return high < .1 ? odds(high) + " to " + number(1 / low) : odds(low) + " or better";
    }

    /** {@code About 1 in 640 with your 156 Magic Find}. */
    public static String yours(double lowest, double highest, double magicFind) {
        return "About " + range(lowest, highest, magicFind) + with(magicFind);
    }

    /** {@code +25 Magic Find saves about 4 kills}, on the way to one on average. Empty when it saves none. */
    public static String more(double base, double magicFind, int extra) {
        double now = copies(base, magicFind);
        double saved = 1 / now - 1 / copies(base, magicFind + extra);
        if (now >= .2 || saved < 1) return "";
        long kills = Math.round(saved);
        return "+" + extra + " Magic Find saves about " + number(kills) + (kills == 1 ? " kill" : " kills");
    }

    /** {@code One in about 2h 10m at your pace}. Empty without a pace, or when it takes no time worth saying. */
    public static String time(double chance, double perHour) {
        if (chance <= 0 || chance >= .2 || perHour <= 0) return "";
        long minutes = Math.round(60 / (chance * perHour));
        if (minutes < 1) return "";
        return "One in about " + (minutes < 60 ? minutes + "m" : minutes < 600 ? minutes / 60 + "h " + minutes % 60 + "m"
                : number(minutes / 60.0) + "h") + " at your pace";
    }

    /** {@code with your 156 Magic Find}, with a space in front. */
    public static String with(double magicFind) {
        return " with your " + number(magicFind) + " Magic Find";
    }

    /** {@code 50% after 444 kills, 90% after 1,473}. Empty for what drops often anyway. */
    public static String milestones(double chance, String tries) {
        if (chance <= 0 || chance >= .2) return "";
        return "50% after " + number(tries(chance, .5)) + " " + tries + ", 90% after " + number(tries(chance, .9));
    }

    /**
     * {@code 412 kills · about 48% would have it by now}. The kills were not all made with the Magic Find of today, so
     * this is never exact. Empty when it says nothing yet.
     *
     * @param none the chance that nobody would have it, see {@link #none}
     */
    public static String byNow(long kills, double none) {
        long percent = Math.round(100 * (1 - none));
        if (kills < ENOUGH_KILLS || percent < 1) return "";
        return number(kills) + " kills · " + (percent > 99 ? "over 99" : "about " + percent) + "% would have it by now";
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%,d", Math.round(value));
    }
}
