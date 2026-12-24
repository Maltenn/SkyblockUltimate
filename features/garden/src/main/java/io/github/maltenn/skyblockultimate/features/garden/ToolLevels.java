package io.github.maltenn.skyblockultimate.features.garden;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** How much XP a farming tool needs: {@code steps.get(level - 1)} leads from that level to the next. */
record ToolLevels(List<Long> steps, long capsule) {
    static final ToolLevels DEFAULT = load();
    /** From here on every further level takes an Overclocker 3000; below it, a better version of the tool. */
    static final int OVERCLOCK_FROM = 40;

    /** What a tool that no longer levels is waiting for. */
    enum Needs { UPGRADE, OVERCLOCK }

    private static ToolLevels load() {
        var steps = new ArrayList<Long>();
        long capsule = 0;
        try (var in = ToolLevels.class.getResourceAsStream("/data/garden/tool_levels.csv")) {
            for (String row : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (row.startsWith("#") || row.equals("level,xp")) continue;
                int comma = row.indexOf(',');
                long xp = Long.parseLong(row.substring(comma + 1));
                if (row.startsWith("capsule,")) capsule = xp;
                else if (Integer.parseInt(row.substring(0, comma)) == steps.size() + 1) steps.add(xp);
                else throw new IllegalStateException(row);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (steps.isEmpty() || capsule <= 0) throw new IllegalStateException("tool_levels.csv is incomplete");
        return new ToolLevels(List.copyOf(steps), capsule);
    }

    /** Whether the tool has no further level, so its XP goes into capsules. */
    boolean last(int level) {
        return level > steps.size();
    }

    /** XP from this level to the next, or to the next capsule at the last level. */
    long needed(int level) {
        return last(level) ? capsule : steps.get(level - 1);
    }

    /** A tool that can level does so on reaching the amount, so one that holds it and did not is stuck. */
    boolean stuck(ToolReading tool) {
        return !last(tool.level()) && tool.xp() >= needed(tool.level());
    }

    static Needs needs(int level) {
        return level >= OVERCLOCK_FROM ? Needs.OVERCLOCK : Needs.UPGRADE;
    }
}
