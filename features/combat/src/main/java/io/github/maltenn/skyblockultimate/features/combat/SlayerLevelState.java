package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Optional;

/** Unknown totals and missing next goals use -1. A level announcement alone supplies neither. */
record SlayerLevelState(int level, long xp, long toNext, boolean maxed, String source) {
    String format() {
        return level + ";" + xp + ";" + toNext + ";" + maxed + ";" + source;
    }

    static Optional<SlayerLevelState> parse(String label) {
        String[] parts = label.split(";", -1);
        if (parts.length != 5) return Optional.empty();
        try {
            var state = new SlayerLevelState(Integer.parseInt(parts[0]), Long.parseLong(parts[1]),
                    Long.parseLong(parts[2]), Boolean.parseBoolean(parts[3]), parts[4]);
            if (state.level >= 0 && state.level <= 9 && state.xp >= -1 && state.toNext >= -1
                    && (!state.maxed || state.toNext == -1) && state.format().equals(label)
                    && (state.source.equals("chat") || state.source.equals("menu"))) {
                return Optional.of(state);
            }
        } catch (NumberFormatException ignored) {
            // A damaged label should not prevent the other five lines loading.
        }
        return Optional.empty();
    }

    record History(double average, long samples) {
        static Optional<History> parse(String label) {
            String[] parts = label.split(";", -1);
            if (parts.length != 2) return Optional.empty();
            try {
                double xp = Double.parseDouble(parts[0]);
                long count = Long.parseLong(parts[1]);
                if (Double.isFinite(xp) && xp > 0 && count > 0 && count < Long.MAX_VALUE) {
                    return Optional.of(new History(xp, count));
                }
            } catch (NumberFormatException ignored) {
                // Start over on the next measured reward.
            }
            return Optional.empty();
        }

        String format() {
            return average + ";" + samples;
        }

        History add(long sample) {
            return new History(average + 0.3 * (sample - average), samples + 1);
        }
    }
}
