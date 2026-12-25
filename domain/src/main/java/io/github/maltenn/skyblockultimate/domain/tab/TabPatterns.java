package io.github.maltenn.skyblockultimate.domain.tab;

import io.github.maltenn.skyblockultimate.api.item.GardenIconPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

/**
 * Tab-list text the reader understands, matched against cleaned lines with indentation removed.
 * Every key can be corrected from the data repository; {@link #KNOWN_WIDGET} in particular can be
 * extended there when Hypixel adds a widget.
 */
public final class TabPatterns {
    private static final String REFERENCE = "SkyHanni TabWidget.kt";

    /** Column headers that start a list of player names. Source: live recording 2026-12-14; SkyHanni TabWidget.kt, Skyblocker PlayerListManager.java; VERIFIED */
    public static final TextPattern PLAYERS_HEADER = TextPattern.of(
            "tab.players_header",
            "Island|(?:Players|Guests|Coop) \\((?<count>\\d+)\\)",
            "Island", "Players (24)", "Guests (1)", "Coop (3)");
    /** Column headers above the widget columns; they carry no information. Source: live recording 2026-12-14; SkyHanni TabWidget.kt; VERIFIED */
    public static final TextPattern INFO_HEADER = TextPattern.of(
            "tab.info_header",
            "(?:Account |Island |Server |Dungeon )?Info",
            "Info", "Account Info");
    /** Names of the widgets the mod knows. Anything else is still read, as an unknown widget. Source: live recording 2026-12-14; SkyHanni TabWidget.kt, Skyblocker PlayerListManager.java; VERIFIED except Mining Event (SkyHanni MiningEventsApi.kt; OBSERVED) */
    public static final TextPattern KNOWN_WIDGET = TextPattern.of(
            "tab.known_widget",
            "(?:Area|Dungeon|Server|Gems|Fairy Souls|Profile|SB Level|Bank|Interest|Soulflow|Pet|Pet Training"
                    + "|Pet Sitter|Kat|Fire Sales|Election|Mining Event|Event|Skills|Stats|Island|Minions|Island closes in"
                    + "|North Stars|Collection|Jacob's Contest|Slayer|Daily Quests|Active Effects|Bestiary"
                    + "|Essence|Forges|Timers|Opened Rooms|Party|Trapper|Commissions|Powders|Crystals"
                    + "|Unclaimed chests|Rain|Thunder|Dragon spawned!|Egg respawning!|Broodmother|Eyes placed|Protector|Dragon|Volcano|(?:Mage |Barbarian )?Reputation"
                    + "|Faction Quests|Trophy Fish|Rift Info|Shen's Auction|Composter|Garden Level|Brass|Copper"
                    + "|Sowdust|Pests|Pest Traps|Full Traps|No Bait|Visitors|Crop Milestones|Crystal"
                    + "|Frozen Corpses|Scrap|Event Trackers|Agatha's Contest|Miria's Contest|\\w+ Beacon"
                    + "|Salts|\\w+ Whispers|Cookie Buff|Dungeons|Bingo|Shards|Tracker Mobs"
                    + "|Good to know|Shen|Advertisement|Puzzles|Player Stats|Shard Traps|Starborn Temple|Pity|Pickaxe Ability"
                    + "|Dungeon (?:Stats|Buffs|Deaths|Downed|Puzzles|Discoveries|Player [1-5]))",
            "Mining Event", "Good to know", "Pity", "Dragon spawned!", "Egg respawning!",
            "Thunder", "Puzzles", "Pickaxe Ability", "Dungeon Deaths", "Dungeon Player 1", "Area", "Skills", "Commissions", "Jacob's Contest");

    /** Source: live recording 2026-12-14; SkyHanni TabWidget.kt; VERIFIED */
    public static final TextPattern AREA = TextPattern.of(
            "tab.area",
            "(?:Area|Dungeon): (?<area>.+)",
            "Area: Hub", "Dungeon: Catacombs", "Area: Private Island");
    /** Source: live recording 2026-12-14; SkyHanni TabWidget.kt; VERIFIED */
    public static final TextPattern PROFILE = TextPattern.of(
            "tab.profile",
            "Profile: (?<profile>[\\w ]+?)[♲Ⓑ☀ ]*",
            "Profile: Banana♲", "Profile: Banana", "Profile: Banana ♲", "Profile: Pomegranate Ⓑ");
    /** Source: live recording 2026-12-14; SkyHanni TabWidget.kt; VERIFIED */
    public static final TextPattern SKYBLOCK_LEVEL = TextPattern.of(
            "tab.skyblock_level",
            "SB Level: \\[(?<level>\\d+)\\](?: .*)?",
            "SB Level: [302] 45/100 XP", "SB Level: [12]");
    /** Source: live recording 2026-12-14; SkyHanni TabWidget.kt; VERIFIED */
    public static final TextPattern GEMS = TextPattern.of(
            "tab.gems",
            "Gems: (?<gems>[\\d,]+)",
            "Gems: 350", "Gems: 1,005");
    /** Source: live recording 2026-12-14; SkyHanni TabWidget.kt; VERIFIED */
    public static final TextPattern FAIRY_SOULS = TextPattern.of(
            "tab.fairy_souls",
            "Fairy Souls: (?<found>\\d+)/(?<total>\\d+)",
            "Fairy Souls: 11/267", "Fairy Souls: 11/11");
    /** Source: live recording 2026-12-14; SkyHanni TabWidget.kt; VERIFIED */
    public static final TextPattern BANK = TextPattern.of(
            "tab.bank",
            "Bank: (?<bank>[^/]+?)(?: / (?<personal>.+))?",
            "Bank: 1.2B", "Bank: 25M / 3.4M", "Bank: 120,000");

    private TabPatterns() {
    }

    public static void register(PatternCatalog catalog) {
        catalog.add(GardenIconPatterns.TAB, Confidence.VERIFIED, "live recording 2026-12-14_09-51-05, SkyHanni TabWidget.kt GARDEN_LEVEL");
        catalog.observed(REFERENCE, PLAYERS_HEADER, INFO_HEADER, KNOWN_WIDGET, AREA, PROFILE,
                SKYBLOCK_LEVEL, GEMS, FAIRY_SOULS, BANK);
    }
}
