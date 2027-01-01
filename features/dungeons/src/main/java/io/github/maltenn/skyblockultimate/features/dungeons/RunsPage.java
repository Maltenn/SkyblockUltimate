package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.dungeons.RunLogBook.Run;
import java.time.*;
import java.util.*;
import java.util.stream.LongStream;

/** The screen keeps only ids and public facts. Read names afresh for the picked finish. */
final class RunsPage implements RankedPage {
    private static final String DUNGEON = "Dungeon", KUUDRA = "Kuudra", OVERVIEW = "By floor";
    private final RunHistory.Books books;
    private final Values values;
    private final Settings settings;
    private final InstantSource clock;
    private final ZoneId zone;
    private final List<String> tabs;
    private final int start;
    private int tab;
    private String floor;
    private int tier;
    private long seen = -1, version, minute, now;
    private LocalDate today;

    RunsPage(RunHistory.Books books, Values values, Settings settings, InstantSource clock, ZoneId zone,
             String floor, int tier) {
        this.books = books;
        this.values = values;
        this.settings = settings;
        this.clock = clock;
        this.zone = zone;
        this.floor = floor;
        this.tier = Math.max(0, tier);
        tabs = books.dungeon == null ? List.of(KUUDRA) : books.kuudra == null ? List.of(DUNGEON)
                : List.of(DUNGEON, KUUDRA, OVERVIEW);
        start = tab = tabs.indexOf(tier == 0 ? DUNGEON : KUUDRA);
        version();
    }

    @Override public String title() { return "Run history"; }
    @Override public List<String> tabs() { return tabs; }
    @Override public int startTab() { return start; }

    @Override public long version() {
        long at = clock.millis();
        if (seen != books.revision || minute != at / 60_000) {
            if (seen != books.revision) {
                if (!floor.isEmpty() && !floors().contains(floor)) floor = "";
                if (tier != 0 && !tiers().contains(tier)) tier = 0;
            }
            seen = books.revision;
            minute = at / 60_000;
            now = at;
            today = local(at).toLocalDate();
            version++;
        }
        return version;
    }

    private ZonedDateTime local(long at) { return Instant.ofEpochMilli(at).atZone(zone); }

    private String group(long at) {
        LocalDate date = local(at).toLocalDate();
        if (date.equals(today)) return "Today";
        if (date.equals(today.minusDays(1))) return "Yesterday";
        return ClockFormat.of("MMM d, uuuu", "24h").format(date);
    }

    private String age(long at) {
        return now - at < 60_000 ? "just now" : SkyblockCalendar.rough((now - at) / 1000) + " ago";
    }

    private List<String> floors() {
        return books.dungeon == null ? List.of() : books.dungeon.floors();
    }

    private List<Integer> tiers() {
        if (books.kuudra == null) return List.of();
        return books.kuudra.keySet().stream().filter(i -> books.kuudra.get(i).latestDate() >= 0).sorted().toList();
    }

    private static <T> T next(List<T> choices, T selected, T all) {
        int index = choices.indexOf(selected) + 1;
        return index == choices.size() ? all : choices.get(index);
    }

    @Override public List<Action> options() {
        return switch (tabs.get(tab)) {
            case DUNGEON -> List.of(Action.local(floor.isEmpty() ? "All floors" : floor, () -> {
                floor = next(floors(), floor, "");
                version++;
            }));
            case KUUDRA -> List.of(Action.local(tier == 0 ? "All tiers" : "T" + tier, () -> {
                tier = next(tiers(), tier, 0);
                version++;
            }));
            default -> List.of();
        };
    }

    private List<Run> runs(String key) {
        return books.dungeon == null ? List.of() : books.dungeon.of(key);
    }

    private List<KuudraRecordRun> finishes(int filter) {
        return tiers().stream().filter(i -> filter == 0 || filter == i)
                .flatMap(i -> books.kuudra.get(i).newest(KuudraRecordBook.KEPT).stream())
                .sorted(Comparator.comparingLong(KuudraRecordRun::end).reversed()).toList();
    }

    private record Times(long best, long typical, boolean precise) {
        String time(long ms) {
            return precise ? KuudraSplitCard.clock(ms) : DungeonRun.clock(ms / 1000);
        }

        String label() { return best < 0 ? "" : "Best " + time(best) + " · Typical " + time(typical); }

        void compare(List<Element> out, long ms) {
            if (best < 0) return;
            compare(out, "Best", best, ms);
            compare(out, "Typical", typical, ms);
        }

        private void compare(List<Element> out, String word, long reference, long ms) {
            String delta = ms < 0 || ms == reference ? "" : " (" + (ms > reference ? "+" : "−")
                    + time(Math.abs(ms - reference)) + ")";
            out.add(Ui.line(word + " " + time(reference) + delta));
        }
    }

    private Times times(String key) {
        if (key.isEmpty()) return new Times(-1, -1, false);
        var wins = runs(key).stream().filter(Run::won).filter(r -> r.seconds() > 0).toList();
        return new Times(wins.stream().mapToLong(r -> r.seconds() * 1000).min().orElse(-1),
                RunLogBook.typical(wins) * 1000, false);
    }

    private Times times(int key) {
        var stats = books.kuudra.get(key).stats(now, zone);
        return new Times(stats.best(), stats.typical() == null ? -1 : stats.typical(), true);
    }

    private static String count(long n, String word) {
        return ShortNumber.of(n) + " " + Plural.of(n, word);
    }

    private static void trend(List<Element> out, LongStream wins) {
        long[] times = wins.limit(20).toArray();
        if (times.length != 20 || Arrays.stream(times).anyMatch(t -> t < 0)) return;
        long recent = KuudraRecordBook.median(Arrays.stream(times, 0, 10));
        long previous = KuudraRecordBook.median(Arrays.stream(times, 10, 20));
        String difference = recent == previous ? "same time" : SkyblockCalendar.precise(Math.abs(recent - previous))
                + (recent < previous ? " faster" : " slower");
        out.add(Ui.hint("Last 10 wins vs previous 10 · " + difference));
    }

    @Override public List<Element> summary(int index) {
        version();
        // RankedListPage reads the summary on a tab press, then refreshes title buttons on a version change.
        if (tab != index) {
            tab = index;
            version++;
        }
        var out = new ArrayList<Element>();
        switch (tabs.get(index)) {
            case DUNGEON -> {
                var list = runs(floor);
                if (!list.isEmpty()) out.add(Ui.line(RunLog.totals(floor, list)));
                trend(out, list.stream().filter(Run::won).mapToLong(r -> r.seconds() > 0 ? r.seconds() * 1000 : -1));
            }
            case KUUDRA -> {
                var list = finishes(tier);
                if (list.isEmpty()) break;
                long total = 0, missed = 0;
                for (var book : books.kuudra.entrySet()) {
                    if (tier != 0 && book.getKey() != tier) continue;
                    var stats = book.getValue().stats(now, zone);
                    total += stats.runs();
                    missed += stats.unfinished();
                }
                var line = new StringJoiner(" · ").add(count(total, "run"));
                if (missed > 0) line.add(ShortNumber.of(missed) + " unfinished");
                if (tier != 0 && times(tier).best >= 0) line.add(times(tier).label());
                RunLogBook.perHour(list, KuudraRecordRun::end, KuudraRecordRun::millis)
                        .ifPresent(rate -> line.add(String.format(Locale.ROOT, "%.1f runs/h", rate)));
                out.add(Ui.line(line.toString()));
                trend(out, list.stream().mapToLong(KuudraRecordRun::millis));
            }
            default -> out.add(Ui.hint("Dungeon · last 100 runs     Kuudra · all attempts"));
        }
        return out;
    }

    private static String id(Run run) { return "D/" + run.floor() + "/" + run.end(); }
    private static String id(KuudraRecordRun run) { return "K/" + run.tier() + "/" + run.end(); }

    @Override public List<Row> rows(int index) {
        version();
        var rows = new ArrayList<Row>();
        switch (tabs.get(index)) {
            case DUNGEON -> {
                var times = new HashMap<String, Times>();
                for (var r : runs(floor)) {
                    boolean best = r.won() && r.seconds() > 0
                            && times.computeIfAbsent(r.floor(), this::times).best == r.seconds() * 1000;
                    rows.add(new Row(id(r), "minecraft:iron_sword", (r.floor().isEmpty() ? "Dungeon" : r.floor())
                            + (r.won() ? " won" : " lost"), !r.won() ? ThemeTokens.DANGER : best ? ThemeTokens.SUCCESS : ThemeTokens.TEXT,
                            ShortNumber.of(r.score()) + " " + r.rank(), r.seconds() > 0 ? DungeonRun.clock(r.seconds()) : "",
                            age(r.end()), State.READY, group(r.end())));
                }
            }
            case KUUDRA -> {
                var times = new HashMap<Integer, Times>();
                for (var r : finishes(tier)) {
                    boolean best = r.millis() >= 0 && times.computeIfAbsent(r.tier(), this::times).best == r.millis();
                    rows.add(new Row(id(r), "minecraft:magma_cream", "T" + r.tier() + " won",
                            best ? ThemeTokens.SUCCESS : ThemeTokens.TEXT, "", r.millis() < 0 ? "" : KuudraSplitCard.clock(r.millis()),
                            age(r.end()), State.READY, group(r.end())));
                }
            }
            default -> {
                for (var key : floors()) {
                    var list = runs(key);
                    rows.add(overview(key, list.stream().filter(Run::won).count(), list.size(), times(key)));
                }
                for (int key : tiers()) {
                    var stats = books.kuudra.get(key).stats(now, zone);
                    rows.add(overview("T" + key, stats.runs(), stats.runs() + stats.unfinished(), times(key)));
                }
            }
        }
        return rows;
    }

    private static Row overview(String key, long wins, long total, Times times) {
        return new Row(key, times.precise ? "minecraft:magma_cream" : "minecraft:iron_sword", key + " · " + count(total, "run"),
                ThemeTokens.TEXT, times.best < 0 ? "" : "Best " + times.time(times.best),
                Math.round(100.0 * wins / total) + "% won", times.typical <= 0 ? "" : "Typical " + times.time(times.typical),
                State.READY, times.precise ? KUUDRA : DUNGEON);
    }

    private void when(List<Element> out, long end) {
        out.add(Ui.hint(ClockFormat.of("MMM d, uuuu HH:mm", settings.get(ClockFormat.STYLE)).format(local(end))));
    }

    private void names(List<Element> out, List<String> mates) {
        if (mates.isEmpty()) return;
        out.add(Ui.hint("Teammates"));
        for (String name : mates) out.add(Ui.flat(new Span(name, ThemeTokens.TEXT, false, true)));
    }

    @Override public List<Element> details(String picked) {
        var out = new ArrayList<Element>();
        boolean together = books.dungeon != null && settings.get(RunLog.TOGETHER) && !PlayedBefore.hidden(values);
        if (picked.startsWith("D/")) {
            for (var r : runs("")) {
                if (!id(r).equals(picked)) continue;
                when(out, r.end());
                for (var cls : DungeonClass.values()) if (cls.letter.equals(r.cls())) out.add(Ui.line(cls.display));
                if (r.secrets() >= 0) out.add(Ui.line((r.exact() ? "" : "~") + count(r.secrets(), "secret")));
                if (r.deaths() >= 0) out.add(Ui.line(count(r.deaths(), "death")));
                times(r.floor()).compare(out, r.seconds() > 0 ? r.seconds() * 1000 : -1);
                if (together) names(out, r.mates());
                break;
            }
        } else if (picked.startsWith("K/")) {
            for (var r : finishes(0)) {
                if (!id(r).equals(picked)) continue;
                when(out, r.end());
                times(r.tier()).compare(out, r.millis());
                if (r.lag() >= 0) out.add(Ui.line("Lag " + KuudraSplitCard.clock(r.lag())));
                if (r.coins() != null) out.add(Ui.line("Paid offer " + ShortNumber.of(r.coins()) + " coins"));
                if (together) PlayedBefore.ACTIVE.running(values).ifPresent(before -> names(out, before.names(r)));
                break;
            }
        } else if (floors().contains(picked)) {
            var list = runs(picked);
            out.add(Ui.line(RunLog.totals(picked, list)));
            trend(out, list.stream().filter(Run::won).mapToLong(r -> r.seconds() > 0 ? r.seconds() * 1000 : -1));
        } else {
            for (int key : tiers()) if (picked.equals("T" + key)) {
                var stats = books.kuudra.get(key).stats(now, zone);
                out.add(Ui.line(ShortNumber.of(stats.runs()) + " finished · " + ShortNumber.of(stats.unfinished()) + " unfinished"));
                if (stats.typical() != null) out.add(Ui.line(times(key).label()));
                trend(out, finishes(key).stream().mapToLong(KuudraRecordRun::millis));
            }
        }
        return out;
    }
}
