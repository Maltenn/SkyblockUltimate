package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.features.foraging.AttributeRead.Advanced;
import io.github.maltenn.skyblockultimate.features.foraging.AttributeRead.Page;
import io.github.maltenn.skyblockultimate.features.foraging.AttributeRead.Total;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.zip.CRC32;

/** One profile. Page coverage and stock deductions have independent reset points. */
final class AttributeBook {
    private static final int LIMIT = 400;
    record Coverage(int read, int pages, long minutes, boolean stale, boolean filtered, Advanced advanced) {
        boolean complete() { return pages > 0 && read == pages && !filtered && !stale; }
    }
    /** How much older than the last look the saved time may be. */
    static final long SAVED_WITHIN = 3_600_000;

    /** Immutable, so its saved text is made once. */
    static final class Saved {
        private final AttributeEntry entry;
        private final long time;
        private final boolean chat;
        private final long spent;
        /** The time in the saved text: that of the look before, while nothing else changed since. */
        private long savedAt;
        private String text;

        Saved(AttributeEntry entry, long time, boolean chat, long spent) {
            this.entry = entry;
            this.time = time;
            this.chat = chat;
            this.spent = spent;
            savedAt = time;
        }

        /** The same shard seen again in the menu. What it says is saved anew when more than the time changed. */
        Saved seen(AttributeEntry now, long at, long totalsAt) {
            var next = new Saved(now, at, false, spent);
            // Both times on the same side of the last totals, so a restart does not change what the overview trusts.
            if (!chat && at >= savedAt && at - savedAt < SAVED_WITHIN && savedAt > totalsAt == at > totalsAt
                    && entry.equals(now)) {
                next.text = text();
                next.savedAt = savedAt;
            }
            return next;
        }

        AttributeEntry entry() { return entry; }
        long time() { return time; }
        long spent() { return spent; }

        private String text() {
            var e = entry;
            if (text == null) text = seal(String.join("\n", e.name(), e.shard(), e.rarity().map(Enum::name).orElse(""),
                    "" + e.number(), e.category().orElse(""), "" + e.level(), "" + e.need(), "" + e.toMax(),
                    e.enabled().map(String::valueOf).orElse(""), "" + e.syphonable(), "" + e.slot(),
                    "" + savedAt, "" + chat, "" + spent));
            return text;
        }
    }
    private final Map<String, Saved> entries = new TreeMap<>();
    /** The levels by shard, until an entry changes. */
    private Map<String, AttributeLevels.Level> levels;
    /** The oldest reading, or -1 until it is worked out again. */
    private long oldest = -1;
    /** From the save: every shard was seen at or after this. Its own saved time may be an hour behind. */
    private long seenSince;
    private final Map<Integer, Long> reads = new TreeMap<>();
    private int pages, unmapped;
    private Advanced advanced = Advanced.UNKNOWN;
    private boolean stale, filtered;
    private long lastSyphon = -1;
    private long totalsAt = -1;
    private Optional<Total> found = Optional.empty(), maxed = Optional.empty(), xp = Optional.empty();

    Collection<Saved> entries() { return Collections.unmodifiableCollection(entries.values()); }
    /** Every known level. The same instance until something was read or syphoned. */
    AttributeLevels levels(boolean complete) {
        if (levels == null) {
            var next = new HashMap<String, AttributeLevels.Level>();
            for (var saved : entries.values()) {
                var e = saved.entry;
                next.put(e.id(), new AttributeLevels.Level(e.name(), e.level(), e.need(), e.toMax(),
                        e.enabled().orElse(true)));
            }
            levels = Map.copyOf(next);
        }
        if (oldest < 0) {
            oldest = entries.isEmpty() ? totalsAt : Long.MAX_VALUE;
            for (var saved : entries.values()) oldest = Math.min(oldest, Math.max(saved.time, seenSince));
        }
        return new AttributeLevels(levels, complete, oldest);
    }

    Optional<Total> found() { return found; }
    Optional<Total> maxed() { return maxed; }
    Optional<Total> xp() { return xp; }
    int unmapped() { return unmapped; }

    boolean preferLead(long known) {
        return found.filter(t -> t.all() > known).isPresent()
                || entries.values().stream().noneMatch(s -> s.time > totalsAt);
    }

    void merge(Page page, long now) {
        oldest = -1;
        if (pages != page.pages() || advanced != page.advanced()) reads.clear();
        pages = page.pages();
        advanced = page.advanced();
        filtered = page.filtered();
        boolean partial = page.skipped() > 0;
        boolean totals = page.found().isPresent() || page.maxed().isPresent() || page.xp().isPresent();
        if (totals) totalsAt = now;
        for (var entry : page.entries()) {
            var old = entries.get(entry.id());
            if (old == null && entries.size() >= LIMIT) {
                partial = true;
                continue;
            }
            if (old == null || !old.entry.equals(entry)) levels = null;
            entries.put(entry.id(), old == null ? new Saved(entry, now, false, 0) : old.seen(entry, now, totalsAt));
        }
        if (!filtered) {
            if (partial) reads.remove(page.page());
            else reads.put(page.page(), now);
            if (reads.size() == pages) stale = false;
        }
        if (totals) {
            found = page.found().or(() -> found);
            maxed = page.maxed().or(() -> maxed);
            xp = page.xp().or(() -> xp);
        }
    }

    Coverage coverage(long now) {
        long oldest = reads.values().stream().mapToLong(Long::longValue).min().orElse(now);
        return new Coverage(reads.size(), pages, reads.isEmpty() ? -1 : Math.max(0, now - oldest) / 60000,
                stale, filtered, advanced);
    }

    private void missed() {
        stale = true;
        reads.clear();
    }

    boolean more(long now) {
        if (lastSyphon < 0 || now < lastSyphon || now - lastSyphon > 3000) return false;
        missed();
        return true;
    }

    Optional<AttributeEntry> named(String name) {
        return entries.values().stream().map(Saved::entry)
                .filter(e -> e.syphonable() && e.name().equalsIgnoreCase(name)).findFirst();
    }

    private static Total adjust(Total total, int delta) {
        return new Total(Math.clamp((long) total.have() + delta, 0, total.all()), total.all());
    }

    OptionalInt syphon(String name, int count, int level, int need, long now) {
        lastSyphon = now;
        var known = named(name);
        // Without Advanced Mode an unlock may be the first time we see the attribute.
        if (known.isEmpty() && entries.size() < LIMIT && coverage(now).complete()) {
            known = ShardCatalog.byAttribute(name).filter(s -> !entries.containsKey(s.id()))
                    .flatMap(ShardCatalog.Shard::unlock);
            known.ifPresent(e -> entries.put(e.id(), new Saved(e, now, true, 0)));
        }
        if (known.isEmpty()) {
            unmapped++;
            missed();
            return OptionalInt.empty();
        }
        var e = known.get();
        int remaining = ShardLevels.maxed(level) ? 0 : need;
        int total = ShardLevels.maxed(level) ? 0 : e.rarity()
                .map(r -> ShardLevels.toMax(r, level, remaining).orElse(-1)).orElse(-1);
        var next = e.update(level, remaining, total, e.enabled());
        levels = null;
        oldest = -1;
        entries.put(e.id(), new Saved(next, now, true, entries.get(e.id()).spent + count));
        // Keep the lead useful even when only one page has been seen.
        found = found.map(t -> adjust(t, Integer.signum(level) - Integer.signum(e.level())));
        maxed = maxed.map(t -> adjust(t, Boolean.compare(next.maxed(), e.maxed())));
        xp = xp.map(t -> adjust(t, level - e.level()));
        return OptionalInt.of(e.level());
    }

    boolean toggle(String name, boolean enabled, long now) {
        var known = named(name);
        if (known.isEmpty()) return false;
        var e = known.get();
        levels = null;
        oldest = -1;
        entries.put(e.id(), new Saved(e.update(e.level(), e.need(), e.toMax(), Optional.of(enabled)),
                now, true, entries.get(e.id()).spent));
        return true;
    }

    /** Keep what was spent of shards the box still shows as they were before (on a page not read now). */
    void boxRead(Predicate<String> old) {
        entries.replaceAll((id, s) -> s.spent == 0 || old.test(id) ? s : new Saved(s.entry, s.time, s.chat, 0));
    }

    // One field per line. Names come from a bounded single-line alphabet.
    private static String seal(String body) {
        var crc = new CRC32();
        crc.update(body.getBytes(StandardCharsets.UTF_8));
        return crc.getValue() + "\n" + body;
    }

    private static Iterator<String> fields(String label) {
        String body = label.substring(label.indexOf('\n') + 1);
        if (!seal(body).equals(label)) throw new IllegalArgumentException("Bad attribute checksum");
        return body.lines().iterator();
    }

    private static String total(Optional<Total> total) {
        return total.map(t -> t.have() + "\n" + t.all()).orElse("-");
    }

    private static Optional<Total> total(Iterator<String> fields) {
        String have = fields.next();
        return have.equals("-") ? Optional.empty() : Optional.of(new Total(Integer.parseInt(have), integer(fields)));
    }

    private static int integer(Iterator<String> fields) { return Integer.parseInt(fields.next()); }
    private static long number(Iterator<String> fields) { return Long.parseLong(fields.next()); }

    Map<String, String> encode() {
        Map<String, String> labels = new TreeMap<>();
        StringJoiner index = new StringJoiner("\n");
        index.add("v1").add("" + pages).add(advanced.name()).add("" + filtered).add("" + stale)
                .add("" + unmapped).add("" + totalsAt).add(total(found)).add(total(maxed)).add(total(xp))
                .add("" + reads.size());
        reads.forEach((page, time) -> index.add(page.toString()).add(time.toString()));
        entries.forEach((id, saved) -> {
            index.add(id);
            labels.put(id, saved.text());
        });
        labels.put("index", seal(index.toString()));
        return labels;
    }

    static AttributeBook decode(Function<String, Optional<String>> labels) {
        var book = new AttributeBook();
        try {
            var index = labels.apply("index");
            if (index.isEmpty()) return book;
            var f = fields(index.get());
            if (!f.next().equals("v1")) return book;
            book.pages = integer(f);
            book.advanced = Advanced.valueOf(f.next());
            book.filtered = Boolean.parseBoolean(f.next());
            book.stale = Boolean.parseBoolean(f.next());
            book.unmapped = integer(f);
            book.totalsAt = number(f);
            book.found = total(f);
            book.maxed = total(f);
            book.xp = total(f);
            int size = integer(f);
            if (size < 0 || size > book.pages || book.pages > 999) return new AttributeBook();
            for (int i = 0; i < size; i++) book.reads.put(integer(f), number(f));
            for (int i = 0; i < LIMIT && f.hasNext(); i++) {
                String id = f.next();
                try {
                    var saved = restore(id, fields(labels.apply(id).orElseThrow()));
                    if (saved.entry.id().equals(id)) book.entries.put(id, saved);
                    else book.entries.putIfAbsent(saved.entry.id(), saved);
                } catch (RuntimeException damaged) {
                    book.missed();
                }
            }
            // With every page read, no shard was last seen before the oldest page.
            if (book.pages > 0 && book.reads.size() == book.pages) book.seenSince = Collections.min(book.reads.values());
            return book;
        } catch (RuntimeException damagedIndex) {
            return new AttributeBook();
        }
    }

    private static Saved restore(String id, Iterator<String> f) {
        String name = f.next();
        String shard = f.next();
        var e = new AttributeEntry(name, shard, ShardIds.productId(shard), ShardLevels.Rarity.fromWord(f.next()), integer(f),
                Optional.of(f.next()).filter(s -> !s.isEmpty()), integer(f), integer(f), integer(f),
                Optional.of(f.next()).filter(s -> !s.isEmpty()).map(Boolean::valueOf),
                Boolean.parseBoolean(f.next()), integer(f));
        if (!ShardIds.saved(id, shard) || e.level() > 10 || e.level() < (e.syphonable() ? 0 : -1))
            throw new IllegalArgumentException("Invalid attribute");
        return new Saved(e, number(f), Boolean.parseBoolean(f.next()), number(f));
    }
}
