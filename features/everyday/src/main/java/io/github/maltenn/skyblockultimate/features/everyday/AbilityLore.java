package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.ArrayList;
import java.util.List;

final class AbilityLore {
    record Ability(String name, String activation, long manaCost, double cooldownSeconds) {}

    static List<Ability> read(SkyblockItem item) {
        List<Ability> result = new ArrayList<>();
        String name = null;
        String activation = "";
        long mana = 0;
        double seconds = 0;
        for (String raw : item.lore()) {
            String line = raw.strip();
            var header = CooldownPatterns.ABILITY.compiled().matcher(line);
            if (header.matches()) {
                if (name != null) result.add(new Ability(name, activation, mana, seconds));
                name = header.group("name");
                activation = header.group("activation") == null ? "" : header.group("activation");
                mana = 0;
                seconds = 0;
            } else if (name != null) {
                // Soulflow costs are independent of mana and do not end a block.
                var cost = CooldownPatterns.MANA.compiled().matcher(line);
                if (cost.matches()) mana = Long.parseLong(cost.group("mana").replace(",", ""));
                var duration = CooldownPatterns.COOLDOWN.compiled().matcher(line);
                if (duration.matches()) seconds = Double.parseDouble(duration.group("seconds"));
            }
        }
        if (name != null) result.add(new Ability(name, activation, mana, seconds));
        return List.copyOf(result);
    }

    private AbilityLore() {}
}
