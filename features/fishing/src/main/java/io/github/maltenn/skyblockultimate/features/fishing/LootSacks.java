package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * What the sack summary adds to what was already counted. The summary comes up to half a minute late and covers
 * everything that went in, so it only counts while you fished in that time, and never what a menu may have put there.
 */
final class LootSacks {
    record Gain(FishingLoot.Item item, int count) {}
    private record Entry(String key, Instant at, long count) {}

    /** How late a message may be for the time it covers. */
    private static final Duration SLACK = Duration.ofSeconds(3);
    /** Hypixel sends one at least every 30 seconds. */
    private static final Duration LONGEST = Duration.ofSeconds(35);

    /** Already paid for by a chat line, and not seen in the inventory: it can only be in a sack. */
    private final ArrayDeque<Entry> named = new ArrayDeque<>();
    /** Already paid for by the inventory. If it leaves again, it went into a sack. */
    private final ArrayDeque<Entry> held = new ArrayDeque<>();
    /** By lower case name: what the player crafted out of the sacks, without a menu. */
    private final Map<String, Instant> crafted = new HashMap<>();
    private Instant fished = Instant.MIN;
    private Instant menu = Instant.MIN;

    void fished(Instant now) {
        fished = now;
    }

    /** A menu that can fill sacks (insert, craft, claim, trade in) is open. */
    void menu(Instant now) {
        menu = now;
    }

    void crafted(String name, Instant now) {
        crafted.put(name.strip().toLowerCase(Locale.ROOT), now);
    }

    void named(String key, long count, Instant now) {
        named.addLast(new Entry(key, now, count));
    }

    /** The inventory received what a chat line had named. */
    void arrived(String key, long count) {
        take(named, key, count);
    }

    void held(String key, long count, Instant now) {
        held.addLast(new Entry(key, now, count));
    }

    void left(String key, long count, Instant now) {
        long moved = take(held, key, count);
        if (moved > 0) named.addLast(new Entry(key, now, moved));
    }

    List<Gain> read(ChatReceived chat, Function<TextPattern, Pattern> compiled, Instant now) {
        var summary = compiled.apply(SackPatterns.SUMMARY).matcher(chat.text());
        if (!summary.matches()) return List.of();
        prune(now);
        Instant from = now.minusSeconds(Long.parseLong(summary.group("seconds"))).minus(SLACK);
        if (fished.isBefore(from) || !menu.isBefore(from)) return List.of();
        record Row(String name, long delta) {}
        var rows = new ArrayList<Row>();
        var removed = new HashSet<String>();
        var row = compiled.apply(SackPatterns.ROW).matcher("");
        for (String part : chat.hover()) for (String line : part.lines().toList()) {
            if (!row.reset(line).matches()) continue;
            String name = row.group("item").strip();
            long delta = Long.parseLong(row.group("delta").replace(",", ""));
            if (delta > 0) rows.add(new Row(name, delta));
            else removed.add(name.toLowerCase(Locale.ROOT));
        }
        var gains = new ArrayList<Gain>();
        for (Row r : rows) {
            var item = FishingLoot.byName(r.name()).orElse(null);
            if (item == null || BaitReadings.bait(item.key()) || made(r.name(), removed)
                    || crafted.containsKey(r.name().toLowerCase(Locale.ROOT))) continue;
            long left = r.delta() - take(named, item.key(), r.delta());
            if (left > 0) gains.add(new Gain(item, (int) Math.min(left, Integer.MAX_VALUE)));
        }
        return gains;
    }

    /** A compactor made it from items that count on their own. */
    private static boolean made(String name, HashSet<String> removed) {
        return FishingLoot.product(name) && removed.stream().anyMatch(from -> FishingLoot.byName(from)
                .filter(item -> item.compactsTo().equalsIgnoreCase(name)).isPresent());
    }

    private static long take(ArrayDeque<Entry> entries, String key, long count) {
        long left = count;
        var rest = new ArrayList<Entry>();
        for (Iterator<Entry> it = entries.iterator(); it.hasNext() && left > 0;) {
            Entry entry = it.next();
            if (!entry.key().equals(key)) continue;
            it.remove();
            long used = Math.min(left, entry.count());
            left -= used;
            if (used < entry.count()) rest.add(new Entry(key, entry.at(), entry.count() - used));
        }
        rest.forEach(entries::addFirst);
        return count - left;
    }

    void prune(Instant now) {
        Instant oldest = now.minus(LONGEST);
        named.removeIf(entry -> entry.at().isBefore(oldest));
        held.removeIf(entry -> entry.at().isBefore(oldest));
        crafted.values().removeIf(at -> at.isBefore(oldest));
    }
}
