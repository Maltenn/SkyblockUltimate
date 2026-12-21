package io.github.maltenn.skyblockultimate.features.world;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/** One reward per label. Order is profile-wide so simultaneous drops retain arrival order. */
record DianaMagicBook(int year, Stats term, Stats profile) {
    static final int LIMIT = 100_000;
    private static final int HISTORY = 10;
    private static final long MAX_COUNT = 1_000_000_000_000L;

    record Sample(long value, long millis) {}

    record Stats(long drops, long shared, long order, long sampleOrder, long best, long sum,
                 long samples, List<Sample> history) {
        static final Stats EMPTY = new Stats(0, 0, 0, 0, -1, 0, 0, List.of());

        long last() { return history.isEmpty() ? -1 : history.getLast().value; }

        double average() { return mean(sum, samples); }

        Long trend() {
            int end = history.size();
            if (end < 6) return null;
            long delta = 0;
            for (int i = end - 3; i < end; i++) delta += history.get(i).value - history.get(i - 3).value;
            return Math.round(delta / 3.0);
        }

        Stats add(long count, long mf, boolean share, long sequence, long millis) {
            long amount = Math.clamp(count, 1L, MAX_COUNT);
            long own = share ? drops : Math.min(MAX_COUNT, drops + amount);
            long others = share ? Math.min(MAX_COUNT, shared + amount) : shared;
            if (share || mf <= 0 || mf > LIMIT || samples == MAX_COUNT)
                return new Stats(own, others, sequence, sampleOrder, best, sum, samples, history);
            var next = new ArrayList<>(history);
            if (next.size() == HISTORY) next.removeFirst();
            next.add(new Sample(mf, millis));
            return new Stats(own, others, sequence, sequence, Math.max(best, mf), sum + mf,
                    samples + 1, List.copyOf(next));
        }

        String encode() {
            var out = new StringJoiner(",");
            for (long n : new long[]{drops, shared, order, sampleOrder, best, sum, samples})
                out.add(Long.toString(n));
            for (var sample : history) out.add(Long.toString(sample.value)).add(Long.toString(sample.millis));
            return out.toString();
        }

        static Stats decode(String text) {
            String[] parts = text.split(",", -1);
            if (parts.length < 7 || parts.length > 7 + 2 * HISTORY || parts.length % 2 == 0)
                throw new IllegalArgumentException();
            long[] n = new long[parts.length];
            for (int i = 0; i < n.length; i++) n[i] = Long.parseLong(parts[i]);
            var history = new ArrayList<Sample>();
            long recent = 0, peak = -1;
            for (int i = 7; i < n.length; i += 2) {
                if (n[i] < 1 || n[i] > LIMIT) throw new IllegalArgumentException();
                recent += n[i];
                peak = Math.max(peak, n[i]);
                history.add(new Sample(n[i], n[i + 1]));
            }
            var s = new Stats(n[0], n[1], n[2], n[3], n[4], n[5], n[6], List.copyOf(history));
            long older = s.samples - history.size();
            if (s.drops < 0 || s.drops > MAX_COUNT || s.shared < 0 || s.shared > MAX_COUNT
                    || s.order < s.sampleOrder || s.sampleOrder < s.samples || s.order > 20 * MAX_COUNT
                    || (s.order == 0) != (s.drops + s.shared == 0)
                    || (s.sampleOrder == 0) != (s.samples == 0) || s.samples > s.drops
                    || history.size() != Math.min(HISTORY, s.samples)
                    || s.best > LIMIT || s.best < peak || (older == 0 && s.best != peak)
                    || s.sum < recent + older || s.sum > recent + older * s.best)
                throw new IllegalArgumentException();
            return s;
        }
    }

    static double mean(long sum, long samples) {
        return samples == 0 ? -1 : Math.round((double) sum / samples * 10) / 10.0;
    }

    Stats scope(boolean lifetime) { return lifetime ? profile : term; }

    DianaMagicBook advance(int current) {
        return current > year ? new DianaMagicBook(current, Stats.EMPTY, profile) : this;
    }

    DianaMagicBook add(Instant now, long sequence, long count, long mf, boolean share) {
        var current = advance(MythTerm.termYear(now));
        return new DianaMagicBook(current.year,
                current.term.add(count, mf, share, sequence, now.toEpochMilli()),
                profile.add(count, mf, share, sequence, now.toEpochMilli()));
    }

    String label() {
        String data = "1;" + year + ";" + term.encode() + ";" + profile.encode();
        return data + ";" + Integer.toHexString(data.hashCode());
    }

    static DianaMagicBook read(String label, int year) {
        var empty = new DianaMagicBook(year, Stats.EMPTY, Stats.EMPTY);
        if (label == null || label.length() > 1024) return empty;
        String[] parts = label.split(";", -1);
        if (parts.length != 5 || !parts[0].equals("1")) return empty;
        // Catch accidental edits even when the damaged field is still a plausible number.
        String data = label.substring(0, label.lastIndexOf(';'));
        if (!parts[4].equals(Integer.toHexString(data.hashCode()))) return empty;
        try {
            var term = Stats.decode(parts[2]);
            var profile = Stats.decode(parts[3]);
            if (term.drops > profile.drops || term.shared > profile.shared || term.samples > profile.samples
                    || term.best > profile.best || term.sum > profile.sum || term.order > profile.order)
                return empty;
            return new DianaMagicBook(Integer.parseInt(parts[1]), term, profile).advance(year);
        } catch (IllegalArgumentException invalid) {
            return empty;
        }
    }
}
