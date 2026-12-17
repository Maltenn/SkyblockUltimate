package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.Optional;

/** Keep the first target so repeated packets cannot confirm their own estimate. */
record HotfLearn(int target, double power, String confidence) {
    static final HotfLearn EMPTY = new HotfLearn(0, 0, "unknown");

    Optional<Double> exponent() {
        return power > 0 ? Optional.of(power) : Optional.empty();
    }

    boolean mismatch() {
        return confidence.equals("mismatch");
    }

    HotfLearn observe(HotfPerk perk) {
        var price = perk.cost();
        int next = perk.level() + 1;
        String shape = HotfCosts.rule(perk.name()).shape();
        if (next < 2 || perk.state() == HotfPerk.State.LOCKED || price == null
                || !price.currency().equals(HotfCosts.WHISPERS)
                || !(shape.equals("power") || shape.equals("unknown"))) return this;
        long amount = price.amount();
        if (power > 0) {
            if ((long) Math.pow(next + 1, power) != amount) return new HotfLearn(next, 0, "mismatch");
            return next == target ? this : new HotfLearn(target, power, "learned");
        }
        if (amount <= 1 || (mismatch() && next == target)) return this;
        double guess = Math.round(1000 * Math.log(amount) / Math.log(next + 1)) / 1000.0;
        return (long) Math.pow(next + 1, guess) == amount ? new HotfLearn(next, guess, "learned_once") : this;
    }

    String saved() {
        return target + " " + power + " " + confidence;
    }

    static HotfLearn restore(String text) {
        try {
            String[] parts = text.split(" ");
            int level = Integer.parseInt(parts[0]);
            double e = Double.parseDouble(parts[1]);
            if (level >= 2 && level <= 1000) {
                if (parts[2].equals("mismatch")) return new HotfLearn(level, 0, "mismatch");
                if (e > 0 && e < 26 && (parts[2].equals("learned_once") || parts[2].equals("learned"))) {
                    return new HotfLearn(level, e, parts[2]);
                }
            }
        } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
            // A damaged label is not evidence.
        }
        return EMPTY;
    }
}
