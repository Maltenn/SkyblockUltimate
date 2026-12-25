package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** How often each kind of mineshaft came on this profile, and how long ago. */
final class ShaftLog implements ModCommands.Command {
    private static final String COUNT = "kind.", AT = "kind_at.", ENTERED = "kind_entered.", ALL = "kinds";
    /** Coming back to the same shaft after a relog or restart is one visit. */
    private static final String HERE = "kind_here";

    /** Longer than anyone survives the Cold. Server ids come round again, so the same place later is another shaft. */
    private static final long SAME_SHAFT_MILLIS = 3_600_000;

    /**
     * @param since shafts entered since the last one of this kind, or -1 when this is the first
     * @param seconds since then, or -1
     */
    record Visit(ShaftKind kind, long since, long seconds, boolean fresh) {}

    private final Tracker tracker;
    private final InstantSource clock;

    ShaftLog(Tracker tracker, InstantSource clock) {
        this.tracker = tracker;
        this.clock = clock;
    }

    private long label(String key) {
        return tracker.label(key).flatMap(SavedNumbers::whole).orElse(-1L);
    }

    Visit enter(ShaftKind kind, String server) {
        String here = server + " " + kind.code();
        long now = clock.millis();
        long before = label(AT + kind.code());
        String[] saved = tracker.label(HERE).orElse("").split("\n");
        if (!server.isEmpty() && saved.length == 3 && saved[0].equals(here)
                && now - before < SAME_SHAFT_MILLIS) {
            return new Visit(kind, SavedNumbers.whole(saved[1]).orElse(-1L), SavedNumbers.whole(saved[2]).orElse(-1L), false);
        }
        long entered = label(ENTERED + kind.code());
        long all = Math.round(tracker.total(ALL));
        var visit = new Visit(kind, entered < 0 ? -1 : Math.max(0, all - entered),
                before < 0 ? -1 : Math.max(0, now - before) / 1000, true);
        tracker.add(ALL, 1);
        tracker.add(COUNT + kind.code(), 1);
        tracker.setLabel(AT + kind.code(), Long.toString(now));
        tracker.setLabel(ENTERED + kind.code(), Long.toString(all + 1));
        tracker.setLabel(HERE, here + "\n" + visit.since() + "\n" + visit.seconds());
        return visit;
    }

    private long count(ShaftKind kind) {
        return Math.round(tracker.total(COUNT + kind.code()));
    }

    @Override
    public String run(String input) {
        long all = Math.round(tracker.total(ALL));
        String query = input.strip().toLowerCase(Locale.ROOT);
        if (all == 0) return "No mineshaft entered yet on this profile";
        List<ShaftKind> known = ShaftKind.ALL.stream().filter(kind -> count(kind) > 0)
                .filter(kind -> kind.name().toLowerCase(Locale.ROOT).startsWith(query))
                .sorted(Comparator.comparingLong(this::count).reversed().thenComparing(ShaftKind::name)).toList();
        if (known.isEmpty()) return "None of " + all + " mineshafts was \"" + input.strip() + "\"";
        return known.stream().map(kind -> kind.name() + " \u00d7" + count(kind) + " \u00b7 " + LootLog.chance(count(kind), all)
                + " \u00b7 " + ago(all - Math.max(0, label(ENTERED + kind.code())))).collect(Collectors.joining("\n"));
    }

    static String ago(long shafts) {
        return shafts <= 0 ? "the last one" : shafts + (shafts == 1 ? " shaft ago" : " shafts ago");
    }

    @Override
    public List<String> suggest(String typed) {
        return ShaftKind.ALL.stream().map(kind -> kind.name().toLowerCase(Locale.ROOT)).toList();
    }
}
