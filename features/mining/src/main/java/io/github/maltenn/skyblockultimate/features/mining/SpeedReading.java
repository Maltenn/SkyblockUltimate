package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Optional;

record SpeedReading(long base, long professional, long lapidary, long strongArm) {
    static long parse(List<String> lines) {
        for (String line : lines) {
            var match = BreakPatterns.SPEED.compiled().matcher(line.strip());
            if (match.matches()) return MiningTab.number(match.group("speed")).orElse(0);
        }
        return 0;
    }

    static int power(SkyblockItem tool) {
        for (String line : tool.lore()) {
            var match = BreakPatterns.POWER.compiled().matcher(line.strip());
            if (match.matches()) return Integer.parseInt(match.group("power"));
        }
        return -1;
    }

    static int perk(Optional<Hotm.Tree> tree, String name, boolean enabled) {
        if (!enabled) return 0;
        return tree.map(t -> t.perks().get(name)).map(p -> switch (p.state()) {
            case DISABLED, LOCKED -> 0;
            default -> p.level();
        }).orElse(-1);
    }

    static int lapidary(Optional<SkyblockItem> tool, boolean enabled) {
        return enabled ? tool.map(item -> item.enchantments().getOrDefault("lapidary", 0)).orElse(0) : 0;
    }

    static SpeedReading effective(long base, BlockTable.Row row, int professional, int lapidary, int strongArm) {
        boolean gem = row.category() == BlockTable.Category.GEMSTONE;
        return new SpeedReading(base, gem && professional > 0 ? 50 + 5L * professional : 0,
                gem ? 20L * Math.max(0, lapidary) : 0,
                dwarvenMetal(row) ? 5L * Math.max(0, strongArm) : 0);
    }

    /** Mithril, Titanium, Tungsten and Umber, as for Dwarven Metal Fortune: docs/game/mining.md. */
    static boolean dwarvenMetal(BlockTable.Row row) {
        return switch (row.category()) {
            case MITHRIL, TITANIUM, GLACITE_METAL -> true;
            default -> false;
        };
    }

    long total() {
        return base + professional + lapidary + strongArm;
    }
}
