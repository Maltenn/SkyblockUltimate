package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * What came out of one kind of container on this profile: how often each item dropped, its odds so far, and the
 * last few containers. Counters hold the numbers, two labels hold the names and the last few.
 */
final class LootLog {
    static final int LAST = 10;
    static final int ROWS = 12;
    /** Neither can be in an item name. */
    private static final String FIELD = "\t", LINE = "\n";
    /** Loot tables are far smaller. A label must not grow without end if a chat line is misread. */
    private static final int NAMES = 300;

    record Last(String title, long coins, boolean known, String best) {}
    private record Drop(String name, long times, long count) {}

    private final Tracker tracker;
    private final String prefix;

    /** @param prefix keeps two kinds of container in one tracker apart */
    LootLog(Tracker tracker, String prefix) {
        this.tracker = tracker;
        this.prefix = prefix;
    }

    void add(String title, Collection<CorpseLoot.Item> items, long coins, boolean known, String best) {
        tracker.add(prefix + ".opened", 1);
        tracker.add(prefix + ".coins", coins);
        if (!known) tracker.add(prefix + ".partial", 1);
        var names = new ArrayList<>(names());
        boolean fresh = false;
        for (String name : items.stream().map(CorpseLoot.Item::name).distinct().toList()) {
            if (!names.contains(name)) {
                if (names.size() >= NAMES) continue;
                names.add(name);
                fresh = true;
            }
            tracker.add(prefix + ".times." + name, 1);
        }
        for (var item : items) {
            if (names.contains(item.name())) tracker.add(prefix + ".count." + item.name(), item.count());
        }
        if (fresh) tracker.setLabel(prefix + ".names", String.join(LINE, names));
        var last = new ArrayList<>(last());
        last.addFirst(new Last(title, coins, known, best));
        tracker.setLabel(prefix + ".last", String.join(LINE, last.stream().limit(LAST)
                .map(l -> String.join(FIELD, l.title(), Long.toString(l.coins()), l.known() ? "1" : "0", l.best())).toList()));
    }

    long opened() {
        return Math.round(tracker.total(prefix + ".opened"));
    }

    /** What one was worth on average, or an empty text before the first. */
    String average() {
        long all = opened();
        return all == 0 ? "" : "avg " + CorpseLedger.amount(Math.round(tracker.total(prefix + ".coins") / all),
                tracker.total(prefix + ".partial") > 0);
    }

    private List<String> names() {
        return tracker.label(prefix + ".names").filter(text -> !text.isEmpty())
                .map(text -> Arrays.asList(text.split(LINE))).orElse(List.of());
    }

    List<Last> last() {
        var result = new ArrayList<Last>();
        for (String line : tracker.label(prefix + ".last").orElse("").split(LINE)) {
            String[] parts = line.split(FIELD, -1);
            if (parts.length != 4) continue;
            try {
                result.add(new Last(parts[0], Long.parseLong(parts[1]), parts[2].equals("1"), parts[3]));
            } catch (NumberFormatException damaged) {
                // One unreadable line costs only itself.
            }
        }
        return result;
    }

    /** The rarest drops first: those are the ones a player asks about. */
    List<String> odds() {
        long all = opened();
        return names().stream()
                .map(name -> new Drop(name, Math.round(tracker.total(prefix + ".times." + name)),
                        Math.round(tracker.total(prefix + ".count." + name))))
                .filter(drop -> drop.times() > 0)
                .sorted(Comparator.comparingLong(Drop::times).thenComparing(Drop::name)).limit(ROWS)
                .map(drop -> drop.name() + " \u00d7" + compact(drop.count()) + " \u00b7 " + chance(drop.times(), all)).toList();
    }

    static String chance(long times, long all) {
        double every = (double) all / times;
        if (every < 1.05) return "every time";
        return "1 in " + (every < 10 ? String.format(Locale.ROOT, "%.1f", every).replace(".0", "") : compact(Math.round(every)));
    }

    List<String> lastLines() {
        return last().stream().map(l -> l.title() + " " + CorpseLedger.amount(l.coins(), !l.known())
                + (l.best().isEmpty() ? "" : " \u00b7 " + l.best())).toList();
    }
}
