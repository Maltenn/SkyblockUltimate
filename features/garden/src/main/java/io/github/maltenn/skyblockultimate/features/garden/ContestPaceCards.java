package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.garden.ContestMedalBook.Estimate;
import io.github.maltenn.skyblockultimate.features.garden.ContestPaceState.Live;
import io.github.maltenn.skyblockultimate.features.garden.ContestRead.Bracket;
import java.time.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ContestTally.score;

final class ContestPaceCards {
    private ContestPaceCards() {}

    record Card(Live live, Map<Bracket, Estimate> estimates, Bracket current, String placement,
                Bracket projected, Bracket target, long goal, long gap, long need, long day) {}

    static final Card PREVIEW = preview();

    private static Card preview() {
        var date = new ContestRead.Date(473,
                io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season.SPRING, 1);
        return card(new Live("Wheat", 840, 1240000, Bracket.GOLD, 8, 980, false),
                Map.of(Bracket.GOLD, new Estimate(1240000, 7, 1280000, date, false),
                        Bracket.PLATINUM, new Estimate(1360000, 7, 1390000, date, false)),
                false, "next", date.start().plusSeconds(172800));
    }

    private static Bracket bracket(long amount, Map<Bracket, Estimate> estimates) {
        for (Bracket b : Bracket.values()) {
            var estimate = estimates.get(b);
            if (estimate != null && amount >= estimate.score()) return b;
        }
        return null;
    }

    static Card card(Live live, Map<Bracket, Estimate> estimates, boolean goated, String choice, Instant now) {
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
                Math.floorDiv(now.getEpochSecond(), 86400));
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
        if (c.target == null) rows.add(Ui.hint("Highest medal reached"));
        else if (c.need > 0) {
            rows.add(Ui.row(c.target.title() + " pace", (live.pace() > 0 ? score(live.pace()) + " of " : "")
                    + "~" + score(c.need) + "/min", c.need > live.pace() || live.paused() ? Tone.WARNING : Tone.SUCCESS));
            rows.add(Ui.row("To " + c.target.title(), "~" + score(c.gap) + " crops"));
        } else if (c.goal > 0) rows.add(Ui.row(c.target.title(), "~" + score(c.goal) + " reached", Tone.SUCCESS));
        if (live.pace() > 0) {
            if (c.need <= 0 || c.target == null) rows.add(Ui.row("Pace", score(live.pace()) + "/min"));
            rows.add(Ui.row("Ends at", "~" + score(live.projected())
                    + (c.projected == null ? "" : " · " + c.projected.title())));
            if (live.paused()) rows.add(Ui.row("Harvest", "Paused", Tone.WARNING));
        }
        Element header = Ui.header(FeastRead.ICONS.get(live.crop()), title, chip.isEmpty() ? Element.EMPTY : Ui.chip(chip, Tone.ACCENT));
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
            details.add(Ui.row(b.title() + " ~" + score(e.score()), (need > 0 ? "need ~" + score(need)
                    + "/min · " : "") + "safe from ~" + score(e.safe())));
        }
        if (source != null) {
            long days = Math.max(0, c.day - Math.floorDiv(source.newest().start().getEpochSecond(), 86400));
            details.add(Ui.hint(ContestCards.contests(source.count()) + (source.mixed() ? " · other crops too" : "")
                    + " · newest " + (days == 0 ? "today" : days + "d ago")));
        }
        var groups = new ArrayList<Element>();
        if (!rows.isEmpty()) groups.add(new Element.Flow(false, rows, Ui.ROW_GAP, Align.STRETCH));
        if (!details.isEmpty()) groups.add(new Element.Flow(false, details, Ui.ROW_GAP, Align.STRETCH));
        return Ui.card(header, groups);
    }

    static Element panel(ContestMedalBook book, String choice, Optional<Boolean> perk, int history, boolean fortune) {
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
                if (minutes > ContestPace.MINUTES) {
                    long had = book.fortune(crop);
                    long need = fortune ? ContestPace.fortune(estimate.score(), pace, had) : 0;
                    text += need > had ? String.format(Locale.ROOT, " · needs about %,d Fortune (%,d more)", need, need - had)
                            : " · needs " + Math.ceil(minutes / 2) / 10 + "× pace";
                } else {
                    text += " · in ~" + Sprays.time((long) Math.ceil(minutes * 60)) + " at " + score(pace) + "/min";
                }
            }
            rows.add(Ui.row(crop, text));
            if (rows.size() == 5) break;
        }
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Medal targets"), rows);
    }

    /** What each medal takes at the pace and fortune of the player's last farming of a crop, for the contest hover. */
    record Goals(long pace, long fortune, Map<Bracket, Long> needed) {}

    record Plan(Map<String, Goals> crops) {}

    static Map<String, Goals> goals(ContestMedalBook book, Optional<Boolean> perk, int history) {
        var all = new HashMap<String, Goals>();
        for (String crop : book.newestFirst()) {
            long pace = book.pace(crop), had = book.fortune(crop);
            var needed = new EnumMap<Bracket, Long>(Bracket.class);
            book.estimates(crop, perk, history).forEach((bracket, estimate) -> {
                long need = ContestPace.fortune(estimate.score(), pace, had);
                if (need > 0) needed.put(bracket, need);
            });
            if (!needed.isEmpty()) all.put(crop, new Goals(pace, had, needed));
        }
        return Map.copyOf(all);
    }

    static List<Element> fortuneRows(Goals goals) {
        var rows = new ArrayList<Element>();
        rows.add(Ui.hint(String.format(Locale.ROOT, "At your %s/min with %,d Fortune", score(goals.pace), goals.fortune)));
        for (Bracket b : List.of(Bracket.values()).reversed()) {
            Long need = goals.needed.get(b);
            if (need == null) continue;
            boolean enough = need <= goals.fortune;
            rows.add(Ui.row(b.title(), enough ? "enough Fortune"
                    : String.format(Locale.ROOT, "~%,d Fortune (+%,d)", need, need - goals.fortune),
                    enough ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        return rows;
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
