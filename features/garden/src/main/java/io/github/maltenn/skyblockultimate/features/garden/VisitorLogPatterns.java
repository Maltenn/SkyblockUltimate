package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class VisitorLogPatterns {
    private VisitorLogPatterns() {}

    /** Source: SkyHanni GardenVisitorDropStatistics.kt, GardenVisitorCompactChat.kt; OBSERVED */
    static final TextPattern ACCEPTED = TextPattern.of("chat.garden.visitor_accepted",
            "\\s*OFFER ACCEPTED with (?<name>\\S.*?) \\((?<rarity>\\w+)\\)",
            "OFFER ACCEPTED with Duke (UNCOMMON)", "OFFER ACCEPTED with Librarian (UNCOMMON)",
            "OFFER ACCEPTED with Sirius (LEGENDARY)", "OFFER ACCEPTED with Spaceman (SPECIAL)");
    /** Source: SkyHanni GardenVisitorDropStatistics.kt, GardenVisitorCompactChat.kt; OBSERVED */
    static final TextPattern BONUS = TextPattern.of("garden.visitor.bonus_amount",
            "(?i)\\+\\s*(?<amount>\\d+(?:,\\d{3})*(?:\\.\\d+)?[kmb]?)\\s+"
                    + "(?<kind>Garden Experience|Farming (?:XP|Experience)|Bits|Mithril Powder|Gemstone Powder|Pelts?)"
                    + "(?:\\s*(?:[❤♥]\uFE0F?|\\(charmed\\)))?",
            "+20 Garden Experience", "+18.2k Farming XP", "+12 Bits", "+968 Mithril Powder",
            "+754 Gemstone Powder", "+2 Pelts", "+1 Pelt", "+1,241 Gemstone Powder", "+5k Farming XP", "+11k Farming XP");
    /** Source: SkyHanni LogBookStats.kt, Skyblocker VisitorLookup.java; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.garden.logbook",
            "(?:\\((?<page>\\d+)/(?<pages>\\d+)\\) )?Visitor's Logbook",
            "Visitor's Logbook", "(1/5) Visitor's Logbook", "(10/11) Visitor's Logbook");
    /** Source: SkyHanni LogBookStats.kt; OBSERVED */
    static final TextPattern VISITED = TextPattern.of("menu.garden.logbook_visited",
            "Times Visited: (?<count>\\d+(?:,\\d{3})*)", "Times Visited: 22");
    /** Source: SkyHanni LogBookStats.kt; OBSERVED */
    static final TextPattern COUNT = TextPattern.of("menu.garden.logbook_accepted",
            "Offers Accepted: (?<count>\\d+(?:,\\d{3})*)", "Offers Accepted: 21");

    /** The name of an item in the offer. Source: SkyHanni GardenCharmedVisitors.kt; OBSERVED */
    static final TextPattern CHARMED = TextPattern.of("menu.garden.visitor_charmed",
            "This Visitor has been Charmed!.*", "This Visitor has been Charmed! ❤");

    static final List<TextPattern> ALL = List.of(ACCEPTED, BONUS, TITLE, VISITED, COUNT, CHARMED);
}
