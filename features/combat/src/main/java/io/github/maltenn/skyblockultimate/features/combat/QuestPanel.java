package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** The day's quests beside the Town Board: what each needs first, a click to go there next. */
final class QuestPanel {
    private final Consumer<FactionQuest> pick;
    private final Map<Element, QuestPlan> rows = new IdentityHashMap<>();

    QuestPanel(Consumer<FactionQuest> pick) {
        this.pick = pick;
    }

    /** @param next the quest that is led to, or null */
    Element draw(List<QuestPlan> plans, FactionQuest next) {
        rows.clear();
        if (plans.isEmpty()) return Ui.card(Ui.header("Faction quests"), Ui.hint("Turn on Faction Quests in /tab"));
        var body = new ArrayList<Element>();
        for (var plan : plans) {
            var quest = plan.quest();
            boolean todo = quest.state() == FactionQuest.State.TODO;
            var state = switch (quest.state()) {
                case READY -> Ui.value("Ready", Tone.SUCCESS);
                case CLAIMED -> Ui.value("✔", Tone.SUCCESS);
                case TODO -> quest.equals(next) ? Ui.key("Next") : quest.amount() > 1
                        ? Ui.value(quest.progress() + "/" + quest.amount()) : Element.EMPTY;
            };
            // The names stand out from what they need, and what is done steps back.
            var name = quest.state() == FactionQuest.State.CLAIMED ? Ui.hint(quest.requirement()) : Ui.line(quest.requirement());
            var title = Element.row(3, new Element.ItemIcon(QuestPlan.icon(quest), Ui.SYMBOL_SIZE), name,
                    new Element.Flex(new Element.Spacer(4, 0), 1), state);
            String hint = todo ? plan.first() : "";
            var row = hint.isEmpty() ? title : Element.column(1, title, Ui.hint(hint));
            body.add(row);
            if (todo) rows.put(row, plan);
        }
        return Ui.card(Ui.header("Faction quests"), Element.column(5, body));
    }

    Optional<PanelPart> part(Element element) {
        return Optional.ofNullable(rows.get(element)).map(plan -> new PanelPart(Optional.empty(), Optional.empty(),
                Optional.of(() -> pick.accept(plan.quest())), Optional.of(shift -> plan.render())));
    }
}
