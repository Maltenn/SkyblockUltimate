package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season;
import java.io.*;
import java.time.Instant;
import java.util.*;
import io.github.maltenn.skyblockultimate.features.garden.ContestRead.Date;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRead.*;

final class ContestBook {
    record Best(long score, long previous, double fortune) {
        /** What this best added. The perk grows with the score and stops at 100, where the old value is unknown. */
        double gained() {
            if (fortune >= 100 || score <= 0 || previous < 0 || previous >= score) return 0;
            return fortune * (score - previous) / score;
        }
    }
    record Stats(long count, long score, Map<Bracket, Long> brackets) {
        static final Stats EMPTY = new Stats(0, -1, Map.of());

        Stats plus(Entry entry) {
            var counts = new EnumMap<Bracket, Long>(Bracket.class);
            counts.putAll(brackets);
            entry.bracket().ifPresent(b -> counts.merge(b, 1L, Long::sum));
            return new Stats(count + 1, Math.max(score, entry.score().orElse(-1)), Map.copyOf(counts));
        }

        Optional<Bracket> best() {
            return brackets.keySet().stream().min(Comparator.naturalOrder());
        }
    }

    final NavigableMap<Long, Entry> recent = new TreeMap<>(Comparator.reverseOrder());
    final Map<String, Best> bests = new TreeMap<>();
    private final Map<String, Stats> folded = new TreeMap<>();
    // Keep just enough identity to avoid counting a revisited old page twice.
    private final Set<Long> archived = new TreeSet<>();
    record Waiting(int page, Optional<Bracket> bracket) {}
    final Map<Long, Waiting> waiting = new TreeMap<>();
    Instant seenAt;
    boolean complete;
    int page;
    int pages;
    long likely;
    long lastGuess = Long.MIN_VALUE;

    long unclaimed() { return waiting.size(); }

    void merge(List<Entry> entries, Instant now) {
        merge(entries, now, new Page(1, 1), Set.of(1));
    }

    void merge(List<Entry> entries, Instant now, Page current, Set<Integer> visited) {
        seenAt = now;
        page = current.number();
        pages = current.pages();
        complete = visited.size() == pages;
        likely = 0;
        waiting.entrySet().removeIf(row -> {
            int oldPage = row.getValue().page;
            if (oldPage != page && !(complete && oldPage > pages)) return false;
            recent.computeIfPresent(row.getKey(), (date, e) -> e.claimed());
            return true;
        });
        for (var e : entries) {
            long key = e.date().index();
            if (e.claimable()) waiting.put(key, new Waiting(page, e.bracket()));
            else waiting.remove(key);
            put(e);
        }
    }

    private void put(Entry entry) {
        long key = entry.date().index();
        if (archived.contains(key)) return;
        recent.put(key, entry);
        if (recent.size() > 600) {
            var oldest = recent.pollLastEntry();
            archived.add(oldest.getKey());
            var e = oldest.getValue();
            folded.put(e.crop(), folded.getOrDefault(e.crop(), Stats.EMPTY).plus(e));
        }
    }

    void claimed(String crop, int year, Season season, int day) {
        var date = new Date(year, season, day);
        waiting.remove(date.index());
        var old = recent.get(date.index());
        put(old == null ? new Entry(date, crop, OptionalLong.empty(), Optional.empty(), Map.of(), false, -1)
                : old.claimed());
    }

    Map<String, Stats> stats() {
        var result = new TreeMap<>(folded);
        for (var e : recent.values()) result.put(e.crop(), result.getOrDefault(e.crop(), Stats.EMPTY).plus(e));
        return result;
    }

    // Labels are independent length-prefixed binary records. Only install a fully decoded chunk.
    private interface Writer { void write(DataOutputStream out) throws IOException; }

    private static String encode(Writer writer) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeByte(1);
            writer.write(out);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    Map<String, String> encode() {
        var labels = new HashMap<String, String>();
        var list = List.copyOf(recent.values());
        for (int i = 0; i < list.size(); i += 100) {
            var chunk = list.subList(i, Math.min(i + 100, list.size()));
            labels.put("contests." + i / 100, encode(out -> {
                out.writeInt(chunk.size());
                for (var e : chunk) {
                    out.writeInt(e.date().year());
                    out.writeByte(e.date().season().ordinal());
                    out.writeByte(e.date().day());
                    out.writeUTF(e.crop());
                    out.writeLong(e.score().orElse(-1));
                    out.writeByte(e.bracket().map(Enum::ordinal).orElse(-1));
                    for (var b : Bracket.values()) out.writeLong(e.thresholds().getOrDefault(b, -1L));
                    out.writeInt(e.slot());
                }
            }));
        }
        labels.put("folded", encode(out -> {
            out.writeInt(folded.size());
            for (var row : folded.entrySet()) {
                out.writeUTF(row.getKey());
                var stats = row.getValue();
                out.writeLong(stats.count);
                out.writeLong(stats.score);
                for (var b : Bracket.values()) out.writeLong(stats.brackets.getOrDefault(b, 0L));
            }
            out.writeInt(archived.size());
            for (long key : archived) out.writeLong(key);
        }));
        labels.put("state", encode(out -> {
            out.writeUTF(seenAt == null ? "" : seenAt.toString());
            out.writeBoolean(complete);
            out.writeInt(page);
            out.writeInt(pages);
            out.writeLong(likely);
            out.writeLong(lastGuess);
            out.writeInt(bests.size());
            for (var row : bests.entrySet()) {
                out.writeUTF(row.getKey());
                out.writeLong(row.getValue().score);
                out.writeLong(row.getValue().previous);
                out.writeDouble(row.getValue().fortune);
            }
            out.writeInt(waiting.size());
            for (var row : waiting.entrySet()) {
                out.writeLong(row.getKey());
                out.writeInt(row.getValue().page);
                out.writeByte(row.getValue().bracket.map(Enum::ordinal).orElse(-1));
            }
        }));
        return labels;
    }

    private interface Reader { void read(DataInputStream in, ContestBook target) throws IOException; }

    private static ContestBook chunk(String label, Reader reader) {
        if (label == null) return new ContestBook();
        try (var in = new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(label)))) {
            var target = new ContestBook();
            if (in.readByte() == 1) {
                reader.read(in, target);
                if (in.available() == 0) return target;
            }
        } catch (IOException | RuntimeException invalid) {
            // Ignore a damaged label without losing the other pages.
        }
        return new ContestBook();
    }

    private static Optional<Bracket> bracket(DataInputStream in) throws IOException {
        int index = in.readByte();
        return index == -1 ? Optional.empty() : Optional.of(Bracket.values()[index]);
    }

    static ContestBook decode(Map<String, String> labels) {
        var book = chunk(labels.get("state"), (in, target) -> {
            String time = in.readUTF();
            target.seenAt = time.isEmpty() ? null : Instant.parse(time);
            target.complete = in.readBoolean();
            target.page = in.readInt();
            target.pages = in.readInt();
            target.likely = in.readLong();
            target.lastGuess = in.readLong();
            for (int n = in.readInt(); n > 0; n--) {
                target.bests.put(in.readUTF(), new Best(in.readLong(), in.readLong(), in.readDouble()));
            }
            for (int n = in.readInt(); n > 0; n--) {
                target.waiting.put(in.readLong(), new Waiting(in.readInt(), bracket(in)));
            }
        });
        var history = chunk(labels.get("folded"), (in, target) -> {
            for (int n = in.readInt(); n > 0; n--) {
                String crop = in.readUTF();
                long count = in.readLong();
                long score = in.readLong();
                var counts = new EnumMap<Bracket, Long>(Bracket.class);
                for (var b : Bracket.values()) {
                    long value = in.readLong();
                    if (value > 0) counts.put(b, value);
                }
                target.folded.put(crop, new Stats(count, score, Map.copyOf(counts)));
            }
            for (int n = in.readInt(); n > 0; n--) target.archived.add(in.readLong());
        });
        book.folded.putAll(history.folded);
        book.archived.addAll(history.archived);
        for (int i = 0; i < 6; i++) {
            var part = chunk(labels.get("contests." + i), (in, target) -> {
                int size = in.readInt();
                if (size > 100) throw new IOException();
                for (int n = 0; n < size; n++) {
                    var date = new Date(in.readInt(), Season.values()[in.readByte()], in.readByte());
                    String crop = in.readUTF();
                    long score = in.readLong();
                    var placed = bracket(in);
                    var thresholds = new EnumMap<Bracket, Long>(Bracket.class);
                    for (var b : Bracket.values()) {
                        long value = in.readLong();
                        if (value >= 0) thresholds.put(b, value);
                    }
                    target.put(new Entry(date, crop, score < 0 ? OptionalLong.empty() : OptionalLong.of(score),
                            placed, Map.copyOf(thresholds), book.waiting.containsKey(date.index()), in.readInt()));
                }
            });
            book.recent.putAll(part.recent);
        }
        return book;
    }
}
