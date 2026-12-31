package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.everyday.PayRate.Trust;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/** The page behind {@code /sbu earned}: what an hour of each activity brought, and how far the goal is. */
final class PayPage implements RankedPage {
    /** Coins that no hour of play earned. */
    record Aside(String name, String icon, long coins, String why) {}

    /**
     * Everything one tab shows.
     *
     * @param sum all counters together, timed or not
     * @param since the first timed day when that is later than the tab begins, else null
     * @param month the rates the goal counts with
     */
    record Facts(TrackPeriod period, long sum, Map<PayActivity, PayRate> rates, List<Aside> asides, LocalDate since,
                 PayGoal.State goal, Map<PayActivity, PayRate> month, boolean npc) {}

    private static final int LOOK_TICKS = 40;
    private static final String SHORT = "Too short to compare", NO_RATE = "Without an hourly rate";

    private final Function<TrackPeriod, Facts> source;
    private final int start;
    private final Runnable forget;
    private List<Facts> facts = List.of();
    private int shown;
    private long version;
    private int looks;

    /** @param forget takes the goal away */
    PayPage(Function<TrackPeriod, Facts> source, TrackPeriod start, Runnable forget) {
        this.source = source;
        this.start = shown = start.ordinal();
        this.forget = forget;
    }

    @Override public String title() { return "What pays you best"; }

    @Override
    public long version() {
        if (facts.isEmpty() || ++looks >= LOOK_TICKS) {
            looks = 0;
            var next = new ArrayList<Facts>();
            for (var period : TrackPeriod.values()) next.add(source.apply(period));
            if (!next.equals(facts)) {
                facts = next;
                version++;
            }
        }
        return version;
    }

    private Facts now() {
        if (facts.isEmpty()) version();
        return facts.get(shown);
    }

    /** Rates are kept for {@link PayDays#KEPT} days only. */
    static String name(TrackPeriod period) {
        return switch (period) {
            case SESSION -> "Session";
            case TODAY -> "Today";
            case WEEK -> "Week";
            case MONTH -> "Month";
            case MAYOR -> "Mayor";
            case TOTAL -> PayDays.KEPT + " days";
        };
    }

    @Override public List<String> tabs() { return Stream.of(TrackPeriod.values()).map(PayPage::name).toList(); }

    @Override public int startTab() { return start; }

    @Override
    public List<Element> summary() {
        var now = now();
        var lines = new ArrayList<Element>();
        var goal = now.goal();
        if (goal == null) {
            lines.add(Ui.hint("Saving for something? /sbu earned goal 500m, or the name of an item"));
        } else if (goal.price().isEmpty()) {
            lines.add(Ui.row(goal.name(), "No price"));
        } else if (goal.left() == 0) {
            lines.add(Ui.row(goal.name(), "You have the coins"));
            lines.add(Ui.hint(goal.funds()));
        } else {
            lines.add(Ui.row("Goal: " + goal.name(), Format.shortNumber(goal.left()) + " left"));
            String ways = PayGoal.ways(goal, now.month(), 3);
            if (!ways.isEmpty()) lines.add(Ui.line(ways));
            lines.add(Ui.hint(goal.funds()));
        }
        return lines;
    }

    @Override
    public List<Row> rows(int tab) {
        shown = tab;
        var now = now();
        var rows = new ArrayList<Row>();
        for (var activity : PayRate.ranked(now.rates())) {
            var rate = now.rates().get(activity);
            rows.add(row(activity, rate, Format.shortNumber(rate.perHour()) + "/h", State.READY, ""));
        }
        now.rates().forEach((activity, rate) -> {
            if (rate.trust() != Trust.YES) rows.add(row(activity, rate, "", State.UNKNOWN, SHORT));
        });
        for (var aside : now.asides()) {
            rows.add(new Row("aside:" + aside.name(), aside.icon(), aside.name(), ThemeTokens.TEXT, aside.why(), "",
                    Format.shortNumber(aside.coins()), State.READY, NO_RATE));
        }
        return rows;
    }

    private static Row row(PayActivity activity, PayRate rate, String gain, State state, String group) {
        String note = time(rate.seconds());
        if (rate.trust() == Trust.ONE_FIND) note += " · all from one find";
        else if (rate.trust() == Trust.YES && rate.cut()) note += " · " + percent(rate.bestShare()) + " in one find";
        if (activity.costs.startsWith("before")) note += " · " + activity.costs;
        return new Row(activity.id(), activity.icon, activity.title, ThemeTokens.TEXT, note, gain,
                Format.shortNumber(rate.coins()), state, group);
    }

    @Override
    public String facts() {
        var now = now();
        // The sums of the counters are older than the clock beside them.
        return now.period() == TrackPeriod.TOTAL ? "" : Format.shortNumber(now.sum()) + " coins"
                + (now.npc() ? " at NPC prices" : "");
    }

    @Override
    public String nothing(int tab) {
        return "Nothing timed yet. Play, and come back";
    }

    @Override
    public List<Element> details(String id) {
        var now = now();
        var body = new ArrayList<Element>();
        for (var aside : now.asides()) {
            if (!id.equals("aside:" + aside.name())) continue;
            body.add(Ui.header(aside.icon(), aside.name(), Element.EMPTY));
            body.add(Ui.row("Coins", Format.shortNumber(aside.coins())));
            body.add(Ui.hint(aside.why()));
            return body;
        }
        var activity = PayActivity.of(id).orElse(null);
        var rate = activity == null ? null : now.rates().get(activity);
        if (rate == null) return List.of();
        body.add(Ui.header(activity.icon, activity.title, Element.EMPTY));
        boolean ranked = rate.trust() == Trust.YES;
        if (ranked) body.add(Ui.keyRow("An hour", Format.shortNumber(rate.perHour())));
        body.add(Ui.row("Time", time(rate.seconds())));
        body.add(Ui.row("Coins", Format.shortNumber(rate.coins())));
        if (rate.trust() == Trust.SHORT) body.add(Ui.hint("Half an hour is needed to compare"));
        if (rate.trust() == Trust.ONE_FIND) body.add(Ui.hint("One find made all of it, so it says nothing about an hour"));
        else if (rate.bestShare() >= .15) body.add(Ui.row("Best find", Format.shortNumber(rate.best()) + ", " + percent(rate.bestShare())));
        if (ranked && rate.cut()) {
            body.add(Ui.row("With all of it", Format.shortNumber(rate.plainPerHour()) + "/h"));
            body.add(Ui.hint("One lucky find counts for a third of the hour at most"));
        }
        if (rate.days() >= PayRate.ENOUGH_DAYS) {
            body.add(Ui.row("Middle one of " + rate.days() + " days", Format.shortNumber(rate.middleDay()) + "/h"));
        }
        var goal = now.goal();
        var month = now.month().get(activity);
        if (goal != null && goal.price().isPresent() && goal.left() > 0 && month != null && month.trust() == Trust.YES
                && month.perHour() > 0) {
            body.add(Ui.row(goal.name(), PayGoal.about(PayGoal.hours(goal, month))));
        }
        body.add(Ui.hint(activity.counted + "."));
        body.add(Ui.hint(activity.costs.substring(0, 1).toUpperCase(Locale.ROOT) + activity.costs.substring(1) + "."));
        if (now.npc()) body.add(Ui.hint("At NPC prices, as if you sold it all."));
        if (now.since() != null) body.add(Ui.hint("Timed since " + EarnedDays.name(now.since()) + "."));
        return body;
    }

    @Override
    public List<Action> actions(String id) {
        return now().goal() == null ? List.of() : List.of(Action.local("Remove goal", () -> {
            forget.run();
            looks = LOOK_TICKS;
        }));
    }

    /** {@code 3h 20m} */
    static String time(double seconds) {
        long minutes = Math.round(seconds / 60);
        return minutes < 1 ? "under 1m" : minutes < 60 ? minutes + "m" : minutes / 60 + "h " + minutes % 60 + "m";
    }

    private static String percent(double share) {
        return Math.round(share * 100) + "%";
    }
}
