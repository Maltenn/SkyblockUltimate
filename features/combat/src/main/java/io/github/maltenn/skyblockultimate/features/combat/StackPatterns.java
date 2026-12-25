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
    /** Source: Skyblocker ItemUtilsTest.java, SkyHanni FarmingFortuneDisplay.kt; OBSERVED. Marc's recording
     * 2026-12-17 (not committed) also shows sets of 2, 5 and 8 pieces ("Arachne's Faithful (0/8)"). */
    static final TextPattern BONUS = TextPattern.of("item.combat.stack_bonus",
            "Tiered Bonus: (?<name>[A-Za-z' ]{2,30}) \\((?<worn>[0-9])/(?<total>[1-9])\\)",
            "Tiered Bonus: Dominus (4/4)", "Tiered Bonus: Arachne's Faithful (0/8)", "Tiered Bonus: Static Charge (0/5)",
            "Tiered Bonus: Dominus (0/4)", "Tiered Bonus: Hydra Strike (0/4)", "Tiered Bonus: Arcane Vision (0/4)",
            "Tiered Bonus: Hydra Strike (4/4)", "Tiered Bonus: Arcane Vision (2/4)");

    /** Source: Skyblocker ItemUtilsTest.java; OBSERVED */
    static final TextPattern SYMBOL = TextPattern.of("item.combat.stack_symbol",
            "Each (?<name>[A-Za-z' ]{2,30}) (?<symbol>[ᝐ⁑҉Ѫ⚶]) stack\\b.*",
            "Each Dominus ᝐ stack grants +0.1Ⓢ Swing", "Each Hydra Strike ⁑ stack makes your",
            "Each Arcane Vision Ѫ stack grants you +2%");

    /** Source: SBU raw recording 2026-12-17 (not committed), Ancient Burning Crimson Helmet lore; VERIFIED.
     * Current lore names the stack symbol first and wraps: "melee attacks grant 1 stack of" /
     * "ᝐ Dominus. Lose 1 stack after 10s of not" / "gaining a stack." / "Each stack grants +0.1\uE024 Swing Range". */
    static final TextPattern SYMBOL_FIRST = TextPattern.of("item.combat.stack_symbol_first",
            "(?<symbol>[ᝐ⁑҉Ѫ⚶]) (?<name>[A-Z][A-Za-z' ]{1,29}?)\\.(?:\\s.*)?",
            "ᝐ Dominus. Lose 1 stack after 10s of not", "ᝐ Dominus.");

    /** Source: live recording 2026-12-17 (Crimson lore), Skyblocker ItemUtilsTest.java (Terror, Aurora); VERIFIED */
    static final TextPattern MAX = TextPattern.of("item.combat.stack_max", "At (?<max>[0-9]{1,3}) stacks?\\b.*",
            "At 10 stacks swipe in a random direction", "At 10 stacks also swipe in a random", "At 10 stacks your bow fires 2 extra arrows.",
            "At 10 stacks, the spells also explode on hit.");

    /** Source: Skyblocker ItemUtilsTest.java; OBSERVED. The live lore wraps the sentence and puts the stack
     * name in front (SBU raw recording 2026-12-17), so only "Lose n stack(s) after Ns" is required. */
    static final TextPattern DECAY = TextPattern.of("item.combat.stack_decay",
            "(?:[ᝐ⁑҉Ѫ⚶] [A-Z][A-Za-z' ]{1,29}?\\. )?Lose (?<lost>[0-9]{1,2}) stacks? after (?<seconds>[0-9]{1,2}(?:\\.[0-9]+)?)s\\b(?: of not(?: gaining a stack\\.?)?)?",
            "Lose 1 stack after 4s of not gaining a stack.", "Lose 2 stacks after 3.5s of not gaining a stack",
            "ᝐ Dominus. Lose 1 stack after 10s of not");

    static final List<TextPattern> ALL = List.of(FEROCITY, BONUS, SYMBOL, SYMBOL_FIRST, MAX, DECAY);

    private StackPatterns() {}
}
