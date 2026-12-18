package io.github.maltenn.skyblockultimate.features.combat;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

record MobLines(Labels labels) {
    interface Labels {
        Optional<String> label(String key);
    }

    static boolean eligible(String name) {
        return SlayerKillXp.countable(name) && !SlayerMinibosses.NAMES.contains(name)
                && !FightPatterns.SKULL.compiled().matcher(name).matches();
    }

    Set<SlayerLevels> lines(String name) {
        if (!eligible(name)) return Set.of();
        var lines = EnumSet.noneOf(SlayerLevels.class);
        WrongPatterns.line(WrongPatterns.MOB, name).ifPresent(lines::add);
        String entry = "|" + name + "|";
        for (var line : SlayerLevels.values()) {
            if (labels.label(line.boss + "|").filter(index -> ("|" + index + "|").contains(entry)).isPresent()) {
                lines.add(line);
            }
        }
        return lines;
    }
}
