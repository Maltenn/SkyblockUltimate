package io.github.maltenn.skyblockultimate.features.everyday;

import java.io.*;
import java.util.*;

final class DropBook {
    record Stats(long count, long lootshares, long firstMs, long lastMs, long lastSeq,
                 long gapSumMs, long gaps, long shortestGapMs, long bestMf, long mfSum, long mfN, double coins) {
        static final Stats EMPTY = new Stats(0, 0, 0, 0, 0, 0, 0, Long.MAX_VALUE, 0, 0, 0, 0);
    }

    record Seen(long total, long lsTotal, OptionalLong sinceMs, OptionalLong dropsSince,
                OptionalLong bestMf, OptionalDouble avgMf, boolean first, OptionalLong shortestGapMs,
                OptionalLong avgGapMs, long firstMs, double coins) {}

    record Recent(String item, long count, OptionalDouble value, long time, boolean lootshare) {}

    private final LinkedHashMap<String, Stats> items = new LinkedHashMap<>();
    private final Deque<Recent> recent = new ArrayDeque<>();
    private long seq;

    List<Recent> recent() {
        return List.copyOf(recent);
    }

    Seen record(DropLine line, OptionalDouble price, boolean shared, long now) {
        String key = line.item().toLowerCase(Locale.ROOT);
        Stats old = items.getOrDefault(key, Stats.EMPTY);
        boolean first = old.count == 0;
        long gap = first ? 0 : Math.max(0, now - old.lastMs);
        var mf = shared ? OptionalLong.empty() : line.magicFind();
        var value = price.isPresent() ? OptionalDouble.of(price.getAsDouble() * line.count()) : OptionalDouble.empty();
        Stats next = new Stats(old.count + line.count(), old.lootshares + (shared ? line.count() : 0),
                first ? now : old.firstMs, now, ++seq, old.gapSumMs + gap, old.gaps + (first ? 0 : 1),
                first ? Long.MAX_VALUE : Math.min(old.shortestGapMs, gap), Math.max(old.bestMf, mf.orElse(0)),
                old.mfSum + mf.orElse(0), old.mfN + (mf.isPresent() ? 1 : 0), old.coins + value.orElse(0));
        items.putLast(key, next);
        if (items.size() > 512) items.pollFirstEntry();
        recent.addFirst(new Recent(line.item(), line.count(), value, now, shared));
        if (recent.size() > 20) recent.removeLast();
        return new Seen(next.count, next.lootshares, first ? OptionalLong.empty() : OptionalLong.of(gap),
                first ? OptionalLong.empty() : OptionalLong.of(seq - old.lastSeq - 1),
                next.mfN == 0 ? OptionalLong.empty() : OptionalLong.of(next.bestMf),
                next.mfN == 0 ? OptionalDouble.empty() : OptionalDouble.of((double) next.mfSum / next.mfN), first,
                first ? OptionalLong.empty() : OptionalLong.of(next.shortestGapMs),
                first ? OptionalLong.empty() : OptionalLong.of(next.gapSumMs / next.gaps), next.firstMs, next.coins);
    }

    // Length-prefixed names keep punctuation and non-ASCII characters unambiguous in the tracker label.
    String save() {
        // Two lengths, sequence number, fixed-width fields and room for typical item names.
        var bytes = new ByteArrayOutputStream(16 + items.size() * 128 + recent.size() * 56);
        try (var out = new DataOutputStream(bytes)) {
            out.writeLong(seq);
            out.writeInt(items.size());
            for (var e : items.entrySet()) {
                out.writeUTF(e.getKey());
                Stats s = e.getValue();
                out.writeLong(s.count);
                out.writeLong(s.lootshares);
                out.writeLong(s.firstMs);
                out.writeLong(s.lastMs);
                out.writeLong(s.lastSeq);
                out.writeLong(s.gapSumMs);
                out.writeLong(s.gaps);
                out.writeLong(s.shortestGapMs);
                out.writeLong(s.bestMf);
                out.writeLong(s.mfSum);
                out.writeLong(s.mfN);
                out.writeDouble(s.coins);
            }
            out.writeInt(recent.size());
            for (Recent r : recent) {
                out.writeUTF(r.item);
                out.writeLong(r.count);
                out.writeDouble(r.value.orElse(Double.NaN));
                out.writeLong(r.time);
                out.writeBoolean(r.lootshare);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return "v1:" + Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    static DropBook load(String label) {
        if (label == null || !label.startsWith("v1:")) return new DropBook();
        var book = new DropBook();
        try (var in = new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(label.substring(3))))) {
            book.seq = in.readLong();
            int size = in.readInt();
            if (size < 0 || size > 512 || size > book.seq) return new DropBook();
            for (int i = 0; i < size; i++) {
                book.items.put(in.readUTF(), new Stats(in.readLong(), in.readLong(), in.readLong(), in.readLong(),
                        in.readLong(), in.readLong(), in.readLong(), in.readLong(), in.readLong(), in.readLong(),
                        in.readLong(), in.readDouble()));
            }
            int rows = in.readInt();
            if (rows != Math.min(20, book.seq) || book.items.size() != size) return new DropBook();
            for (int i = 0; i < rows; i++) {
                String name = in.readUTF();
                long count = in.readLong();
                double value = in.readDouble();
                book.recent.add(new Recent(name, count, Double.isNaN(value) ? OptionalDouble.empty()
                        : OptionalDouble.of(value), in.readLong(), in.readBoolean()));
            }
            return in.read() == -1 ? book : new DropBook();
        } catch (IllegalArgumentException | IOException ex) {
            return new DropBook();
        }
    }
}
