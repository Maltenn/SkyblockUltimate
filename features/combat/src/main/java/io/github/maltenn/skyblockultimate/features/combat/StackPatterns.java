package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class StackPatterns {
    /** Source: SkyHanni SkyblockStat.kt (stats.tablist.no-color.ferocity), Skyblocker SkyBlockIcons.java; OBSERVED */
    static final TextPattern FEROCITY = TextPattern.of("tab.combat.ferocity",
            "\\s*Ferocity:\\s*[⫽\uE00B]?\\s*(?<value>(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?)(?:\\s.*)?",
            " Ferocity: \uE00B45", "Ferocity: \uE00B120.5", "Ferocity: ⫽1,204", "Ferocity: 30");

    // Lore of Crimson, Aurora and Terror chestplates in Skyblocker ItemUtilsTest.java (captured item JSON);
    // the worn count is the same "(n/4)" SkyHanni FarmingFortuneDisplay.kt reads for Tiered Bonus.
    /** Source: Skyblocker ItemUtilsTest.java, SkyHanni FarmingFortuneDisplay.kt; OBSERVED */
    static final TextPattern BONUS = TextPattern.of("item.combat.stack_bonus",
            "Tiered Bonus: (?<name>[A-Za-z' ]{2,30}) \\((?<worn>[0-4])/(?<total>[1-4])\\)",
            "Tiered Bonus: Dominus (0/4)", "Tiered Bonus: Hydra Strike (0/4)", "Tiered Bonus: Arcane Vision (0/4)",
            "Tiered Bonus: Hydra Strike (4/4)", "Tiered Bonus: Arcane Vision (2/4)");

    /** Source: Skyblocker ItemUtilsTest.java; OBSERVED */
    static final TextPattern SYMBOL = TextPattern.of("item.combat.stack_symbol",
            "Each (?<name>[A-Za-z' ]{2,30}) (?<symbol>[ᝐ⁑҉Ѫ⚶]) stack\\b.*",
            "Each Dominus ᝐ stack grants +0.1Ⓢ Swing", "Each Hydra Strike ⁑ stack makes your",
            "Each Arcane Vision Ѫ stack grants you +2%");

    /** Source: Skyblocker ItemUtilsTest.java; OBSERVED */
    static final TextPattern MAX = TextPattern.of("item.combat.stack_max", "At (?<max>[0-9]{1,3}) stacks?\\b.*",
            "At 10 stacks also swipe in a random", "At 10 stacks your bow fires 2 extra arrows.",
            "At 10 stacks, the spells also explode on hit.");

    /** Source: Skyblocker ItemUtilsTest.java; OBSERVED */
    static final TextPattern DECAY = TextPattern.of("item.combat.stack_decay",
            "Lose (?<lost>[0-9]{1,2}) stacks? after (?<seconds>[0-9]{1,2}(?:\\.[0-9]+)?)s of not gaining a stack\\.?",
            "Lose 1 stack after 4s of not gaining a stack.", "Lose 2 stacks after 3.5s of not gaining a stack");

    static final List<TextPattern> ALL = List.of(FEROCITY, BONUS, SYMBOL, MAX, DECAY);

    private StackPatterns() {}
}
