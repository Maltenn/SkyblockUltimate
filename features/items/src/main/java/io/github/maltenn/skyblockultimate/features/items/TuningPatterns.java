package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class TuningPatterns {
    private TuningPatterns() {}

    /** Source: SkyHanni MaxwellApi.kt tuning.name; OBSERVED. Since the stat icon update the icon is a
     * private-use glyph (Marc's recording 2026-12-17: "\uE00D Strength 1,099.55"), which our menu cleaning
     * removes, so the icon is optional. */
    static final TextPattern STAT_NAME = TextPattern.of(
            "menu.tuning.stat_name",
            "(?:(?<icon>[^\\s\\w]) +|(?=(?:Health|Defense|Speed|Strength|Crit Damage|Crit Chance|Attack Speed|Intelligence)$))"
                    + "(?<name>[A-Z][A-Za-z ]{1,30})",
            "❤ Health", "❈ Defense", "✦ Speed", "❁ Strength", "☠ Crit Damage", "☣ Crit Chance", "⚔ Attack Speed", "✎ Intelligence",
            "Health", "Intelligence", "\uE010 Health");

    /** Source: SkyHanni MaxwellApi.kt thaumaturgy.statstuning; OBSERVED */
    static final TextPattern STAT_BONUS = TextPattern.anchored(
            "menu.tuning.stat_bonus", "You have: ",
            "You have: (?<total>[\\d,.]+[kKmM]?) \\+ (?<bonus>[\\d,.]+)(?: (?<icon>[^\\s\\w]))?",
            "You have: 1,347 + 6 ✎", "You have: 812 + 3 ❈", "You have: 412.5 + 7.5 ✦",
            "You have: 1,347 + 6", "You have: 1,347 + 6 \uE003");

    /** Source: SkyHanni LoadoutApi.kt tuningheader and MaxwellApi.kt gui.thaumaturgy.start; OBSERVED */
    static final TextPattern YOUR_TUNING = TextPattern.of(
            "menu.tuning.your_tuning",
            "Your tuning:",
            "Your tuning:");

    /** Source: SkyHanni MaxwellApi.kt gui.thaumaturgy.data (shape), SBU raw recording 2026-12-17 (not committed):
     * "+50.1\uE001 Attack Speed"; VERIFIED. Menu cleaning removes the glyph, so the icon is optional. */
    static final TextPattern TUNING_LINE = TextPattern.of(
            "menu.tuning.tuning_line",
            "\\+(?<amount>[\\d,.]+)(?<icon>[^\\s\\w,.])? *(?<name>[A-Z][A-Za-z ]{1,30})",
            "+34❁ Strength", "+20⚔ Attack Speed", "+7☣ Crit Chance", "+30❤ Health",
            "+50.1 Attack Speed", "+50.1\uE001 Attack Speed", "+34 Strength");

    /** Source: SkyHanni StatsTuning.kt (Template Stats); OBSERVED */
    static final TextPattern TEMPLATE_LOADING = TextPattern.of(
            "menu.tuning.template_loading",
            "You are loading:",
            "You are loading:");

    /**
     * Source: SkyHanni StatsTuning.kt reads the name before ":" but no reference gives an example string;
     * UNVERIFIED. A leading stat icon is allowed, since the stat names in this menu carry one.
     */
    static final TextPattern TEMPLATE_LINE = TextPattern.of(
            "menu.tuning.template_line",
            "(?:[^A-Za-z0-9\\s] ?)?(?<name>[A-Z][A-Za-z ]{1,30}): (?<rest>.+)",
            "Strength: 34", "Crit Damage: 20", "Health: +12 points", "\u2741 Strength: 34");

    /** Source: SkyHanni StatsTuning.kt (Selected Template); OBSERVED */
    static final TextPattern TEMPLATE_SELECTED = TextPattern.of(
            "menu.tuning.template_selected",
            "Currently selected!",
            "Currently selected!");

    /** Source: SkyHanni StatsTuning.kt (Template Stats); OBSERVED */
    static final TextPattern LOAD_BUTTON = TextPattern.of(
            "menu.tuning.load_button",
            "Load",
            "Load");

    /** Source: SkyHanni StatsTuning.kt and Skyblocker StatsTuningAdder.java; OBSERVED */
    static final TextPattern BUTTON = TextPattern.of(
            "menu.tuning.button",
            "Stats Tuning",
            "Stats Tuning");

    /** Source: 2026-12-14-menus.jsonl.gz ("Loadout 1", slot 33); VERIFIED. The loadout's own page. */
    static final TextPattern LOADOUT_BUTTON = TextPattern.of(
            "menu.tuning.loadout_button",
            "Stats Tuning Slot",
            "Stats Tuning Slot");

    /** Source: 2026-12-14-menus.jsonl.gz ("Loadout 1", slot 33); VERIFIED */
    static final TextPattern LOADOUT_CURRENT = TextPattern.anchored(
            "menu.tuning.loadout_current", "Current: #",
            "Current: #(?<number>[1-9][0-9]?)",
            "Current: #2");

    /** Source: 2026-12-14-menus.jsonl.gz ("(1/3) Loadouts", every loadout icon); VERIFIED */
    static final TextPattern LOADOUT_TEMPLATE = TextPattern.anchored(
            "menu.tuning.loadout_template", "Tuning Template Slot: ",
            "Tuning Template Slot: (?<number>[1-9][0-9]?)",
            "Tuning Template Slot: 2", "Tuning Template Slot: 4");

    static final List<TextPattern> ALL = List.of(LOADOUT_BUTTON, LOADOUT_CURRENT, LOADOUT_TEMPLATE, STAT_NAME, STAT_BONUS, YOUR_TUNING, TUNING_LINE,
            TEMPLATE_LOADING, TEMPLATE_LINE, TEMPLATE_SELECTED, LOAD_BUTTON, BUTTON);
}
