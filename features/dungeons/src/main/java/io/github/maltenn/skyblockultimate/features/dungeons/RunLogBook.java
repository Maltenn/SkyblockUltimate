package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.UnaryOperator;
import java.util.function.ToLongFunction;
import java.util.regex.Pattern;

/** Finished Catacombs runs of one profile, newest first. */
final class RunLogBook {
    static final int KEPT = 100;
    /** A longer pause between two runs ends the row of runs that the hourly rate is made from. */
    static final long PAUSE_MILLIS = 15 * 60_000;
    private static final String VERSION = "1";
    private static final Pattern FLOOR = Pattern.compile("E|[FM][1-7]|-");
    private static final Pattern MATES = Pattern.compile("\\w{1,16}(?:,\\w{1,16}){0,3}");
    private static final Pattern RANK = Pattern.compile("S\\+|[SABCD]");

    /**
     * @param end when its score came, in milliseconds
     * @param secrets the player's own, -1 when nothing could be read
     * @param exact whether Hypixel's summary gave the secrets, and not our count
     * @param deaths the player's own, -1 when the mod did not see the run from its start
     * @param cls the letter of the class, empty when unknown
     * @param mates the names of the teammates at the end, empty when unknown or not to be kept
     */
    record Run(long end, String floor, long seconds, long score, String rank, boolean won, long secrets, boolean exact,
               long deaths, String cls, List<String> mates) {
        Run { mates = List.copyOf(mates); }
        @Override public String toString() { return floor + " " + end + " " + rank; }
        Run(long end, String floor, long seconds, long score, String rank, boolean won, long secrets, boolean exact,
            long deaths, String cls) {
            this(end, floor, seconds, score, rank, won, secrets, exact, deaths, cls, List.of());
        }
        Run victory() { return new Run(end, floor, seconds, score, rank, true, secrets, exact, deaths, cls, mates); }
        Run secrets(long count, boolean sure) {
            return new Run(end, floor, seconds, score, rank, won, count, sure, deaths, cls, mates);
        }
        Run with(List<String> names) {
            return new Run(end, floor, seconds, score, rank, won, secrets, exact, deaths, cls, names);
        }
    }

    private final List<Run> runs = new ArrayList<>();

    boolean empty() { return runs.isEmpty(); }
    Run newest() { return runs.isEmpty() ? null : runs.getFirst(); }

    void add(Run run) {
        runs.addFirst(run);
        while (runs.size() > KEPT) runs.removeLast();
    }

    /** Hypixel may tell the rest a moment after the score. */
    void complete(UnaryOperator<Run> change) { runs.set(0, change.apply(runs.getFirst())); }

    void forgetMates() { runs.replaceAll(run -> run.with(List.of())); }

    /** Runs from before the profile was known are newer than the saved ones. */
    void merge(RunLogBook early) {
        early.runs.reversed().forEach(this::add);
    }

    List<Run> of(String floor) {
        return runs.stream().filter(r -> floor.isEmpty() || r.floor.equals(floor)).toList();
    }

    List<String> floors() {
        return runs.stream().map(Run::floor).filter(f -> !f.isEmpty()).distinct().sorted().toList();
    }

    /** Runs per hour over the latest runs without a long pause, from the start of the first. Empty for a single run. */
    static OptionalDouble perHour(List<Run> newestFirst) {
        return perHour(newestFirst, Run::end, r -> r.seconds * 1000);
    }

    static <T> OptionalDouble perHour(List<T> newestFirst, ToLongFunction<T> end, ToLongFunction<T> duration) {
        int count = 0;
        long start = 0;
        for (var run : newestFirst) {
            long at = end.applyAsLong(run), millis = duration.applyAsLong(run);
            if (millis <= 0 || count > 0 && (start - at > PAUSE_MILLIS || at > start + 60_000)) break;
            start = at - millis;
            count++;
        }
        if (count < 2) return OptionalDouble.empty();
        return OptionalDouble.of(count * 3_600_000.0 / (end.applyAsLong(newestFirst.getFirst()) - start));
    }

    static long typical(List<Run> won) {
        long[] times = won.stream().mapToLong(Run::seconds).filter(s -> s > 0).sorted().toArray();
        return times.length == 0 ? 0 : (times[(times.length - 1) / 2] + times[times.length / 2]) / 2;
    }

    String encode() {
        var out = new StringBuilder(VERSION);
        for (var r : runs) {
            out.append('\n').append(r.end).append(' ').append(r.floor.isEmpty() ? "-" : r.floor).append(' ').append(r.seconds)
                    .append(' ').append(r.score).append(' ').append(r.rank).append(' ').append(r.won ? 1 : 0).append(' ')
                    .append(r.secrets).append(' ').append(r.exact ? 1 : 0).append(' ').append(r.deaths).append(' ')
                    .append(r.cls.isEmpty() ? "-" : r.cls);
            if (!r.mates.isEmpty()) out.append(' ').append(String.join(",", r.mates));
        }
        return out.toString();
    }

    /** A damaged line costs that run only. */
    static RunLogBook read(String label) {
        var book = new RunLogBook();
        var lines = label.lines().toList();
        if (lines.isEmpty() || !lines.getFirst().equals(VERSION)) return book;
        for (String line : lines.subList(1, lines.size())) {
            var run = row(line.split(" ", -1));
            if (run != null && book.runs.size() < KEPT) book.runs.add(run);
        }
        return book;
    }

    private static Run row(String[] f) {
        // Runs without known teammates, and those from before they were kept, end after the class.
        if (f.length != 10 && (f.length != 11 || !MATES.matcher(f[10]).matches()) || !FLOOR.matcher(f[1]).matches() || !RANK.matcher(f[4]).matches()) return null;
        boolean known = f[9].equals("-") || Arrays.stream(DungeonClass.values()).anyMatch(c -> c.letter.equals(f[9]));
        try {
            var run = new Run(Long.parseLong(f[0]), f[1].equals("-") ? "" : f[1], Long.parseLong(f[2]), Long.parseLong(f[3]), f[4],
                    f[5].equals("1"), Long.parseLong(f[6]), f[7].equals("1"), Long.parseLong(f[8]), f[9].equals("-") ? "" : f[9],
                    f.length == 11 ? List.of(f[10].split(",")) : List.of());
            boolean sane = known && run.end > 0 && run.seconds >= 0 && run.seconds <= 86_400 && run.score >= 0 && run.score <= 1000
                    && run.secrets >= -1 && run.secrets <= 1000 && run.deaths >= -1 && run.deaths <= 1000;
            return sane ? run : null;
        } catch (NumberFormatException damaged) {
            return null;
        }
    }
}
