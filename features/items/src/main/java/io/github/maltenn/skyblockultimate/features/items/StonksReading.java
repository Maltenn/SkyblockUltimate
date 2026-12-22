package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.api.skyblock.StonksPatterns.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

/** Missing bid/position is unknown (null), explicit None clears a previous reading (zero). */
record StonksReading(List<Rank> ranks, Long bid, Long position, Time left) {
    record Rank(String label, int count, long minimum) {}
    record Time(long seconds, int unit) {}
    private static final long FLOOR = 2_000_000;

    static StonksReading parse(List<String> lore) {
        var ranks = new ArrayList<Rank>();
        Long bid = null;
        Long position = null;
        Time left = null;
        Rank pending = null;
        for (String line : lore) {
            Matcher m;
            try {
                if ((m = RANK.compiled().matcher(line)).matches()) {
                    pending = null;
                    pending = rank(String.format(Locale.ROOT, "Top %,d", number(m.group("rank"))), m);
                } else if ((m = EVERYONE.compiled().matcher(line)).matches()) {
                    pending = rank("Everyone else", m);
                    if (pending != null) ranks.add(pending);
                } else if (pending != null && (m = MINIMUM.compiled().matcher(line)).matches()) {
                    long cost = Math.max(FLOOR, number(m.group("amount")));
                    if (!ranks.isEmpty() && pending == ranks.getLast()) ranks.removeLast();
                    ranks.add(new Rank(pending.label(), pending.count(), cost));
                    pending = null;
                } else {
                    pending = null;
                    if ((m = BID.compiled().matcher(line)).matches()) bid = number(m.group("amount"));
                    else if ((m = POSITION.compiled().matcher(line)).matches()) position = number(m.group("position"));
                    else if ((m = ENDS.compiled().matcher(line)).matches()) left = time(m.group("duration"));
                }
            } catch (NumberFormatException | ArithmeticException ignored) {
                pending = null; // A malformed amount must not spoil later rows.
            }
        }
        return new StonksReading(List.copyOf(ranks), bid, position, left);
    }

    private static Rank rank(String label, Matcher m) {
        String count = m.group("after");
        if (count == null) count = m.group("before");
        int amount = Integer.parseInt(count == null ? m.group("suffix") : count);
        return amount > 0 ? new Rank(label, amount, FLOOR) : null;
    }

    private static long number(String value) {
        return value == null ? 0 : Long.parseLong(value.replace(",", ""));
    }

    private static Time time(String text) {
        int smallest = Integer.MAX_VALUE;
        long seconds = 0;
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            int unit = switch (text.charAt(i)) {
                case 'd' -> 86400;
                case 'h' -> 3600;
                case 'm' -> 60;
                case 's' -> 1;
                default -> 0;
            };
            if (unit == 0) continue;
            long amount = Long.parseLong(text.substring(start, i).strip());
            seconds = Math.addExact(seconds, Math.multiplyExact(amount, unit));
            smallest = Math.min(smallest, unit);
            start = i + 1;
        }
        return seconds <= Long.MAX_VALUE / 2000 && smallest <= 86400 ? new Time(seconds, smallest) : null;
    }
}
