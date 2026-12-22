package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ItemDetailPatterns.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;

final class DrillParts {
    private DrillParts() {}

    static Optional<LoreEdit> edit(SkyblockItem item, boolean shift) {
        if (shift || !(item.type().equals("DRILL") || item.attributes().containsKey("drill_fuel"))) {
            return Optional.empty();
        }
        var lore = item.lore();
        var tank = TANK.compiled().matcher("");
        for (int start = 0; start < lore.size(); start++) {
            if (start > 0 && !lore.get(start - 1).isBlank()) continue;
            if (!tank.reset(lore.get(start).strip()).matches()) continue;
            int engine = end(lore, start) + 1;
            if (engine >= lore.size()) return Optional.empty();
            var motor = ENGINE.compiled().matcher(lore.get(engine).strip());
            if (!motor.matches()) return Optional.empty();
            int module = end(lore, engine) + 1;
            if (module >= lore.size() || lore.get(module).isBlank()) return Optional.empty();
            int stop = end(lore, module);
            String name = lore.get(module).strip();
            boolean missing = MODULE_NONE.compiled().matcher(name).matches();
            if (!missing && (!item.attributes().containsKey("drill_part_upgrade_module")
                    || TANK.compiled().matcher(name).matches() || ENGINE.compiled().matcher(name).matches()
                    || name.contains(":") || PART_HINT.compiled().matcher(name).matches())) return Optional.empty();

            var lines = new ArrayList<LoreLine>();
            var absent = new ArrayList<String>();
            if (!part(lore, start, engine - 1, true, tank.group("missing") != null, lines, absent)
                    || !part(lore, engine, module - 1, false, motor.group("missing") != null, lines, absent)) {
                return Optional.empty();
            }
            if (missing) {
                absent.add("upgrade module");
            } else {
                lines.add(LoreLine.of(new LoreSpan(name, TooltipLine.GREEN, false)));
            }
            if (!absent.isEmpty()) {
                String label = absent.size() == 3 ? "No drill parts" : "Missing: " + String.join(", ", absent);
                lines.add(LoreLine.of(new LoreSpan(label, TooltipLine.GRAY, false)));
            }
            if (stop + 1 < lore.size() && PART_HINT.compiled().matcher(lore.get(stop + 1).strip()).matches()) {
                stop = end(lore, stop + 1);
            }
            // A merged paragraph could otherwise swallow the fuel reading or menu fields.
            for (int i = module + 1; i < stop; i++) {
                if (lore.get(i).contains(":")) return Optional.empty();
            }
            return Optional.of(new LoreEdit(start, stop, lines));
        }
        return Optional.empty();
    }

    private static int end(List<String> lore, int start) {
        int i = start;
        while (i < lore.size() && !lore.get(i).isBlank()) i++;
        return i;
    }

    private static boolean part(List<String> lore, int start, int stop, boolean tank, boolean missing,
                                List<LoreLine> lines, List<String> absent) {
        int at = lines.size();
        if (missing) {
            for (int i = start + 1; i < stop; i++) {
                if (lore.get(i).contains(":")) return false;
            }
            absent.add(tank ? "fuel tank" : "engine");
            return true;
        }
        var stats = new StringBuilder();
        for (int i = start + 1; i < stop; i++) {
            String line = lore.get(i).strip();
            var stat = (tank ? TANK_SIZE : ENGINE_STAT).compiled().matcher(line);
            if (stat.matches()) {
                if (tank) {
                    long size = count(stat.group("size"));
                    if (size <= 0) return false;
                    stats.append(" · ").append(Format.shortNumber(size));
                } else {
                    stats.append(" · ").append(stat.group("stat"));
                }
            } else if (tank && (stat = TANK_COOLDOWN.compiled().matcher(line)).matches()) {
                stats.append(" · ").append(stat.group("cooldown")).append(" cooldown");
            } else {
                lines.add(LoreLine.original(i));
            }
        }
        var name = new LoreSpan(lore.get(start).strip(), TooltipLine.GREEN, false);
        lines.add(at, stats.isEmpty() ? LoreLine.of(name)
                : LoreLine.of(name, new LoreSpan(stats.toString(), TooltipLine.GRAY, false)));
        return true;
    }
}
