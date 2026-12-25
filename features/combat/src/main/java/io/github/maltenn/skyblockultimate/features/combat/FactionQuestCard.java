package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.FactionQuest.State.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.*;

/** The card, made again with every point of reputation. Its lists change far less often and are kept until they do. */
final class FactionQuestCard {
    private record Row(FactionQuest quest, boolean known) {}

    private final Map<Row, Element> questRows = new HashMap<>();
    private List<KeyTier> tiers;
    private Set<CrimsonBoss> kills;
    private List<Element> worth;

    private static String number(long value) { return SlayerTracker.grouped(value); }

    static Element render(FactionQuestBook book, boolean hideClaimed, boolean daily, boolean fishing, boolean stock) {
        return new FactionQuestCard().draw(book, hideClaimed, daily, fishing, stock);
    }

    /** What still gives reputation today. */
    private List<Element> worth(FactionQuestBook book) {
        var remaining = book.remaining();
        if (worth != null && remaining.equals(tiers) && book.kills.equals(kills)) return worth;
        tiers = remaining;
        kills = Set.copyOf(book.kills);
        var rows = new ArrayList<Element>();
        var runs = new StringJoiner(" · ");
        for (var tier : remaining) runs.add(tier.label + " +" + FactionTitles.reward(tier));
        var bosses = Arrays.stream(CrimsonBoss.values()).filter(b -> !book.kills.contains(b))
                .map(CrimsonBoss::displayName).toList();
        if (runs.length() > 0 || !bosses.isEmpty()) {
            rows.add(Ui.hint("Still worth rep"));
            if (runs.length() > 0) rows.add(Ui.line(runs.toString()));
            for (int i = 0; i < bosses.size(); i += 2)
                rows.add(Ui.row(String.join(" · ", bosses.subList(i, Math.min(i + 2, bosses.size()))),
                        "+" + FactionTitles.MINIBOSS + " each"));
        }
        worth = List.copyOf(rows);
        return worth;
    }

    private static Element row(Row row) {
        var q = row.quest;
        String requirement = q.requirement();
        if ((!row.known || q.state() != TODO) && q.amount() > 1) requirement += " ×" + q.amount();
        Element status = switch (q.state()) {
            case READY -> Ui.chip("Ready", Tone.SUCCESS);
            case CLAIMED -> Ui.chip("Claimed", Tone.NEUTRAL);
            case TODO -> row.known ? Ui.value(q.progress() + "/" + q.amount()) : Element.EMPTY;
        };
        return Element.row(4, Ui.chip(q.category().name(), Tone.NEUTRAL), Ui.line(requirement), status);
    }

    Element draw(FactionQuestBook book, boolean hideClaimed, boolean daily, boolean fishing, boolean stock) {
        if (book.faction == null) return Element.EMPTY;
        var summary = new ArrayList<Element>();
        Long rep = book.rep();
        String title = book.side();
        if (rep != null) {
            title += " · " + FactionTitles.title(rep);
            var next = FactionTitles.next(rep);
            if (rep > 0) {
                summary.add(Ui.row("Reputation", number(rep)));
                if (next == null) summary.add(Ui.hint("Max"));
                else {
                    summary.add(Ui.meter((float) rep / next.gate));
                    summary.add(Ui.row("To " + FactionTitles.title(next.gate), number(next.gate - rep)));
                }
            }
        }
        if (book.today > 0) summary.add(Ui.row("Rep today", "+" + number(book.today)));
        var gate = FactionTitles.next(book.best());
        if (gate != null && !book.reputation.isEmpty()) summary.add(Ui.row("To " + gate.label + " Kuudra", number(gate.gate - book.best()) + " rep"));

        List<Element> rows = daily ? worth(book) : List.of();
        var quests = new ArrayList<Element>();
        // Progress makes a new row each time, and a day has five quests.
        if (questRows.size() > 32) questRows.clear();
        if (book.count(CLAIMED) == 5) {
            if (!summary.isEmpty() || !rows.isEmpty()) quests.add(Ui.hint("All quests claimed"));
        } else {
            for (var q : book.quests.values()) {
                if (hideClaimed && q.state() == CLAIMED) continue;
                boolean known = switch (q.category()) {
                    case Fetch -> stock;
                    case Fishing -> fishing;
                    case Miniboss, Kuudra -> true;
                    default -> false;
                };
                quests.add(questRows.computeIfAbsent(new Row(q, known), FactionQuestCard::row));
            }
        }
        if (book.count(READY) > 0) quests.add(Ui.hint("Claim at the Town Board"));
        if (summary.isEmpty() && quests.isEmpty() && rows.isEmpty()) return Element.EMPTY;
        // Keep the quest list together when the HUD folds secondary details.
        summary.addFirst(Ui.value(title, Tone.ACCENT));
        var sections = new ArrayList<Element>();
        if (!quests.isEmpty()) sections.add(Element.column(Ui.ROW_GAP, quests));
        if (!rows.isEmpty()) sections.add(Element.column(Ui.ROW_GAP, rows));
        return Ui.card(Element.column(Ui.ROW_GAP, summary), sections);
    }

    static Element preview() {
        return Ui.card(Element.column(Ui.ROW_GAP, List.of(Ui.value("Mage · Honored", Tone.ACCENT),
                        Ui.row("Reputation", "9,620"), Ui.meter(.8f), Ui.row("To Hero", "2,380"))),
                List.of(Element.column(Ui.ROW_GAP, List.of(
                        Element.row(4, Ui.chip("Rescue", Tone.NEUTRAL), Ui.line("Rescue mission"),
                                Ui.chip("Ready", Tone.SUCCESS)),
                        Ui.hint("Claim at the Town Board")))));
    }
}
