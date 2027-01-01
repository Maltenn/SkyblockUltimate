package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.time.ZoneId;
import java.time.format.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRead.*;
import static io.github.maltenn.skyblockultimate.features.garden.ContestTally.score;
import static io.github.maltenn.skyblockultimate.features.garden.GardenHud.compact;

record ContestCards(ContestTally tally, ContestBook book, Map<String, ContestPaceCards.Goals> goals) {
    private static final DateTimeFormatter LOCAL = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM,
            FormatStyle.SHORT).withZone(ZoneId.systemDefault());
    static final ContestTally.Card PREVIEW = new ContestTally.Card("3 contests", "2 Gold · 1 Silver",
            "Wheat · Gold · 1.24M crops", "", 412);

    static String contests(long n) { return n + (n == 1 ? " contest" : " contests"); }

    static Element hud(ContestTally.Card card) {
        return Ui.card(Ui.row("Claim", card.claim(), Tone.SUCCESS),
                card.medals().isEmpty() ? Element.EMPTY : Ui.row("Medals", card.medals()),
                card.last().isEmpty() ? Element.EMPTY : Ui.row("Last", card.last()),
                !card.seen().isEmpty() ? Ui.row("List read", card.seen()) : card.tickets() > 0
                        ? Ui.row("Claimed", compact(card.tickets()) + " " + Plural.of(card.tickets(), "ticket")) : Element.EMPTY);
    }

    Element panel(long limit) {
        var rows = new ArrayList<Element>();
        if (tally.count() > 0) rows.add(Ui.row("Claim", tally.brackets().replace(", ", " · "), Tone.SUCCESS));
        String medals = tally.medals().text();
        if (!medals.isEmpty() && !medals.equals(tally.brackets().replace(", ", " · "))) rows.add(Ui.row("Medals", medals));
        if (!book.complete) rows.add(Ui.hint(book.page + "/" + book.pages + " pages read"));
        int index = 0;
        for (var row : tally.rows()) {
            if (index >= limit) break;
            var stats = row.stats();
            var parts = new StringJoiner(" · ");
            stats.best().ifPresent(b -> parts.add(b.title()));
            if (stats.score() >= 0) parts.add(score(stats.score()) + " crops");
            if (stats.count() > 1) parts.add(contests(stats.count()));
            rows.add(Ui.row(row.crop(), parts.toString()));
            index++;
        }
        var claimed = new StringJoiner(" · ");
        if (tally.tickets() > 0) claimed.add(compact(tally.tickets()) + " " + Plural.of(tally.tickets(), "ticket"));
        if (tally.claimedMedals() > 0) claimed.add(compact(tally.claimedMedals()) + " " + Plural.of(tally.claimedMedals(), "medal"));
        if (tally.bits() > 0) claimed.add(compact(tally.bits()) + " Bits");
        if (claimed.length() > 0) rows.add(Ui.row("Claimed", claimed.toString()));
        if (tally.likely() > 0) rows.add(Ui.row("Probably", "+" + tally.likely() + " since last look"));
        if (rows.isEmpty()) return Element.EMPTY;
        return Ui.card(tally.count() == 0 ? Ui.header("Contests")
                : Ui.header("Contests", Ui.chip(tally.count() + " to claim", Tone.SUCCESS)), rows);
    }

    Element hover(Entry e) {
        var start = e.date().start();
        var rows = new ArrayList<Element>();
        // The locale's narrow and fixed spaces are drawn as wide gaps.
        rows.add(Ui.row("When", LOCAL.format(start).replace('\u202f', ' ').replace('\u00a0', ' ')));
        if (e.score().isPresent()) rows.add(Ui.row("Score", score(e.score().getAsLong()) + " crops"));
        int next = e.bracket().map(Enum::ordinal).orElse(Bracket.values().length) - 1;
        if (next < 0) rows.add(Ui.row("Next", "Highest medal reached"));
        else if (e.score().isPresent()) {
            var target = Bracket.values()[next];
            var required = e.thresholds().get(target);
            if (required != null && required > e.score().getAsLong()) {
                rows.add(Ui.row("Next", target.title() + " in " + score(required - e.score().getAsLong()) + " crops"));
            }
        }
        var personal = book.bests.get(e.crop());
        long best = tally.rows().stream().filter(r -> r.crop().equals(e.crop())).mapToLong(r -> r.stats().score())
                .findFirst().orElse(-1);
        if (personal != null) {
            best = Math.max(best, personal.score());
            rows.add(Ui.row("Personal best", score(personal.score()) + " crops · +" + personal.fortune() + " Fortune"));
        }
        if (best >= 0 && best == e.score().orElse(-1)) rows.add(Ui.row("Best", "This one", Tone.SUCCESS));
        else if (best >= 0 && (personal == null || best > personal.score())) rows.add(Ui.row("Best", score(best) + " crops"));
        var plan = goals.get(ContestPace.crop(e.crop()));
        if (plan != null) rows.addAll(ContestPaceCards.fortuneRows(plan));
        if (e.claimable()) rows.add(Ui.row("Reward", "Ready to claim", Tone.SUCCESS));
        String title = e.crop() + " · " + SkyblockCalendar.at(start).dateText();
        return Ui.card(e.bracket().isPresent() ? Ui.header(title, Ui.chip(e.bracket().get().title(), Tone.ACCENT))
                : Ui.header(title), rows);
    }

    static Optional<SlotDecoration> mark(Entry entry, boolean text, boolean tint) {
        var label = text ? entry.bracket().map(b -> b.name().substring(0, 1))
                .or(() -> entry.score().isPresent() ? Optional.of("-") : Optional.empty()) : Optional.<String>empty();
        var color = tint && entry.claimable() ? OptionalInt.of(0x8056DF94) : OptionalInt.empty();
        return label.isEmpty() && color.isEmpty() ? Optional.empty()
                : Optional.of(new SlotDecoration(label, 0xFFFFFF, color));
    }
}
