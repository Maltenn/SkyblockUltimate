package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import java.util.ArrayList;
import java.util.List;

/**
 * What an account pays: each part of the balance at the rate of its bracket, times the Museum bonus. A co-op member's
 * own account has the same brackets at a fifth of the size ({@code scale} 0.2). Checked to the coin against both
 * accounts of the recording of 2026-12-14; its list of transactions also shows that the balance at the payout counts,
 * however short the coins were there.
 */
record BankRules(List<Bracket> brackets, double bonus) {
    /** One part of the balance, up to {@code end}, at {@code rate} (0.02 for 2%) before the bonus. */
    record Bracket(double end, double rate) {}

    static final double OWN_SCALE = 0.2;
    /** Below this rate a deposit is not worth a trip: 6M would earn 6k. */
    private static final double WORTHWHILE = 0.001;

    /** Every account pays at least this, so it is a safe guess before the bank was opened once. */
    static final BankRules STARTER = new BankRules(List.of(new Bracket(10e6, 0.02), new Bracket(15e6, 0.01)), 1);
    static final double STARTER_LIMIT = 50e6;

    double interest(double balance, double scale) {
        double sum = 0;
        double start = 0;
        for (Bracket bracket : brackets) {
            double end = bracket.end() * scale;
            if (balance <= start) break;
            sum += (Math.min(balance, end) - start) * bracket.rate();
            start = end;
        }
        return sum * bonus;
    }

    /** The balance up to which another coin still earns well. */
    double goodEnd(double scale) {
        double end = 0;
        for (Bracket bracket : brackets) {
            if (bracket.rate() < WORTHWHILE * 0.999) break;
            end = bracket.end();
        }
        return end * scale;
    }

    /** The balance above which the account pays nothing more. */
    double lastEnd(double scale) {
        return brackets.getLast().end() * scale;
    }

    /** The bracket the next coin falls in, or null above the last one. */
    Bracket at(double balance, double scale) {
        for (Bracket bracket : brackets) {
            if (balance < bracket.end() * scale) return bracket;
        }
        return null;
    }

    String save() {
        var text = new StringBuilder().append(bonus);
        for (Bracket bracket : brackets) text.append(';').append(bracket.end()).append(':').append(bracket.rate());
        return text.toString();
    }

    /** Null for a damaged label. */
    static BankRules load(String text) {
        String[] parts = text.split(";");
        double bonus = SavedNumbers.decimal(parts[0]).orElse(0.0);
        var brackets = new ArrayList<Bracket>();
        double start = 0;
        for (int i = 1; i < parts.length; i++) {
            int colon = parts[i].indexOf(':');
            if (colon < 0) return null;
            double end = SavedNumbers.decimal(parts[i].substring(0, colon)).orElse(0.0);
            double rate = SavedNumbers.decimal(parts[i].substring(colon + 1)).orElse(0.0);
            if (end <= start || rate <= 0) return null;
            brackets.add(new Bracket(end, rate));
            start = end;
        }
        return bonus <= 0 || brackets.isEmpty() ? null : new BankRules(List.copyOf(brackets), bonus);
    }
}
