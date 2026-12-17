package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class JerryClock {
    static final List<String> COLOURS = List.of("green", "blue", "purple", "golden");
    private final Map<String, Long> totals = new HashMap<>();
    private long lastSpawn = -1;
    private String lastColour = "";
    private long shortest = -1;
    private long learned = -1;

    record Found(String colour, long gapSeconds) {}

    long since(long now) {
        return lastSpawn < 0 ? -1 : Math.max(0, now - lastSpawn) / 1000;
    }

    String lastColour() {
        return lastColour;
    }

    long total(String colour) {
        return totals.getOrDefault(colour, 0L);
    }

    Found found(String colour, long now) {
        return found(colour, now, 360, true);
    }

    Found found(String colour, long now, long configured, boolean learn) {
        long gap = since(now);
        if (gap >= 0 && (shortest < 0 || gap < shortest)) shortest = gap;
        if (learn && gap >= 60 && gap < cooldown(configured, true) && now - lastSpawn <= 86_400_000L) {
            learned = gap;
        }
        totals.merge(colour, 1L, Long::sum);
        lastSpawn = now;
        lastColour = colour;
        return new Found(colour, gap);
    }

    long cooldown(long configured, boolean learn) {
        return learn && learned > 0 ? Math.min(configured, learned) : configured;
    }

    long remaining(long now, long cooldown) {
        return lastSpawn < 0 ? 0 : Math.max(0, cooldown - since(now));
    }

    String save() {
        var data = new StringBuilder("v1;").append(lastSpawn).append(';').append(lastColour)
                .append(';').append(shortest).append(';').append(learned);
        for (String colour : COLOURS) data.append(';').append(total(colour));
        return data.toString();
    }

    static JerryClock load(String data) {
        if (data == null) return new JerryClock();
        String[] parts = data.split(";", -1);
        if (parts.length != 5 + COLOURS.size() || !"v1".equals(parts[0]) || !COLOURS.contains(parts[2])) {
            return new JerryClock();
        }
        try {
            var clock = new JerryClock();
            clock.lastSpawn = Long.parseLong(parts[1]);
            clock.lastColour = parts[2];
            clock.shortest = Long.parseLong(parts[3]);
            clock.learned = Long.parseLong(parts[4]);
            if (clock.lastSpawn < 0 || clock.shortest < -1
                    || clock.learned != -1 && (clock.learned < 60 || clock.learned >= 1800)) return new JerryClock();
            for (int i = 0; i < COLOURS.size(); i++) {
                long count = Long.parseLong(parts[5 + i]);
                if (count < 0) return new JerryClock();
                clock.totals.put(COLOURS.get(i), count);
            }
            return clock.total(clock.lastColour) > 0 ? clock : new JerryClock();
        } catch (NumberFormatException ignored) {
            return new JerryClock();
        }
    }
}
