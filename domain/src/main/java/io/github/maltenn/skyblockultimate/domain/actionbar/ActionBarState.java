package io.github.maltenn.skyblockultimate.domain.actionbar;

import io.github.maltenn.skyblockultimate.api.skyblock.AbilityUsed;
import io.github.maltenn.skyblockultimate.api.skyblock.RagnarockCast;
import io.github.maltenn.skyblockultimate.api.skyblock.RiftTimeRepeated;
import io.github.maltenn.skyblockultimate.api.skyblock.SecretsShown;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.ComboBar;
import io.github.maltenn.skyblockultimate.api.skyblock.ComboBar.GeckoPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.TreasureDistance;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.regex.Matcher;

/**
 * Reads the action bar: health, defence and mana as values, and skill XP gains as
 * {@link SkillXpGained} events.
 *
 * <p>Since late 2026 Hypixel draws the stat icons with private-use glyphs from its resource pack
 * ({@code 5,580/5,205     924     747/747 400}); the patterns match the
 * glyphs, which the data repository can correct if they move. The bar is split into segments at
 * runs of two or more spaces and each segment is matched on its own. Hypixel repeats the bar about
 * twice a second, so a skill gain is reported only when its segment changes.
 */
public final class ActionBarState {
    private static final String LIVE = "live recording 2026-12-14 (testkit recordings/live)";

    /** Source: SkyHanni SunGeckoHelper.kt; OBSERVED */
    public static final TextPattern RIFT_COMBO = TextPattern.of("actionbar.rift_combo",
            "\\[[⬛⬜]{5} x(?<combo>\\d+) [⬛⬜]{5}\\]",
            "[⬛⬛⬛⬜⬜ x2 ⬜⬜⬜⬜⬜]", "[⬜⬜⬜⬜⬜ x1 ⬜⬜⬜⬜⬜]", "[⬛⬛⬛⬛⬛ x1 ⬛⬜⬜⬜⬜]",
            "[⬛⬛⬛⬛⬛ x1 ⬛⬛⬛⬜⬜]", "[⬛⬛⬛⬛⬛ x1 ⬛⬛⬜⬜⬜]", "[⬛⬛⬛⬛⬛ x2 ⬛⬛⬛⬜⬜]");

    /**
     * Found anywhere in the bar, because all three look for it so.
     * Source: Skyblocker Room.java, Odin ActionBarListener.kt, NoammAddons ActionBarParser.kt; OBSERVED
     */
    public static final TextPattern ROOM_SECRETS = TextPattern.of("actionbar.room_secrets",
            "(?<![\\d,./])(?<found>\\d{1,2})/(?<total>\\d{1,2}) Secrets", "0/1 Secrets", "3/7 Secrets", "6/10 Secrets");

    /** Source: SkyHanni MetalDetectorSolver.kt; OBSERVED */
    public static final TextPattern TREASURE = TextPattern.of(
            "actionbar.treasure_distance", "TREASURE: (?<distance>\\d+(?:\\.\\d?)?)m",
            "TREASURE: 79.2m", "TREASURE: 5.m", "TREASURE: 0.0m", "TREASURE: 5m");
    /** Source: live recording 2026-12-14 (U+E010 glyph); Skyblocker StatusBarTrackerTest.java (❤ form); VERIFIED */
    public static final TextPattern HEALTH = TextPattern.of(
            "actionbar.health",
            "(?<current>[\\d,]+)/(?<max>[\\d,]+)[❤\\x{e010}](?:\\+[\\d,]+[▁-█])?",
            "2484/2484❤+120▄", "934/1086❤", "5,580/5,205", "395/3,143");
    /** Source: live recording 2026-12-14 (U+E008 glyph); Skyblocker StatusBarTrackerTest.java (❈ form); VERIFIED */
    public static final TextPattern DEFENSE = TextPattern.of(
            "actionbar.defense",
            "(?<defense>[\\d,]+)[❈\\x{e008}](?: Defense)?",
            "159❈ Defense", "924", "173");
    /**
     * Current/max then U+E028, as Skyblocker StatusBarTracker.java VITALITY_STATUS reads it; the live
     * recording of 2026-12-14 shows {@code 138/138} with the glyph in every bar.
     * Source: live recording 2026-12-14; Skyblocker StatusBarTracker.java; VERIFIED
     */
    public static final TextPattern VITALITY = TextPattern.of("actionbar.vitality",
            "(?<current>[\\d,]+)/(?<max>[\\d,]+)\\x{e028}", "85/100\uE028", "1,250/2,500\uE028", "0/100\uE028", "138/138\uE028");
    /** Source: live recording 2026-12-14 (U+E003 and U+E017 glyphs); Skyblocker StatusBarTrackerTest.java; VERIFIED */
    public static final TextPattern MANA = TextPattern.of(
            "actionbar.mana",
            "(?<current>[\\d,]+)/(?<max>[\\d,]+)[✎\\x{e003}](?: ?Mana| ?(?<overflow>[\\d,]+)[ʬ\\x{e017}])?",
            "562/516✎Mana", "562/516✎ Mana", "548/548✎ 200ʬ", "747/747 400", "568/568");
    /** Source: SkyHanni ArmorStackDisplay.kt; OBSERVED */
    public static final TextPattern ARMOR_STACK = TextPattern.of("actionbar.armor_stack",
            "(?<count>[0-9]{1,3})(?<symbol>[ᝐ⁑҉Ѫ⚶])", "10ᝐ", "5ᝐ", "3⁑", "7Ѫ", "1҉", "2⚶");
    /**
     * Pending a glyph-bar recording: the mana icon may follow or replace the word.
     * Source: Skyblocker StatusBarTracker.java, StatusBarTrackerTest.java; OBSERVED
     */
    public static final TextPattern ABILITY_USED = TextPattern.of("actionbar.ability_used",
            "-(?<mana>[\\d,]+)(?: Mana(?: ?\\x{e003})?| ?\\x{e003}) \\((?<ability>[^)]{1,40})\\)",
            "-20 Mana (Instant Transmission)", "-48 Mana (Rapid-fire)", "-56 Mana (Instant Heal)",
            "-24 Mana (Instant Transmission)", "-300 Mana (Wither Impact)", "-24\uE003 (Instant Transmission)");
    /** Source: SkyHanni ActionBarStatsData.kt, Skyblocker SkyblockXpMessages.java; live recording 2026-12-14 (Pet Score); VERIFIED */
    public static final TextPattern SKYBLOCK_XP = TextPattern.of(
            "actionbar.skyblock_xp",
            "\\+(?<gained>\\d{1,3}(?:,\\d{3}){1,2}|\\d{1,9}) SkyBlock XP"
                    + "(?: \\((?<reason>(?!\\d+/\\d+\\))[^()]{1,128})\\))?"
                    + "(?: \\((?<progress>\\d{1,9})/(?<needed>\\d{1,9})\\))?",
            "+3 SkyBlock XP (Collections) (100/100)", "+5 SkyBlock XP (Fairy Souls) (45/100)", "+1,000 SkyBlock XP (Collections) (0/100)",
            "+2 SkyBlock XP (Pet Score)", "+1 SkyBlock XP (9/100)", "+6 SkyBlock XP (Pet Score) (20/100)");
    /** Source: live recording 2026-12-14; SkyHanni SkillApi.kt, Skyblocker StatusBarTrackerTest.java; VERIFIED */
    public static final TextPattern SKILL_XP = TextPattern.of(
            "actionbar.skill_xp",
            "\\+(?<gained>[\\d,.]+) (?<skill>Farming|Mining|Combat|Foraging|Fishing|Enchanting|Alchemy|Taming"
                    + "|Carpentry|Runecrafting|Social|Hunting|Catacombs) \\((?:(?<progress>[\\d,.]+)/(?<needed>[\\d,.]+[kKmMbB]?)"
                    + "|(?<percent>[\\d.]+)%)\\)",
            "+1.1 Mining (48.39%)", "+10 Combat (123/1.5M)", "+12.5 Farming (1,234.5/50,000)", "+3 Mining (45.2%)", "+1,024 Combat (12,345/200,000)",
            "+6.3 Foraging (24/750)", "+207.2 Hunting (5,183,244/0)", "+14.9 Combat (720,909,385/0)", "+7.4 Farming (390,447,412/0)");

    /** Source: SkyblockTweaks ActionBarTransformer.java; a player's screenshot of 2026-12-28; OBSERVED */
    public static final TextPattern DRILL_FUEL = TextPattern.of("actionbar.drill_fuel",
            "(?<left>[\\d,.]+[kKmM]?)/(?<max>[\\d,.]+[kKmM]?) Drill Fuel",
            "2,345/10k Drill Fuel", "0/3,000 Drill Fuel", "12,000/100k Drill Fuel");

    /** What a skill or a kill gave, such as essence. Source: live recordings 2026-12-14 and 2026-12-29; VERIFIED */
    public static final TextPattern GAIN = TextPattern.of("actionbar.gain",
            "\\+[\\d,.]+ [A-Z][A-Za-z' ]{1,40}(?: \\([^()]{1,40}\\))?", "+12 Undead Essence", "+3 Wither Essence");

    /**
     * A number with only an icon behind it: the glyphs of Hypixel's own font, which name no stat.
     * Source: no reference, a player's screenshot of 2026-12-30 shows one; UNVERIFIED
     */
    public static final TextPattern BARE_STAT = TextPattern.of("actionbar.bare_stat",
            "[+-]?[\\d,.]+(?:/[\\d,.]+)? ?[\\x{e000}-\\x{f8ff}]", "10\uE050", "3/10\uE050");

    /** Source: Skyblocker StatusBarTracker.java, StatusBarTrackerTest.java; SkyHanni ActionBarStatsData.kt; OBSERVED */
    public static final TextPattern RIFT_TIME = TextPattern.of("actionbar.rift_time",
            "(?:(?<minutes>[\\d,]+)m ?)?(?<seconds>\\d+(?:,\\d{3})*)s[ф\\x{e020}](?: Left)?",
            "7m32s\uE020 Left", "45s\uE020 Left", "7m 32sф Left", "12m 0sф", "71m31sф Left", "1,000sф Left", "1,200sф Left");

    /**
     * The Ragnarock cast state; SkyHanni looks for these bold words anywhere in the bar.
     * Source: SkyHanni ItemAbilityCooldown.kt (CASTING IN, CASTING, CANCELLED); OBSERVED
     */
    public static final TextPattern RAGNAROCK = TextPattern.of("actionbar.ragnarock",
            "(?:.{0,32} )?(?<state>CASTING IN|CASTING|CANCELLED)(?:[ !:].{0,32})?",
            "CASTING IN 3s", "CASTING IN 1", "CASTING", "CANCELLED", "CANCELLED!");

    /** Source: SkyHanni DungeonsRaceGuide.kt (dungeon.race.active); OBSERVED */
    public static final TextPattern RACE = TextPattern.of("actionbar.race",
            "(?<race>[A-Z][A-Z' ]*?[A-Z]) RACE (?<time>(?:\\d+:)?\\d{1,2}:\\d{2}\\.\\d{3})",
            "PRECURSOR RUINS RACE 00:05.443");

    private static final List<TextPattern> SMALL = List.of(SKILL_XP, SKYBLOCK_XP, GAIN, DRILL_FUEL, ARMOR_STACK, ABILITY_USED);
    private static final List<TextPattern> OWN_PLACE = List.of(HEALTH, MANA, DEFENSE, VITALITY);

    private final PublishedValues values;
    private int missingSecrets = 3;
    private String lastRace = "";
    private int missingRace = 3;
    private long lastRift = -1;
    private int missingRift;
    private int missingVitality = 3;
    private int missingStacks = 3;
    private final SimpleEventBus events;
    private final PatternCatalog patterns;
    private String lastSkillSegment = "";
    private Runnable combatShown = () -> {};
    private String lastSkyblockSegment = "";
    private String lastAbilitySegment = "";
    private String lastRagnarock = "";

    public ActionBarState(PatternCatalog patterns, PublishedValues values, SimpleEventBus events) {
        this.patterns = Objects.requireNonNull(patterns);
        this.values = Objects.requireNonNull(values);
        this.events = Objects.requireNonNull(events);
        // Session readers share the fight catalogue. Standalone action-bar tools only need register().
        if (!patterns.contains(GeckoPatterns.HEADER.key())) {
            patterns.observed("SkyHanni SunGeckoHelper.kt", GeckoPatterns.HEADER,
                    GeckoPatterns.DIVIDER, GeckoPatterns.MENU, GeckoPatterns.MOB);
            patterns.observed("SkyHanni 9.8.0 ScoreboardPattern.kt", GeckoPatterns.DAMAGE);
            patterns.unverified(GeckoPatterns.MODIFIER);
        }
    }

    /** Runs for every action bar with Combat XP on it, also while the same gain stays on screen. */
    public void onCombatXp(Runnable shown) {
        combatShown = Objects.requireNonNull(shown);
    }

    public static void register(PatternCatalog catalog) {
        catalog.add(VITALITY, Confidence.VERIFIED, LIVE);
        catalog.observed("SkyHanni ItemAbilityCooldown.kt", RAGNAROCK);
        catalog.observed("SkyHanni ArmorStackDisplay.kt", ARMOR_STACK);
        catalog.observed("SkyHanni ActionBarStatsData.kt / Skyblocker SkyblockXpMessages.java", SKYBLOCK_XP);
        catalog.observed("Skyblocker StatusBarTracker.java, StatusBarTrackerTest.java", ABILITY_USED);
        catalog.observed("SkyHanni SunGeckoHelper.kt", RIFT_COMBO);
        catalog.observed("SkyHanni MetalDetectorSolver.kt", TREASURE);
        catalog.observed("Skyblocker Room.java, Odin ActionBarListener.kt, NoammAddons ActionBarParser.kt", ROOM_SECRETS);
        for (TextPattern pattern : List.of(HEALTH, DEFENSE, MANA, SKILL_XP)) {
            catalog.add(pattern, Confidence.VERIFIED, LIVE);
        }
        catalog.observed("Skyblocker StatusBarTracker.java, StatusBarTrackerTest.java", RIFT_TIME);
        catalog.observed("SkyHanni DungeonsRaceGuide.kt", RACE);
        catalog.observed("SkyblockTweaks ActionBarTransformer.java", DRILL_FUEL);
        catalog.add(GAIN, Confidence.VERIFIED, "live recordings 2026-12-14 and 2026-12-29 (testkit recordings/live)");
        catalog.unverified(BARE_STAT);
    }

    /** Reads one action bar text (plain, with Hypixel's glyphs). */
    public void accept(String plain) {
        accept(plain, "");
    }

    public void accept(String plain, String formatted) {
        int searchFrom = 0;
        boolean sawVitality = false;
        boolean sawStacks = false;
        boolean sawSkill = false;
        boolean sawSkyblock = false;
        boolean sawAbility = false;
        String ragnarock = "";
        boolean sawRace = false;
        boolean sawSecrets = false;
        long rift = -1;
        if (plain.contains(" Secrets")) {
            Matcher count = patterns.compiled(ROOM_SECRETS).matcher(plain);
            if (count.find()) {
                sawSecrets = true;
                setNumber(SkyblockValues.ROOM_SECRETS_FOUND, count.group("found"));
                setNumber(SkyblockValues.ROOM_SECRETS_TOTAL, count.group("total"));
                events.post(new SecretsShown(Integer.parseInt(count.group("found")), Integer.parseInt(count.group("total"))));
                plain = blank(plain, count);
            }
        }
        for (String segment : segments(plain)) {
            Matcher m;
            if ((m = match(HEALTH, segment)) != null) {
                setNumber(SkyblockValues.HEALTH, m.group("current"));
                setNumber(SkyblockValues.MAX_HEALTH, m.group("max"));
            } else if ((m = match(DEFENSE, segment)) != null) {
                setNumber(SkyblockValues.DEFENSE, m.group("defense"));
            } else if ((m = match(VITALITY, segment)) != null) {
                sawVitality = true;
                setNumber(SkyblockValues.VITALITY, m.group("current"));
                setNumber(SkyblockValues.MAX_VITALITY, m.group("max"));
            } else if ((m = match(MANA, segment)) != null) {
                setNumber(SkyblockValues.MANA, m.group("current"));
                setNumber(SkyblockValues.MAX_MANA, m.group("max"));
                String overflow = m.group("overflow");
                setNumber(SkyblockValues.OVERFLOW_MANA, overflow == null ? "0" : overflow);
            } else if ((m = match(ARMOR_STACK, segment)) != null) {
                sawStacks = true;
                values.set(SkyblockValues.ARMOR_STACK_SYMBOL, m.group("symbol"));
                setNumber(SkyblockValues.ARMOR_STACKS, m.group("count"));
            } else if ((segment.startsWith("[⬛") || segment.startsWith("[⬜"))
                    && (m = match(RIFT_COMBO, segment)) != null) {
                long combo = numberOr(m.group("combo"));
                int start = plain.indexOf(segment, searchFrom);
                searchFrom = start + segment.length();
                if (combo > 0 && combo <= Integer.MAX_VALUE) {
                    int filled = 0;
                    for (int i = 0; i < segment.length(); i++) if (segment.charAt(i) == '⬛') filled++;
                    events.post(new ComboBar((int) combo, filled, green(formatted, start), 10));
                }
            } else if ((m = match(TREASURE, segment)) != null) {
                events.post(new TreasureDistance(CleanText.amount(m.group("distance"))));
            } else if ((m = match(RACE, segment)) != null) {
                long millis = raceTime(m.group("time"));
                if (millis >= 0) {
                    sawRace = true;
                    String name = m.group("race");
                    if (!lastRace.equals(name)) {
                        StringBuilder title = new StringBuilder(name);
                        for (int i = 1; i < name.length(); i++)
                            if (name.charAt(i - 1) != ' ') title.setCharAt(i, Character.toLowerCase(name.charAt(i)));
                        values.clear(SkyblockValues.RACE_MILLIS);
                        values.set(SkyblockValues.RACE, title.toString());
                        lastRace = name;
                    }
                    values.set(SkyblockValues.RACE_MILLIS, millis);
                }
            } else if ((m = match(RIFT_TIME, segment)) != null) {
                long minutes = m.group("minutes") == null ? 0 : numberOr(m.group("minutes"));
                long seconds = numberOr(m.group("seconds"));
                if (minutes >= 0 && seconds >= 0 && minutes <= (Long.MAX_VALUE - seconds) / 60) {
                    rift = minutes * 60 + seconds;
                }
            } else if ((m = match(RAGNAROCK, segment)) != null) {
                ragnarock = m.group("state");
            } else if ((m = match(ABILITY_USED, segment)) != null) {
                sawAbility = true;
                if (!segment.equals(lastAbilitySegment)) {
                    lastAbilitySegment = segment;
                    long mana = numberOr(m.group("mana"));
                    if (mana >= 0) events.post(new AbilityUsed(m.group("ability"), mana));
                }
            } else if ((m = match(SKYBLOCK_XP, segment)) != null) {
                sawSkyblock = true;
                if (!segment.equals(lastSkyblockSegment)) {
                    lastSkyblockSegment = segment;
                    long gained = numberOr(m.group("gained"));
                    if (gained > 0) {
                        events.post(new SkyblockXpGained(gained, Objects.toString(m.group("reason"), ""),
                                optionalLong(m.group("progress")), optionalLong(m.group("needed"))));
                    }
                }
            } else if ((m = match(SKILL_XP, segment)) != null) {
                sawSkill = true;
                if (m.group("skill").equals("Combat")) combatShown.run();
                if (!segment.equals(lastSkillSegment)) {
                    lastSkillSegment = segment;
                    events.post(new SkillXpGained(m.group("skill"), CleanText.amount(m.group("gained")),
                            optional(m.group("progress")), optional(m.group("needed")), optional(m.group("percent"))));
                }
            }
        }
        if (sawVitality) {
            missingVitality = 0;
        } else if (missingVitality < 3 && ++missingVitality == 3) {
            values.withdraw(SkyblockValues.VITALITY);
            values.withdraw(SkyblockValues.MAX_VITALITY);
        }
        if (sawStacks) {
            missingStacks = 0;
        } else if (missingStacks < 3 && ++missingStacks == 3) {
            values.withdraw(SkyblockValues.ARMOR_STACKS);
            values.withdraw(SkyblockValues.ARMOR_STACK_SYMBOL);
        }
        if (sawSecrets) missingSecrets = 0;
        else if (missingSecrets < 3 && ++missingSecrets == 3) {
            values.withdraw(SkyblockValues.ROOM_SECRETS_FOUND);
            values.withdraw(SkyblockValues.ROOM_SECRETS_TOTAL);
        }
        if (sawRace) missingRace = 0;
        else if (missingRace < 3 && ++missingRace == 3) {
            lastRace = "";
            values.withdraw(SkyblockValues.RACE);
            values.withdraw(SkyblockValues.RACE_MILLIS);
        }
        if (rift >= 0) {
            missingRift = 0;
            values.set(SkyblockValues.RIFT_SECONDS, rift);
            if (rift == lastRift) {
                events.post(new RiftTimeRepeated(rift));
            }
            lastRift = rift;
        } else if (lastRift >= 0 && ++missingRift == 3) {
            lastRift = -1;
            values.withdraw(SkyblockValues.RIFT_SECONDS);
        }
        if (!sawAbility) lastAbilitySegment = "";
        if (!ragnarock.equals(lastRagnarock)) {
            lastRagnarock = ragnarock;
            if (!ragnarock.isEmpty()) events.post(new RagnarockCast(ragnarock));
        }
        if (!sawSkyblock) lastSkyblockSegment = "";
        if (!sawSkill) {
            lastSkillSegment = "";
        }
    }

    // Track visible offsets so a different bracketed segment cannot supply the colours.
    private static int green(String formatted, int start) {
        int visible = 0, green = 0, squares = 0;
        char colour = 0;
        boolean coloured = false;
        for (int i = 0; i < formatted.length(); i++) {
            char ch = formatted.charAt(i);
            if (ch == '§' && i + 1 < formatted.length()) {
                char code = Character.toLowerCase(formatted.charAt(++i));
                if ("0123456789abcdefr".indexOf(code) >= 0) colour = code;
                continue;
            }
            if (visible++ < start) continue;
            if (ch == ']') return squares == 10 && coloured ? green : -1;
            if (ch == '⬛' || ch == '⬜') {
                squares++;
                if (colour == 'a') green++;
                if (colour == 'a' || colour == 'c') coloured = true;
            }
        }
        return -1;
    }

    /** Called when the player leaves SkyBlock. */
    public void leaveSkyblock() {
        lastSkyblockSegment = "";
        lastAbilitySegment = "";
        lastRagnarock = "";
        lastRace = "";
        missingRace = 3;
        missingSecrets = 3;
        values.withdrawAll();
        missingVitality = 3;
        missingStacks = 3;
        lastRift = -1;
        missingRift = 0;
        lastSkillSegment = "";
    }

    /** Where one stat segment sits in the action bar text: characters {@code [start, end)}. */
    public record Span(int start, int end) {
    }

    /**
     * The stats one action bar text shows, each {@code -1} when it is not there, and the spans of
     * the segments they were read from (so the platform can draw them as bars and leave them out
     * of the text).
     */
    public record Stats(long health, long maxHealth, long mana, long maxMana, long overflowMana, long defense,
                        List<Span> spans) {
        public static final Stats NONE = new Stats(-1, -1, -1, -1, -1, -1, List.of());

        public boolean hasHealth() {
            return health >= 0 && maxHealth > 0;
        }

        public boolean hasMana() {
            return mana >= 0 && maxMana > 0;
        }

        public boolean hasDefense() {
            return defense >= 0;
        }
    }

    /** Reads health, mana and defence from one action bar text without publishing anything. Any thread. */
    public static Stats stats(PatternCatalog patterns, String plain) {
        return stats(patterns, plain, true, false, false);
    }

    /**
     * @param bars reads health, mana and defence
     * @param gains also names the places of {@link #small small stats}, to leave them out of the text
     * @param vitality the same for Vitality
     */
    public static Stats stats(PatternCatalog patterns, String plain, boolean bars, boolean gains, boolean vitality) {
        long health = -1;
        long maxHealth = -1;
        long mana = -1;
        long maxMana = -1;
        long overflow = -1;
        long defense = -1;
        List<Span> spans = new ArrayList<>();
        if (plain.contains(" Secrets")) {
            Matcher count = patterns.compiled(ROOM_SECRETS).matcher(plain);
            if (count.find()) plain = blank(plain, count);
        }
        int i = 0;
        int n = plain.length();
        while (i < n) {
            while (i < n && plain.charAt(i) == ' ') {
                i++;
            }
            if (i >= n) {
                break;
            }
            int start = i;
            int end = i;
            while (i < n) {
                if (plain.charAt(i) == ' ' && i + 1 < n && plain.charAt(i + 1) == ' ') {
                    break;
                }
                i++;
                if (plain.charAt(i - 1) != ' ') {
                    end = i;
                }
            }
            String segment = plain.substring(start, end);
            Matcher m;
            if (gains && small(patterns, segment) || vitality && matchIn(patterns, VITALITY, segment) != null) {
                spans.add(new Span(start, end));
                continue;
            }
            if (!bars) {
                continue;
            }
            if ((m = matchIn(patterns, HEALTH, segment)) != null) {
                health = numberOr(m.group("current"));
                maxHealth = numberOr(m.group("max"));
            } else if ((m = matchIn(patterns, MANA, segment)) != null) {
                mana = numberOr(m.group("current"));
                maxMana = numberOr(m.group("max"));
                overflow = m.group("overflow") == null ? 0 : numberOr(m.group("overflow"));
            } else if ((m = matchIn(patterns, DEFENSE, segment)) != null) {
                defense = numberOr(m.group("defense"));
            } else {
                continue;
            }
            spans.add(new Span(start, end));
        }
        if (spans.isEmpty()) {
            return Stats.NONE;
        }
        return new Stats(health, maxHealth, mana, maxMana, overflow, defense, List.copyOf(spans));
    }

    /**
     * The stats that come and go beside health and mana: XP and other gains, drill fuel, armor stacks, what an ability
     * cost, and any number that is only named by an icon. Not the bars' own stats and Vitality.
     */
    private static boolean small(PatternCatalog patterns, String segment) {
        for (TextPattern pattern : SMALL) {
            if (matchIn(patterns, pattern, segment) != null) {
                return true;
            }
        }
        if (matchIn(patterns, BARE_STAT, segment) == null) {
            return false;
        }
        for (TextPattern pattern : OWN_PLACE) {
            if (matchIn(patterns, pattern, segment) != null) {
                return false;
            }
        }
        return true;
    }

    /** How far the count stands from the stat beside it is not known: with one space only, that stat would not be read. */
    private static String blank(String plain, Matcher count) {
        return plain.substring(0, count.start()) + " ".repeat(count.end() - count.start()) + plain.substring(count.end());
    }

    private static Matcher matchIn(PatternCatalog patterns, TextPattern pattern, String text) {
        Matcher m = patterns.compiled(pattern).matcher(text);
        return m.matches() ? m : null;
    }

    private static long numberOr(String digits) {
        Long number = CleanText.number(digits);
        return number == null ? -1 : number;
    }

    /** The segments of an action bar text, for readers and for coverage reports. */
    public static List<String> segments(String plain) {
        String text = plain.strip();
        List<String> segments = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int gap = text.indexOf("  ", start);
            int end = gap < 0 ? text.length() : gap;
            String segment = text.substring(start, end).strip();
            if (!segment.isEmpty()) {
                segments.add(segment);
            }
            start = end;
            while (start < text.length() && text.charAt(start) == ' ') {
                start++;
            }
        }
        return Collections.unmodifiableList(segments);
    }

    private Matcher match(TextPattern pattern, String text) {
        return patterns.match(pattern, text);
    }

    private void setNumber(io.github.maltenn.skyblockultimate.api.value.ValueKey<Long> key, String digits) {
        Long number = CleanText.number(digits);
        if (number != null) {
            values.set(key, number);
        }
    }

    private static OptionalLong optionalLong(String digits) {
        long value = digits == null ? -1 : numberOr(digits);
        return value < 0 ? OptionalLong.empty() : OptionalLong.of(value);
    }

    private static OptionalDouble optional(String digits) {
        return digits == null ? OptionalDouble.empty() : OptionalDouble.of(CleanText.amount(digits));
    }

    private static long raceTime(String time) {
        int last = time.lastIndexOf(':');
        int first = time.indexOf(':');
        try {
            long hours = first == last ? 0 : Long.parseLong(time, 0, first, 10);
            long minutes = Long.parseLong(time, first == last ? 0 : first + 1, last, 10);
            long seconds = Long.parseLong(time, last + 1, last + 3, 10);
            long ms = Long.parseLong(time, last + 4, time.length(), 10);
            return Math.addExact(Math.multiplyExact(hours, 3600000L), minutes * 60000 + seconds * 1000 + ms);
        } catch (ArithmeticException | NumberFormatException ignored) {
            return -1;
        }
    }
}
