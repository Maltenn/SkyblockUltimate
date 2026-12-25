package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.garden.ContestMedalBook.Estimate;
import io.github.maltenn.skyblockultimate.features.garden.ContestPaceState.Live;
import io.github.maltenn.skyblockultimate.features.garden.ContestRead.Bracket;
import java.time.*;
import java.util.*;
import java.util.function.ToDoubleFunction;
import static io.github.maltenn.skyblockultimate.features.garden.ContestTally.score;

final class ContestPaceCards {
    private ContestPaceCards() {}

    record Card(Live live, Map<Bracket, Estimate> estimates, Bracket current, String placement,
                Bracket projected, Bracket target, long goal, long gap, long need, long day, double fortune) {
        /** Farming Fortune missing for this many crops a minute, 0 when the pace is enough or nothing is known. */
        long missing(long perMinute) {
            return live.paused() || live.pace() <= 0 ? 0 : ContestPace.fortune((double) perMinute / live.pace(), fortune);
        }

        private String need(long perMinute) {
            long missing = missing(perMinute);
            return "need ~" + score(perMinute) + "/min" + (missing > 0 ? " or +" + score(missing) + " fortune" : "");
        }
    }

    static final Card PREVIEW = preview();

    private static Card preview() {
        var date = new ContestRead.Date(473,
                io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season.SPRING, 1);
        return card(new Live("Wheat", 840, 1240000, Bracket.GOLD, 8, 980, false),
                Map.of(Bracket.GOLD, new Estimate(1240000, 7, 1280000, date, false),
                        Bracket.PLATINUM, new Estimate(1360000, 7, 1390000, date, false)),
                false, "next", date.start().plusSeconds(172800), 1480);
    }

    private static Bracket bracket(long amount, Map<Bracket, Estimate> estimates) {
        for (Bracket b : Bracket.values()) {
            var estimate = estimates.get(b);
            if (estimate != null && amount >= estimate.score()) return b;
        }
        return null;
    }

    static Card card(Live live, Map<Bracket, Estimate> estimates, boolean goated, String choice, Instant now) {
        return card(live, estimates, goated, choice, now, -1);
    }

    /** @param fortune the crop's Farming Fortune now, below 0 when unknown */
    static Card card(Live live, Map<Bracket, Estimate> estimates, boolean goated, String choice, Instant now,
                     double fortune) {
        Bracket current = live.word();
        if (current == null && live.top() > 0) current = ContestPace.placement(live.top(), goated);
        if (current == null && live.top() == 0) current = bracket(live.count(), estimates);
        String placement = live.word() != null ? live.word().title()
                : live.top() > 0 ? top(live.top()) : current == null ? "" : "~" + current.title();
        Bracket projected = bracket(live.projected(), estimates);
        Bracket target = ContestPace.target(choice, projected);
        Estimate estimate = target == null ? null : estimates.get(target);
        long goal = estimate == null ? 0 : estimate.score();
        return new Card(live, estimates, current, placement, projected, target, goal,
                Math.max(0, goal - live.count()), ContestPace.needed(goal, live.count(), live.seconds()),
                Math.floorDiv(now.getEpochSecond(), 86400), fortune);
    }

    private static String top(double rank) {
        return "Top " + java.math.BigDecimal.valueOf(rank).stripTrailingZeros().toPlainString() + "%";
    }

    static Element hud(Card c, boolean expanded) {
        Live live = c.live;
        String title = live.crop() + " · " + Sprays.time(live.seconds()) + " left";
        String chip = c.placement;
        if (live.word() != null && live.top() > 0) chip += " · " + top(live.top());
        var rows = new ArrayList<Element>();
        if (c.target == null) rows.add(Ui.hint("Top bracket"));
        else if (c.need > 0) {
            rows.add(Ui.row(c.target.title() + " in ~" + score(c.gap), c.need(c.need),
                    c.need > live.pace() || live.paused() ? Tone.WARNING : Tone.SUCCESS));
        } else if (c.goal > 0) rows.add(Ui.row(c.target.title(), "~" + score(c.goal) + " reached", Tone.SUCCESS));
        if (live.pace() > 0) {
            String projection = "ends ~" + score(live.projected()) + (c.projected == null ? "" : " " + c.projected.title());
            rows.add(Ui.row((live.paused() ? "Paused · " : "") + "Pace " + score(live.pace()) + "/min", projection));
        }
        Element header = Ui.header(title, chip.isEmpty() ? Element.EMPTY : Ui.chip(chip, Tone.ACCENT));
        if (live.count() > 0 && (expanded || rows.isEmpty())) rows.add(Ui.row("Collected", score(live.count())));
        if (!expanded) return Ui.card(header, rows);
        var details = new ArrayList<Element>();
        Estimate source = c.target == null ? null : c.estimates.get(c.target);
        for (Bracket b : List.of(Bracket.values()).reversed()) {
            Estimate e = c.estimates.get(b);
            if (e == null) continue;
            if (source == null) source = e;
            if (c.current != null && b.compareTo(c.current) >= 0) continue;
            long need = ContestPace.needed(e.score(), live.count(), live.seconds());
            details.add(Ui.row(b.title() + " ~" + score(e.score()), (need > 0 ? c.need(need) + " · " : "") + "safe ~" + score(e.safe())));
        }
        if (source != null) {
            long days = Math.max(0, c.day - Math.floorDiv(source.newest().start().getEpochSecond(), 86400));
            details.add(Ui.hint(ContestCards.contests(source.count()) + (source.mixed() ? " · mixed" : "")
                    + " · newest " + (days == 0 ? "today" : days + "d ago")));
        }
        var groups = new ArrayList<Element>();
        if (!rows.isEmpty()) groups.add(new Element.Flow(false, rows, Ui.ROW_GAP, Align.STRETCH));
        if (!details.isEmpty()) groups.add(new Element.Flow(false, details, Ui.ROW_GAP, Align.STRETCH));
        return Ui.card(header, groups);
    }

    static Element panel(ContestMedalBook book, String choice, Optional<Boolean> perk, int history,
                         ToDoubleFunction<String> fortune) {
        var rows = new ArrayList<Element>();
        for (String crop : book.newestFirst()) {
            Bracket target = ContestPace.target(choice, book.best(crop));
            if (target == null) continue;
            Estimate estimate = book.estimate(crop, target, perk, history).orElse(null);
            if (estimate == null) continue;
            String text = target.title() + " ~" + score(estimate.score());
            long pace = book.pace(crop);
            if (pace > 0) {
                double minutes = (double) estimate.score() / pace;
                if (minutes > 20) {
                    long missing = ContestPace.fortune(minutes / 20, fortune.applyAsDouble(crop));
                    text += missing > 0 ? " · needs +" + score(missing) + " fortune"
                            : " · needs " + Math.ceil(minutes / 2) / 10 + "x pace";
                } else {
                    text += " · in ~" + Sprays.time((long) Math.ceil(minutes * 60)) + " at " + score(pace) + "/min";
                }
            }
            rows.add(Ui.row(crop, text));
            if (rows.size() == 5) break;
        }
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Medal targets"), rows);
    }

    static String reached(ContestPaceState.Crossing crossing, Card card) {
        String line = crossing.bracket().title() + " reached";
        if (crossing.estimated()) line += " (~" + score(crossing.threshold()) + ")";
        Bracket next = ContestPace.target("next", crossing.bracket());
        var estimate = next == null ? null : card.estimates.get(next);
        if (estimate != null && estimate.score() > card.live.count()) {
            line += " · " + next.title() + " in ~" + score(estimate.score() - card.live.count());
        }
        return line;
    }
}
