package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/** Coins and time of every activity, day by day, for the last 60 days. A day with an election has one part per mayor. */
final class PayDays {
    static final int KEPT = 60;

    /** @param term the SkyBlock year of the mayor's term */
    record Day(LocalDate date, int term) implements Comparable<Day> {
        @Override
        public int compareTo(Day other) {
            int by = date.compareTo(other.date);
            return by != 0 ? by : Integer.compare(term, other.term);
        }
    }

    static final class Sum {
        double coins;
        double seconds;
        /** The most that came in one go. */
        double best;

        void add(double coins, double seconds, double best) {
            this.coins += coins;
            this.seconds += seconds;
            this.best = Math.max(this.best, best);
        }
    }

    private final TreeMap<Day, Map<PayActivity, Sum>> days = new TreeMap<>();

    static PayDays read(String text) {
        var read = new PayDays();
        for (String line : text.split("\n")) {
            String[] parts = line.split(" ");
            if (parts.length != 6) continue;
            try {
                var activity = PayActivity.of(parts[2]);
                double coins = Long.parseLong(parts[3]), seconds = Long.parseLong(parts[4]), best = Long.parseLong(parts[5]);
                if (activity.isEmpty() || seconds < 0 || best < 0) continue;
                read.sum(new Day(LocalDate.parse(parts[0]), Integer.parseInt(parts[1])), activity.get()).add(coins, seconds, best);
            } catch (DateTimeException | NumberFormatException damaged) {
                // A damaged line is dropped, the rest stays.
            }
        }
        read.trim();
        return read;
    }

    private Sum sum(Day day, PayActivity activity) {
        return days.computeIfAbsent(day, d -> new EnumMap<>(PayActivity.class)).computeIfAbsent(activity, a -> new Sum());
    }

    void add(Day day, PayActivity activity, double coins, double seconds) {
        sum(day, activity).add(coins, seconds, Math.max(0, coins));
        trim();
    }

    private void trim() {
        while (!days.isEmpty() && days.firstKey().date().isBefore(days.lastKey().date().minusDays(KEPT - 1))) days.pollFirstEntry();
    }

    String save() {
        var text = new StringBuilder();
        days.forEach((day, sums) -> sums.forEach((activity, sum) -> {
            if (!text.isEmpty()) text.append('\n');
            text.append(day.date).append(' ').append(day.term).append(' ').append(activity.id()).append(' ')
                    .append(Math.round(sum.coins)).append(' ').append(Math.round(sum.seconds)).append(' ').append(Math.round(sum.best));
        }));
        return text.toString();
    }

    /** The day the first coin was timed, null before that. */
    LocalDate since() {
        return days.isEmpty() ? null : days.firstKey().date();
    }

    Map<PayActivity, PayRate> rates(Predicate<Day> in) {
        var sums = new EnumMap<PayActivity, Sum>(PayActivity.class);
        var paces = new EnumMap<PayActivity, List<Double>>(PayActivity.class);
        days.forEach((day, all) -> {
            if (in.test(day)) all.forEach((activity, sum) -> {
                sums.computeIfAbsent(activity, a -> new Sum()).add(sum.coins, sum.seconds, sum.best);
                if (sum.seconds >= PayRate.DAY_SECONDS) {
                    paces.computeIfAbsent(activity, a -> new ArrayList<>()).add(sum.coins * 3600 / sum.seconds);
                }
            });
        });
        return rates(sums, paces);
    }

    static Map<PayActivity, PayRate> rates(Map<PayActivity, Sum> sums, Map<PayActivity, List<Double>> paces) {
        var rates = new EnumMap<PayActivity, PayRate>(PayActivity.class);
        sums.forEach((activity, sum) -> {
            if (Math.round(sum.coins) == 0) return;
            var days = paces.getOrDefault(activity, List.of()).stream().sorted().toList();
            rates.put(activity, new PayRate(sum.coins, sum.seconds, sum.best, median(days), days.size()));
        });
        return rates;
    }

    private static double median(List<Double> sorted) {
        int n = sorted.size();
        return n == 0 ? 0 : (sorted.get((n - 1) / 2) + sorted.get(n / 2)) / 2;
    }
}
