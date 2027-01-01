package io.github.maltenn.skyblockultimate.features.dungeons;

import java.time.*;
import java.util.*;
import java.util.stream.LongStream;

/** One tier. The header carries lifetime totals independently of the bounded detail rows. */
final class KuudraRecordBook {
    static final int KEPT = 100;
    private final int tier;
    private final List<KuudraRecordRun> recent = new ArrayList<>();
    private long runs, timed, total, unfinished, best = -1, bestDate = -1;
    // Keep the current day's overflow when more than 100 runs finish in a day.
    private long overflowDate = -1, overflow;

    KuudraRecordBook(int tier) { this.tier = tier; }

    record Stats(long runs, long timed, long total, long unfinished, long best, long bestDate,
                 long today, Long typical, Long chest, Long trend, List<KuudraRecordRun> last) {
        long percent() { return Math.round(100.0 * unfinished / (runs + (double) unfinished)); }
        long latest() { return last.isEmpty() ? -1 : last.getFirst().millis(); }
    }

    void add(KuudraRecordRun run, ZoneId zone) {
        if (run.tier() != tier) throw new IllegalArgumentException("Wrong tier");
        runs++;
        if (run.millis() >= 0) {
            timed++;
            total += run.millis();
            if (best < 0 || run.millis() < best) {
                best = run.millis();
                bestDate = run.end();
            }
        }
        recent.addFirst(run);
        trim(zone);
    }

    private void trim(ZoneId zone) {
        while (recent.size() > KEPT) {
            long end = recent.removeLast().end();
            if (overflowDate < 0 || !day(end, zone).equals(day(overflowDate, zone))) overflow = 0;
            overflowDate = end;
            overflow++;
        }
    }

    List<KuudraRecordRun> newest(int count) { return recent.stream().limit(count).toList(); }
    void miss() { unfinished++; }
    void offer(long coins) { recent.set(0, recent.getFirst().offered(coins)); }
    long unfinished() { return unfinished; }
    long latestDate() { return recent.isEmpty() ? -1 : recent.getFirst().end(); }
    boolean empty() { return runs == 0 && unfinished == 0; }

    void merge(KuudraRecordBook pending, ZoneId zone) {
        if (pending.best >= 0 && (best < 0 || pending.best < best)) {
            best = pending.best;
            bestDate = pending.bestDate;
        }
        runs += pending.runs;
        timed += pending.timed;
        total += pending.total;
        unfinished += pending.unfinished;
        recent.addAll(0, pending.recent);
        trim(zone);
        if (pending.overflow > 0) {
            if (overflowDate < 0 || !day(overflowDate, zone).equals(day(pending.overflowDate, zone))) overflow = 0;
            overflowDate = pending.overflowDate;
            overflow += pending.overflow;
        }
    }

    private static LocalDate day(long at, ZoneId zone) {
        return Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
    }

    Stats stats(long now, ZoneId zone) {
        long start = day(now, zone).atStartOfDay(zone).toInstant().toEpochMilli();
        long today = recent.stream().filter(r -> r.end() >= start && r.end() <= now).count();
        if (overflowDate >= 0 && overflowDate >= start && overflowDate <= now) today += overflow;
        long[] times = recent.stream().mapToLong(KuudraRecordRun::millis).filter(t -> t >= 0).limit(20).toArray();
        Long trend = times.length < 10 ? null :
                median(Arrays.stream(times, 0, 5)) - median(Arrays.stream(times, 5, 10));
        Long chest = median(recent.stream().map(KuudraRecordRun::coins).filter(Objects::nonNull)
                .limit(20).mapToLong(Long::longValue));
        return new Stats(runs, timed, total, unfinished, best, bestDate, today, median(Arrays.stream(times)),
                chest, trend, recent.stream().limit(5).toList());
    }

    private static Long median(LongStream stream) {
        long[] sorted = stream.sorted().toArray();
        if (sorted.length == 0) return null;
        long a = sorted[(sorted.length - 1) / 2], b = sorted[sorted.length / 2];
        return (a & b) + ((a ^ b) >> 1);
    }

    String encode() {
        var out = new StringBuilder("1 " + runs + " " + timed + " " + total + " " + unfinished
                + " " + best + " " + bestDate + " " + overflowDate + " " + overflow);
        for (var r : recent) {
            out.append('\n').append(r.end()).append(' ').append(r.millis()).append(' ').append(r.lag());
            if (r.coins() != null) out.append(' ').append(r.coins());
        }
        return out.toString();
    }

    static KuudraRecordBook read(int tier, String label) {
        var book = new KuudraRecordBook(tier);
        if (label == null || label.isEmpty()) return book;
        var lines = label.lines().iterator();
        try {
            String[] h = lines.next().split(" ");
            if (h.length != 9 || !h[0].equals("1")) return book;
            book.runs = Long.parseLong(h[1]);
            book.timed = Long.parseLong(h[2]);
            book.total = Long.parseLong(h[3]);
            book.unfinished = Long.parseLong(h[4]);
            book.best = Long.parseLong(h[5]);
            book.bestDate = Long.parseLong(h[6]);
            book.overflowDate = Long.parseLong(h[7]);
            book.overflow = Long.parseLong(h[8]);
            if (book.runs < book.timed || book.timed < 0 || book.total < 0 || book.unfinished < 0
                    || book.overflow < 0 || book.overflow > book.runs || book.overflowDate < -1
                    || (book.timed == 0 ? book.best != -1 || book.bestDate != -1 || book.total != 0
                    : book.best < 0 || book.bestDate < 0 || book.best > book.total / book.timed))
                return new KuudraRecordBook(tier);
        } catch (NumberFormatException invalid) {
            return new KuudraRecordBook(tier);
        }
        while (lines.hasNext() && book.recent.size() < Math.min(KEPT, book.runs)) {
            String[] row = lines.next().split(" ");
            if (row.length != 3 && row.length != 4) continue;
            try {
                book.recent.add(new KuudraRecordRun(Long.parseLong(row[0]), tier, Long.parseLong(row[1]),
                        Long.parseLong(row[2]), row.length == 4 ? Long.valueOf(row[3]) : null));
            } catch (IllegalArgumentException damaged) {
                // A bad detail row cannot invalidate the lifetime header or its neighbours.
            }
        }
        return book;
    }
}
