package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;

/** Ability blocks in plain SkyBlock item lore. Absent costs and cooldowns are zero. */
@Experimental
public final class AbilityLore {
    private static final String SECONDS = "(?<seconds>\\d{1,8}(?:\\.\\d+)?)s";
    /** Source: Skyblocker ItemAbility.java, live recording 2026-12-17 (the other activations); OBSERVED */
    public static final TextPattern ABILITY = TextPattern.of("cooldowns.lore_ability",
            "(?:⦾ +)?(?:Item )?Ability: +(?<name>.+?)(?: +(?<activation>(?:SNEAK )?(?:RIGHT CLICK|LEFT CLICK|SHIFT|SNEAK|DOUBLE TAP JUMP|ON SHOOT|DIG)))?",
            "Ability: Instant Transmission  RIGHT CLICK", "⦾ Item Ability: Ether Transmission  SNEAK RIGHT CLICK",
            "Ability: Double Jump DOUBLE TAP JUMP", "Ability: Arrow Infusion ON SHOOT", "Ability: Dungeon Breaker DIG");
    /** Source: Skyblocker ItemAbility.java, live recording 2026-12-17; OBSERVED */
    public static final TextPattern COOLDOWN = TextPattern.of("cooldowns.lore_cooldown", "Cooldown: +" + SECONDS,
            "Cooldown: 3s", "Cooldown: 0.5s");
    /**
     * Held items end the cost with the intelligence glyph.
     * Source: Skyblocker ItemAbility.java, live recording 2026-12-17; OBSERVED
     */
    public static final TextPattern MANA = TextPattern.of("cooldowns.lore_mana",
            "Mana Cost: +(?<mana>\\d{1,12}(?:,\\d{3}){0,2})(?: ?[✎\uE003])?",
            "Mana Cost: 20\uE003", "Mana Cost: 1,200\uE003", "Mana Cost: 50", "Mana Cost: 1,200");

    @Experimental
    public record Ability(String name, String activation, long manaCost, double cooldownSeconds) {}

    public static List<Ability> read(SkyblockItem item) {
        List<Ability> result = new ArrayList<>();
        String name = null;
        String activation = "";
        long mana = 0;
        double seconds = 0;
        for (String raw : item.lore()) {
            String line = raw.strip();
            var header = ABILITY.compiled().matcher(line);
            if (header.matches()) {
                if (name != null) result.add(new Ability(name, activation, mana, seconds));
                name = header.group("name");
                activation = header.group("activation") == null ? "" : header.group("activation");
                mana = 0;
                seconds = 0;
            } else if (name != null) {
                // Soulflow costs are independent of mana and do not end a block.
                var cost = MANA.compiled().matcher(line);
                if (cost.matches()) mana = Long.parseLong(cost.group("mana").replace(",", ""));
                var duration = COOLDOWN.compiled().matcher(line);
                if (duration.matches()) seconds = Double.parseDouble(duration.group("seconds"));
            }
        }
        if (name != null) result.add(new Ability(name, activation, mana, seconds));
        return List.copyOf(result);
    }

    private AbilityLore() {}
}
