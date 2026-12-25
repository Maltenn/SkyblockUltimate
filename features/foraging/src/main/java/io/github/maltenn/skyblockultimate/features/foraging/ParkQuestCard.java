package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

record ParkQuestCard(ParkQuestChain quest, List<String> done, Long have, boolean estimated,
                     Optional<ParkQuestRead> objective) {
    static ParkQuestCard preview() {
        return new ParkQuestCard(ParkQuestChain.ALL.get(1), List.of("Foraging Tutorial"), 41L, false,
                Optional.empty());
    }

    Element render(boolean details) {
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Talk to", quest.npc() + " · " + quest.area()));
        if (quest.index() == 4) rows.add(Ui.hint("First stand in the campfire for Trial of Fire I"));
        if (quest.asks().isPresent()) {
            var live = objective.filter(o -> o.disagrees(quest));
            Long count = live.map(ParkQuestRead::have).orElse(have);
            long target = live.map(ParkQuestRead::need).orElseGet(quest.asks()::getAsLong);
            boolean ready = count != null && count >= target;
            Tone tone = ready ? Tone.SUCCESS : Tone.WARNING;
            String amount = count == null ? "?" : (estimated && live.isEmpty() ? "about " : "") + count;
            Element logs = Ui.row(quest.item(), count == null ? target + " needed" : amount + "/" + target, tone);
            rows.add(ready ? Element.row(Ui.ROW_GAP, Element.flex(logs), Ui.chip("Ready", tone)) : logs);
            if (count != null) rows.add(Ui.meter(Math.min(1, (float) count / target), tone));
        }
        objective.ifPresent(o -> rows.add(Ui.row("Objective", (o.text() + " " + o.progress()).strip())));
        // Keep the hand-in instructions together when the HUD folds the card to two rows.
        var body = new ArrayList<Element>();
        body.add(Element.column(Ui.ROW_GAP, rows));
        if (details) {
            body.add(Ui.row("Unlocks", quest.unlocks()));
            if (!done.isEmpty()) body.add(Ui.row("Done", String.join(", ", done)));
        }
        return Ui.card(Ui.header(quest.name(), Ui.chip(quest.index() + "/" + ParkQuestChain.ALL.size(), Tone.ACCENT)), body);
    }
}
