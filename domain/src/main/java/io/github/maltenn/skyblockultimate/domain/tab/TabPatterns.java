package io.github.maltenn.skyblockultimate.domain.tab;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.LiveEvidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;

/**
 * Tab-list text the reader understands, matched against cleaned lines with indentation removed.
 * Every key can be corrected from the data repository; {@link #KNOWN_WIDGET} in particular can be
 * extended there when Hypixel adds a widget.
 */
public final class TabPatterns {
    private static final String REFERENCE = "reference-mod pattern tests";

    /** Column headers that start a list of player names. */
    public static final TextPattern PLAYERS_HEADER = TextPattern.of(
            "tab.players_header",
            "(?:Players|Guests|Coop) \\((?<count>\\d+)\\)",
            "Players (24)", "Guests (1)", "Coop (3)");
    /** Column headers above the widget columns; they carry no information. */
    public static final TextPattern INFO_HEADER = TextPattern.of(
            "tab.info_header",
            "(?:Account |Island |Server |Dungeon )?Info",
            "Info", "Account Info");
    /** Names of the widgets the mod knows. Anything else is still read, as an unknown widget. */
    public static final TextPattern KNOWN_WIDGET = TextPattern.of(
            "tab.known_widget",
            "(?:Area|Dungeon|Server|Gems|Fairy Souls|Profile|SB Level|Bank|Interest|Soulflow|Pet|Pet Training"
                    + "|Pet Sitter|Kat|Fire Sales|Election|Event|Skills|Stats|Island|Minions|Island closes in"
                    + "|North Stars|Collection|Jacob's Contest|Slayer|Daily Quests|Active Effects|Bestiary"
                    + "|Essence|Forges|Timers|Opened Rooms|Party|Trapper|Commissions|Powders|Crystals|Pity|Pickaxe Ability"
                    + "|Unclaimed chests|Rain|Broodmother|Eyes placed|Protector|Dragon|Dragon spawned!|Egg respawning!|Volcano|(?:Mage |Barbarian )?Reputation"
                    + "|Faction Quests|Trophy Fish|Good to know|Rift Info|Shen's Auction|Composter|Garden Level|Brass|Copper"
                    + "|Sowdust|Pests|Pest Traps|Full Traps|No Bait|Visitors|Crop Milestones|Crystal"
                    + "|Frozen Corpses|Scrap|Event Trackers|Agatha's Contest|Miria's Contest|Moonglade Beacon"
                    + "|Salts|Forest Whispers|Cookie Buff|Dungeons|Bingo|Shards|Tracker Mobs)",
            "Good to know", "Area", "Skills", "Commissions", "Pity", "Pickaxe Ability", "Jacob's Contest", "Dragon spawned!", "Egg respawning!");

    public static final TextPattern AREA = TextPattern.of(
            "tab.area",
            "(?:Area|Dungeon): (?<area>.+)",
            "Area: Hub", "Dungeon: Catacombs", "Area: Private Island");
    public static final TextPattern PROFILE = TextPattern.of(
            "tab.profile",
            "Profile: (?<profile>[\\w ]+?)(?: [♲Ⓑ☀ ]+)?",
            "Profile: Banana", "Profile: Banana ♲", "Profile: Pomegranate Ⓑ");
    public static final TextPattern SKYBLOCK_LEVEL = TextPattern.of(
            "tab.skyblock_level",
            "SB Level: \\[(?<level>\\d+)\\](?: .*)?",
            "SB Level: [302] 45/100 XP", "SB Level: [12]");
    public static final TextPattern GEMS = TextPattern.of(
            "tab.gems",
            "Gems: (?<gems>[\\d,]+)",
            "Gems: 350", "Gems: 1,005");
    public static final TextPattern FAIRY_SOULS = TextPattern.of(
            "tab.fairy_souls",
            "Fairy Souls: (?<found>\\d+)/(?<total>\\d+)",
            "Fairy Souls: 11/267", "Fairy Souls: 11/11");
    public static final TextPattern BANK = TextPattern.of(
            "tab.bank",
            "Bank: (?<bank>[^/]+?)(?: / (?<personal>.+))?",
            "Bank: 1.2B", "Bank: 25M / 3.4M", "Bank: 120,000");

    private TabPatterns() {
    }

    public static void register(PatternCatalog catalog) {
        for (TextPattern pattern : new TextPattern[] {
                PLAYERS_HEADER, INFO_HEADER, KNOWN_WIDGET, AREA, PROFILE, SKYBLOCK_LEVEL, GEMS, FAIRY_SOULS, BANK}) {
            String key = pattern.key().value();
            catalog.add(pattern, LiveEvidence.confidence(key, Confidence.OBSERVED), LiveEvidence.source(key, REFERENCE));
        }
    }
}
