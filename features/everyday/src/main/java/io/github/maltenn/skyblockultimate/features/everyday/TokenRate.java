package io.github.maltenn.skyblockultimate.features.everyday;

/** Carnival Tokens per game over about the last ten games, so it follows a player who gets better. */
final class TokenRate {
    private static final int WINDOW = 10;
    private double average;
    private int games;

    void add(long tokens) {
        if (tokens <= 0) return;
        games = Math.min(WINDOW, games + 1);
        average += (tokens - average) / games;
    }

    /** Whole tokens per game, 0 while unknown. */
    long perGame() {
        return Math.round(average);
    }

    String encode() {
        return Math.round(average * 100) + ":" + games;
    }

    static TokenRate decode(String saved) {
        var rate = new TokenRate();
        String[] fields = saved.split(":", -1);
        if (fields.length != 2) return rate;
        try {
            long hundredths = Long.parseLong(fields[0]);
            int games = Integer.parseInt(fields[1]);
            if (hundredths > 0 && hundredths < 100_000_000 && games > 0 && games <= WINDOW) {
                rate.average = hundredths / 100.0;
                rate.games = games;
            }
        } catch (NumberFormatException damaged) {
            // Start counting again.
        }
        return rate;
    }
}
