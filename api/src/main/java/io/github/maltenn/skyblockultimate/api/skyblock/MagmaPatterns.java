package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** SkyHanni ScoreboardPattern.kt combat lines, including their cleaned sidebar forms. */
@Experimental
public final class MagmaPatterns {
    private MagmaPatterns() {}

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt (removed in 10.0.0); OBSERVED */
    public static final TextPattern BOSS = TextPattern.of("sidebar.combat.magma_boss",
            "(?:§7)?Boss: (?:§[c6e])?(?<percent>100|[0-9]{1,2})%",
            "Boss: 45%", "§7Boss: §c45%", "§7Boss: §645%", "§7Boss: §e45%");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt (removed in 10.0.0); OBSERVED */
    public static final TextPattern SOAKED = TextPattern.of("sidebar.combat.magma_soaked",
            "(?:§7)?Damage Soaked:", "Damage Soaked:", "§7Damage Soaked:");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt (removed in 10.0.0); OBSERVED */
    public static final TextPattern MAGMAS = TextPattern.of("sidebar.combat.magma_magmas",
            "(?:§6)?Kill the Magmas:", "Kill the Magmas:", "§6Kill the Magmas:");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt (removed in 10.0.0); OBSERVED */
    public static final TextPattern FORMING = TextPattern.of("sidebar.combat.magma_forming",
            "(?:§c)?The boss is (?:re)?forming!", "§cThe boss is reforming!", "§cThe boss is forming!",
            "The boss is forming!", "The boss is reforming!");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt (removed in 10.0.0); OBSERVED */
    public static final TextPattern HEALTH = TextPattern.of("sidebar.combat.magma_health",
            "(?:§7)?Boss Health:", "§7Boss Health:", "Boss Health:");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt (removed in 10.0.0); OBSERVED */
    public static final TextPattern LAST = TextPattern.of("sidebar.combat.magma_last",
            "(?:§[0-9a-f])?(?<hp>(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?[kKmM]?)"
                    + " *(?:§f)?/ *(?:§a)?10M(?:§c)?[❤\uE010]?",
            "389.6k/10M", "§e389.6k§f/§a10M§c❤", "§e389.6k§f/§a10M§c\uE010");
}
