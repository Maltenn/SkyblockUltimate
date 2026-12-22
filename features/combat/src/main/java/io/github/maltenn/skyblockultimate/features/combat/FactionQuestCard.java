package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.FactionQuest.State.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.*;

final class FactionQuestCard {
    private FactionQuestCard() {}

    private static String number(long value) { return String.format(Locale.US, "%,d", value); }

    static Element render(FactionQuestBook book, boolean hideClaimed, boolean daily, boolean fishing, boolean stock) {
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
                    summary.add(Ui.hint(number(next.gate - rep) + " to " + FactionTitles.title(next.gate)));
                }
            }
        }
        if (book.today > 0) summary.add(Ui.row("Rep today", "+" + number(book.today)));
        var gate = FactionTitles.next(book.best());
        if (gate != null && !book.reputation.isEmpty()) summary.add(Ui.line(gate.label + " in " + number(gate.gate - book.best())));

        var rows = new ArrayList<Element>();
        if (daily) {
            var tiers = new StringJoiner(" · ");
            for (var tier : book.remaining()) tiers.add(tier.label + " +" + FactionTitles.reward(tier));
            var bosses = Arrays.stream(CrimsonBoss.values()).filter(b -> !book.kills.contains(b))
                    .map(CrimsonBoss::displayName).toList();
            if (tiers.length() > 0 || !bosses.isEmpty()) {
                rows.add(Ui.hint("Still worth rep"));
                if (tiers.length() > 0) rows.add(Ui.line(tiers.toString()));
                for (int i = 0; i < bosses.size(); i += 2)
                    rows.add(Ui.row(String.join(" · ", bosses.subList(i, Math.min(i + 2, bosses.size()))),
                            "+" + FactionTitles.MINIBOSS + " each"));
            }
        }
        var quests = new ArrayList<Element>();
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
                String requirement = q.requirement();
                if ((!known || q.state() != TODO) && q.amount() > 1) requirement += " ×" + q.amount();
                Element status = switch (q.state()) {
                    case READY -> Ui.chip("Ready", Tone.SUCCESS);
                    case CLAIMED -> Ui.chip("Claimed", Tone.NEUTRAL);
                    case TODO -> known ? Ui.value(q.progress() + "/" + q.amount()) : Element.EMPTY;
                };
                quests.add(Element.row(4, Ui.chip(q.category().name(), Tone.NEUTRAL), Ui.line(requirement), status));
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
        return Ui.card("Mage", Ui.row("Reputation", "9,620"), Ui.hint("2,380 to Hero"),
                Ui.row("Rescue", "Ready", Tone.SUCCESS), Ui.row("Kuudra", "Basic"));
    }
}
