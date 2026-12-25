package io.github.maltenn.skyblockultimate.features.garden;

/** Sowdust gained between exact balances, over the seconds farmed up to the last of them. */
final class SowdustPace {
    /** Less farming than this says little about an hour. */
    static final long MEASURE = 60;
    /** The crop stays known this long after the last break: not farmed time. */
    private static final long IDLE = FarmingRate.IDLE.toSeconds();

    private long balance = -1;
    private long gained;
    private long farmed;
    private long run;
    private long measuredGain;
    private long measuredSeconds;

    long balance() {
        return balance;
    }

    /** All Sowdust gained, from farming or the Greenhouse. */
    long gained() {
        return gained;
    }

    void second(boolean farming) {
        if (farming) {
            farmed++;
            run++;
        } else if (run > 0) {
            farmed = Math.max(measuredSeconds, farmed - Math.min(run, IDLE));
            run = 0;
        }
    }

    void read(long next) {
        long gain = balance < 0 ? 0 : next - balance;
        boolean first = balance < 0;
        balance = next;
        if (first) {
            // Time farmed before the first balance has no gain to go with it.
            farmed = 0;
            return;
        }
        if (gain < 0) farmed = measuredSeconds; // Spent: what came in before it is unknown.
        if (gain <= 0) return;
        gained += gain;
        // Without farming in between it came from the Greenhouse: no part of the pace.
        if (farmed == measuredSeconds) return;
        measuredGain += gain;
        measuredSeconds = farmed;
    }

    long perHour() {
        return measuredSeconds < MEASURE ? 0 : Math.round(measuredGain * 3600.0 / measuredSeconds);
    }
}
