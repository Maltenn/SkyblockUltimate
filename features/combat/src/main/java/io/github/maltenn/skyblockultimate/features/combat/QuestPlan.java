package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.QuestNeeds.State.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.combat.QuestNeeds.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What a player sees of one quest: the small card on the way, and the card beside the Town Board. */
record QuestPlan(FactionQuest quest, List<Step> steps, long open) {
    static QuestPlan preview() {
        return new QuestPlan(new FactionQuest(FactionQuest.Category.Fishing, "Mana Ray", 1, 0, FactionQuest.State.TODO),
                List.of(new Step("Have 1,200 mana · you have 850", TODO)), 3);
    }

    /** What is missing, where it is, then the rest. */
    Element render() {
        var rows = new ArrayList<Element>();
        for (var step : steps) if (step.state() == TODO || step.state() == LATER) rows.add(line(step));
        String where = where(quest);
        if (!where.isEmpty()) rows.add(Ui.line(where));
        for (var step : steps) if (step.state() == DONE || step.state() == TIP) rows.add(line(step));
        if (open > 1) rows.add(Ui.hint(open - 1 + " more after this"));
        return Ui.card(Ui.header(icon(quest), quest.requirement(), progress(quest)), rows);
    }

    private static Element line(Step step) {
        return switch (step.state()) {
            case TODO, LATER -> {
                int at = step.text().indexOf(" · ");
                yield at < 0 ? Ui.line(step.text())
                        : Ui.row(step.text().substring(0, at), step.text().substring(at + 3).replace("you have ", ""), Tone.WARNING);
            }
            case DONE -> Ui.row(step.text(), "✔", Tone.SUCCESS);
            case TIP -> Ui.hint(step.text());
        };
    }

    private static Element progress(FactionQuest quest) {
        return quest.amount() > 1 ? Ui.value(quest.progress() + "/" + quest.amount()) : Element.EMPTY;
    }

    /** Where a quest is done, with the chance of what it asks for. */
    static String where(FactionQuest quest) {
        var source = QuestPlace.source(quest);
        if (source == null) return "";
        return source.where() + (source.chance() > 0 ? " · " + source.chance() + "%" : "");
    }

    /** The one line beside the Town Board: what is missing, else where it is, else how it goes. */
    String first() {
        var missing = steps.stream().filter(s -> s.state() == TODO || s.state() == LATER).map(Step::text).findFirst();
        String where = where(quest);
        return missing.orElseGet(() -> !where.isEmpty() ? where
                : steps.stream().filter(s -> s.state() == TIP).map(Step::text).findFirst().orElse(""));
    }

    static String icon(FactionQuest quest) {
        String id = quest.name().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        return switch (quest.category()) {
            case Fishing -> id.replace("OBFUSCATED_", "OBFUSCATED_FISH_") + "_BRONZE";
            case Fetch -> id.equals("SULPHUR") ? "SULPHUR_ORE" : id;
            case Kuudra -> quest.tier().id;
            case Dojo -> "minecraft:leather_chestplate";
            case Rescue -> "minecraft:iron_bars";
            case Miniboss -> switch (CrimsonBoss.byName(quest.name()).orElseThrow()) {
                case BLADESOUL -> "minecraft:wither_skeleton_skull";
                case ASHFANG -> "minecraft:blaze_powder";
                case MAGE_OUTLAW -> "minecraft:blaze_rod";
                case BARBARIAN_DUKE_X -> "minecraft:golden_axe";
                case MAGMA_BOSS -> "minecraft:magma_cream";
            };
        };
    }
}
