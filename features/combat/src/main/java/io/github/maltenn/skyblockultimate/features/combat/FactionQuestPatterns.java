package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class FactionQuestPatterns {
    /** Source: recording 2026-12-14 (not committed), SkyHanni crimson.reputationhelper.tablist.quest-no-color; VERIFIED */
    static final TextPattern QUEST = TextPattern.of("tab.combat.faction_quest",
            "\\s*(?<status>[✖✔]) (?<name>\\S(?:.*?\\S)?)(?: x(?<amount>\\d+(?:,\\d{3})*))?",
            " ✖ Sulphur x10", " ✖ Kill Kuudra Hot Tier", " ✖ Ashfang", " ✖ Rescue Mission", " ✔ Digested Mushrooms x20", " ✖ Slugfish x1");

    /** Source: recording 2026-12-14 (not committed), SkyHanni crimson.kuudra.quest.identifier; VERIFIED */
    static final TextPattern KUUDRA = TextPattern.of("tab.combat.faction_quest_kuudra",
            "(?i)Kill Kuudra (?<tier>Basic|Hot|Burning|Fiery|Infernal) Tier",
            "Kill Kuudra Hot Tier", "Kill Kuudra Basic Tier", "Kill Kuudra Fiery Tier");

    /** Source: recording 2026-12-30 (not committed): the board is five blocks in a row, each with the menu of one quest,
     * which lies in slot 22 (Rescue was not seen); SkyHanni QuestLoader.kt category.name and QuestCategory.kt; VERIFIED */
    static final TextPattern PAGE = TextPattern.of("menu.combat.faction_quest_page",
            "(?i)(?<category>Fishing|Rescue|Miniboss|Fetch|Dojo|Kuudra)",
            "Fishing", "Rescue", "Miniboss", "Fetch", "Dojo", "Kuudra");

    /** Source: recording 2026-12-30 (not committed), SkyHanni DailyQuestHelper.kt townboard.completed; VERIFIED */
    static final TextPattern COMPLETE = TextPattern.of("menu.combat.faction_quest_complete", "COMPLETE", "COMPLETE");

    /** Source: recording 2026-12-30 (not committed), SkyHanni DailyQuestHelper.kt townboard.minibossamount; VERIFIED */
    static final TextPattern MINIBOSS = TextPattern.of("menu.combat.faction_quest_miniboss",
            "(?:.* )?miniboss (?<amount>[1-9])(?: times?!)?",
            "Kill the Magma Boss miniboss 1 time!", "Kill the Ashfang miniboss 2 times!", "Kill the Mage Outlaw miniboss 1 time!",
            "miniboss 1 time!", "Kill the Barbarian Duke X miniboss 2");

    private FactionQuestPatterns() {}
}
