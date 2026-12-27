package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.features.foraging.ShardLevels.Rarity;
import io.github.maltenn.skyblockultimate.api.item.HuntingBoxStock;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.CRC32;

/** One profile. A search can confirm a count but cannot establish the contents of a page. */
final class BoxBook {
    record Coverage(int read, int pages, long minutes, boolean searching, int skipped) {
        int unread() { return pages - read; }
        boolean complete() { return pages > 0 && unread() == 0 && !searching && skipped == 0; }
    }

    /** @param hunting the player's Hunting level, or -1 while it is not known: then nothing counts as out of reach */
    record Rules(long extra, Set<String> keep, boolean sellMaxed, boolean includeSent, long hunting) {
        Rules(long extra, String names, boolean sellMaxed, boolean includeSent, long hunting) {
            this(extra, Arrays.stream(names.toLowerCase(Locale.ROOT).split(",")).map(String::strip)
                    .filter(name -> !name.isEmpty()).collect(Collectors.toUnmodifiableSet()), sellMaxed, includeSent, hunting);
        }

        /** The Hunting level still missing before this shard can be syphoned, 0 when nothing is in the way. */
        int needs(String id) {
            int level = hunting < 0 ? 0 : ShardCatalog.byId(id).map(ShardCatalog.Shard::hunting).orElse(0);
            return level > hunting ? level : 0;
        }

        long surplus(BoxShard shard, long amount) {
            if (shard.locked() || !keep.isEmpty() && keep.contains(shard.name().toLowerCase(Locale.ROOT))) return 0;
            if (shard.maxed()) return sellMaxed ? amount : 0;
            var cost = shard.toMax();
            return cost.isEmpty() ? 0 : Math.max(0, amount - cost.getAsInt() - extra);
        }
    }

    /** @param hunting the Hunting level it still needs, 0 when nothing is in the way */
    record Row(BoxShard shard, long amount, long pending, long surplus, OptionalDouble price, int hunting) {
        boolean ready() { return hunting == 0 && shard.ready(amount); }
        double value() { return amount * price.orElse(0); }
        double sell() { return surplus * price.orElse(0); }
    }

    record Totals(long shards, long kinds, long value, long unpriced, long surplus, long surplusValue,
                  long ready, long pending, List<Row> rows) {
        List<Row> sorted(String sort) {
            Comparator<Row> name = Comparator.comparing(r -> r.shard.name(), String.CASE_INSENSITIVE_ORDER);
            Comparator<Row> order = switch (sort) {
                case "name" -> name;
                case "value" -> Comparator.comparingDouble(Row::value).thenComparingLong(Row::amount).reversed();
                case "count" -> Comparator.comparingLong(Row::amount).reversed();
                default -> Comparator.comparingDouble(Row::sell).thenComparingLong(Row::surplus).reversed();
            };
            return rows.stream().filter(row -> (sort.equals("surplus") ? row.surplus : row.amount) > 0)
                    .sorted(order.thenComparing(name)).toList();
        }
    }

    /** Where a shard was read when it came from a search: results have no page of their own. */
    private static final int SEARCH = -2;

    /** Immutable, so its saved text is made once. */
    private static final class Entry {
        final BoxShard shard;
        final long pending, sentAt;
        final int home;
        private String text;

        Entry(BoxShard shard, long pending, long sentAt, int home) {
            this.shard = shard;
            this.pending = pending;
            this.sentAt = sentAt;
            this.home = home;
        }

        String text(String id) {
            if (text == null) text = checked(String.join("|", id, shard.name(), "" + shard.owned(), "" + shard.level(),
                    "" + shard.need().orElse(-1), shard.rarity().map(Enum::name).orElse(""), "" + shard.locked(),
                    "" + shard.page(), "" + shard.slot(), "" + pending, "" + sentAt, "" + home));
            return text;
        }
    }
    private final Map<String, Entry> entries = new TreeMap<>();
    private final Map<Integer, Long> reads = new TreeMap<>();
    private int pages;
    private long lastSearch;
    private boolean searching;
    private int skipped;

    /** Whether any shard differs from what was known. The time of the read always counts. */
    boolean merge(BoxReading.Reading reading, long now) {
        boolean changed = false;
        searching = reading.searching();
        skipped = reading.skipped();
        if (searching) {
            lastSearch = now;
            if (pages == 0) pages = reading.pages();
        } else {
            if (pages != reading.pages()) reads.clear();
            pages = reading.pages();
            if (skipped == 0) {
                var read = new HashSet<String>();
                for (var shard : reading.shards()) read.add(shard.id());
                changed = entries.entrySet().removeIf(e -> (pages == 1 || e.getValue().home == reading.page())
                        && !read.contains(e.getKey()));
                reads.put(reading.page(), now);
            } else {
                reads.remove(reading.page());
            }
        }
        // Results of a search have a place in the search, not on the page of that number.
        if (searching) entries.replaceAll((id, e) -> e.shard.page() != SEARCH ? e
                : new Entry(e.shard.onPage(e.home), e.pending, e.sentAt, e.home));
        for (var shard : reading.shards()) {
            var old = entries.get(shard.id());
            int home = searching ? (old == null ? -1 : old.home) : shard.page();
            var next = searching ? shard.onPage(SEARCH) : shard;
            if (old != null && old.pending == 0 && old.sentAt == 0 && old.home == home && old.shard.equals(next)) continue;
            entries.put(shard.id(), new Entry(next, 0, 0, home));
            changed = true;
        }
        return changed;
    }

    /** Whether our copy of this shard comes from another page than the one just read. */
    boolean elsewhere(String id, Object page) {
        var entry = entries.get(id);
        return entry != null && page instanceof Long read && entry.shard.page() != (searching ? SEARCH : read);
    }

    Coverage coverage(long now) {
        long oldest = reads.values().stream().mapToLong(Long::longValue).min().orElse(searching ? lastSearch : now);
        return new Coverage(reads.size(), pages, Math.max(0, now - oldest) / 60000, searching, skipped);
    }

    /** Return only a crossing, never another event for additions above the threshold. */
    Optional<BoxShard> sent(String id, String name, int count, long now) {
        var old = entries.get(id);
        BoxShard shard = old == null ? new BoxShard(name, id, 0, 0, OptionalInt.empty(), Optional.empty(),
                false, false, 0, -1) : old.shard;
        long before = old == null ? 0 : old.pending;
        entries.put(id, new Entry(shard, before + count, now, old == null ? -1 : old.home));
        long amount = shard.owned() + before;
        return !shard.ready(amount) && shard.ready(amount + count) ? Optional.of(shard) : Optional.empty();
    }

    Totals totals(Function<String, OptionalDouble> prices, Rules rules) {
        List<Row> rows = new ArrayList<>();
        long shards = 0, kinds = 0, missing = 0, surplus = 0, ready = 0, pending = 0;
        double value = 0, sell = 0;
        for (var entry : entries.values()) {
            var shard = entry.shard;
            pending += entry.pending;
            long amount = shard.owned() + (rules.includeSent ? entry.pending : 0);
            var row = new Row(shard, amount, entry.pending, rules.surplus(shard, amount), prices.apply(shard.id()),
                    rules.needs(shard.id()));
            rows.add(row);
            if (amount > 0) kinds++;
            shards += amount;
            if (row.price.isEmpty()) missing += amount;
            value += row.value();
            surplus += row.surplus;
            sell += row.sell();
            if (row.ready()) ready++;
        }
        return new Totals(shards, kinds, Math.round(value), missing, surplus, Math.round(sell), ready, pending,
                List.copyOf(rows));
    }

    Optional<BoxShard> shard(String id) {
        return Optional.ofNullable(entries.get(id)).map(entry -> entry.shard);
    }

    /** Whether every page was read after that time. */
    boolean readSince(long time) {
        return pages > 0 && reads.size() == pages && reads.values().stream().allMatch(read -> read > time);
    }

    /** How many of each shard there are by id, those sent since the last read included. */
    Map<String, Long> amounts() {
        Map<String, Long> out = new HashMap<>();
        entries.forEach((id, e) -> out.put(id, e.shard.owned() + e.pending));
        return out;
    }

    /** Shards sent since the box was last read. */
    long pending() {
        return entries.values().stream().mapToLong(entry -> entry.pending).sum();
    }

    /** Writes what changed and returns the labels that now hold this box. */
    Set<String> save(Tracker tracker, Set<String> before) {
        var labels = encode();
        for (String key : before) if (!labels.containsKey(key)) tracker.removeLabel(key);
        labels.forEach((key, text) -> {
            if (tracker.label(key).filter(text::equals).isEmpty()) tracker.setLabel(key, text);
        });
        return labels.keySet();
    }

    /** The same for other features, with when each was read. */
    List<HuntingBoxStock.Entry> stock() {
        return entries.entrySet().stream().map(e -> new HuntingBoxStock.Entry(e.getValue().shard.name(), e.getKey(),
                e.getValue().shard.owned() + e.getValue().pending, e.getValue().pending == 0,
                reads.getOrDefault(e.getValue().home, -1L))).toList();
    }

    // Check each label independently so a damaged stack never becomes sell advice.
    private static String checked(String body) {
        CRC32 crc = new CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        return body + "\n" + crc.getValue();
    }

    private static String body(String text) {
        int end = text.lastIndexOf('\n');
        String body = text.substring(0, end);
        CRC32 crc = new CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        if (!text.substring(end + 1).equals(Long.toString(crc.getValue()))) throw new IllegalArgumentException("Damaged box label");
        return body;
    }

    Map<String, String> encode() {
        Map<String, String> labels = new TreeMap<>();
        StringBuilder index = new StringBuilder("v1|").append(pages).append('|').append(searching)
                .append('|').append(lastSearch).append('|').append(skipped);
        reads.forEach((page, time) -> index.append('|').append(page).append(':').append(time));
        entries.forEach((id, e) -> {
            index.append('\n').append(id);
            labels.put(id, e.text(id));
        });
        if (pages > 0 || !entries.isEmpty()) labels.put("index", checked(index.toString()));
        return labels;
    }

    static BoxBook decode(Function<String, Optional<String>> label) {
        return decode(label, null);
    }

    /** Takes the shards whose label is still the same from {@code before}, which may be null. */
    static BoxBook decode(Function<String, Optional<String>> label, BoxBook before) {
        BoxBook book = new BoxBook();
        try {
            var index = label.apply("index");
            if (index.isEmpty()) return book;
            String text = body(index.get());
            int end = text.indexOf('\n');
            String[] header = (end < 0 ? text : text.substring(0, end)).split("\\|");
            if (!header[0].equals("v1")) return book;
            book.pages = Integer.parseInt(header[1]);
            book.searching = Boolean.parseBoolean(header[2]);
            book.lastSearch = Long.parseLong(header[3]);
            book.skipped = Integer.parseInt(header[4]);
            for (int i = 5; i < header.length; i++) {
                String[] stamp = header[i].split(":");
                book.reads.put(Integer.valueOf(stamp[0]), Long.valueOf(stamp[1]));
            }
            // Both list their ids in order, so most of them can be taken from before instead of cut out again.
            Iterator<String> ids = before == null ? Collections.emptyIterator() : before.entries.keySet().iterator();
            String next = ids.hasNext() ? ids.next() : null;
            while (end >= 0) {
                int start = end + 1;
                end = text.indexOf('\n', start);
                int length = (end < 0 ? text.length() : end) - start;
                String id = next != null && next.length() == length && text.startsWith(next, start) ? next
                        : text.substring(start, start + length);
                while (next != null && next.compareTo(id) <= 0) next = ids.hasNext() ? ids.next() : null;
                String raw = label.apply(id).orElse(null);
                var known = before == null ? null : before.entries.get(id);
                var saved = raw == null ? null : known != null && known.text(id).equals(raw) ? known
                        : decodeEntry(id, raw).orElse(null);
                if (saved == null) book.reads.clear();
                else if (saved.shard.id().equals(id)) book.entries.put(id, saved);
                else book.entries.putIfAbsent(saved.shard.id(), saved);
            }
            return book;
        } catch (IllegalArgumentException | IndexOutOfBoundsException corrupt) {
            return new BoxBook();
        }
    }

    private static Optional<Entry> decodeEntry(String id, String text) {
        try {
            String[] fields = body(text).split("\\|");
            if (!id.equals(fields[0]) || !ShardIds.saved(id, fields[1])) return Optional.empty();
            int level = Integer.parseInt(fields[3]);
            int need = Integer.parseInt(fields[4]);
            var shard = new BoxShard(fields[1], ShardIds.productId(fields[1]), Long.parseLong(fields[2]), level,
                    need < 0 ? OptionalInt.empty() : OptionalInt.of(need), Rarity.fromWord(fields[5]),
                    Boolean.parseBoolean(fields[6]), ShardLevels.maxed(level),
                    Integer.parseInt(fields[7]), Integer.parseInt(fields[8]));
            return Optional.of(new Entry(shard, Long.parseLong(fields[9]), Long.parseLong(fields[10]),
                    Integer.parseInt(fields[11])));
        } catch (IllegalArgumentException | IndexOutOfBoundsException corrupt) {
            return Optional.empty();
        }
    }
}
