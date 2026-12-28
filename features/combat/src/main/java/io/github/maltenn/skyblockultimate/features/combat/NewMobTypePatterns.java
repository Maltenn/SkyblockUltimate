package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/**
 * Ike's list. No recording and no other mod shows it: the wiki names 25 icons under "Collected Mob Types", grey while
 * open. A menu that looks different is not read at all, so nothing is claimed about it.
 */
final class NewMobTypePatterns {
    /** Source: no reference; UNVERIFIED */
    static final TextPattern MENU = TextPattern.of("menu.combat.mob_type_list",
            "(?:\\(\\d+/\\d+\\) )?(?:Collected |Your )?Mob Types?(?: Collection)?",
            "Mob Types", "Collected Mob Types", "Mob Type Collection");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ICON = TextPattern.of("menu.combat.mob_type_icon",
            "[^A-Za-z]*(?<type>[A-Z][a-z]{3,11})(?: Mobs?| Type)?[^A-Za-z]*", "Undead", "\uE084 Undead", "Arthropod Mobs");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern COLLECTED = TextPattern.of("menu.combat.mob_type_collected",
            "(?i)[^a-z]*(?:already )?(?:collected|claimed|completed|unlocked)[!.]?", "COLLECTED", "Already claimed!");

    static final List<TextPattern> ALL = List.of(MENU, ICON, COLLECTED);

    private NewMobTypePatterns() {}
}
