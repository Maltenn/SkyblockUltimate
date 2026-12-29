package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.WoodCard.number;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The card on the HUD: the goal that just moved. The details key adds the closest other ones.
 *
 * @param moved the shard that just came in
 */
record GoalCard(GoalPlan plan, String moved) {
    static final ValueKey<GoalCard> KEY = ValueKey.of("foraging.goal_card", GoalCard.class);
    private static final int DETAIL_ROWS = 4;

    static HudWidget widget() {
        return HudWidget.builder("foraging.shard_goals").name("Shard goals").show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(reader -> reader.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.wood_rate"), 4)).takesTurns("foraging.lasso", -10)
                .content(GoalCard::render)
                .preview(KEY, new GoalCard(new GoalPlan(List.of(sample("Cinderbat", 21, 24), sample("Moss", 40, 96)), true),
                        ShardIds.productId("Cinderbat"))).build();
    }

    private static GoalPlan.Row sample(String name, long have, long need) {
        return new GoalPlan.Row(new GoalBook.Goal(ShardIds.productId(name), name, 0, false), have, need, -1);
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        return card == null ? Element.EMPTY : card.draw(reader.get(HudWidget.EXPANDED).orElse(false));
    }

    private Element draw(boolean details) {
        var first = plan.row(moved);
        if (first == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row(first.goal().name(), text(first), first.enough() ? Tone.SUCCESS : Tone.NEUTRAL));
        if (details) for (var row : plan.rows()) {
            if (rows.size() >= DETAIL_ROWS) break;
            if (row != first && !row.enough()) rows.add(Ui.row(row.goal().name(), row.count()));
        }
        long open = plan.open();
        return Ui.card(Ui.header("Shard goals", Ui.value(open == 0 ? "all reached" : open + " open")), rows);
    }

    private static String text(GoalPlan.Row row) {
        return !row.enough() ? row.count() : row.goal().max() ? "enough to max" : row.count() + " reached";
    }

    /** Beside the menus of the shards. {@code fusions} has lines on how to fuse a shard, {@code parts} gets what each line answers to the pointer. */
    static Element panel(GoalPlan plan, String island, long most, Map<String, List<Element>> fusions,
                         Map<Element, PanelPart> parts) {
        if (plan.rows().isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        for (var row : plan.rows()) {
            if (rows.size() >= most) break;
            Element line = Ui.row(row.goal().name(), text(row) + (row.cost() > 0 ? " · " + number(row.cost()) : ""),
                    row.enough() ? Tone.SUCCESS : Tone.NEUTRAL);
            var bazaar = bazaar(row);
            parts.put(line, new PanelPart(Optional.empty(), bazaar, Optional.empty(),
                    Optional.of(shift -> hover(row, plan.boxRead(), island, bazaar.isPresent(),
                            fusions.getOrDefault(row.goal().id(), List.of())))));
            rows.add(line);
        }
        int hidden = plan.rows().size() - rows.size();
        if (hidden > 0) rows.add(Ui.hint("+" + hidden + " more: /sbu shard"));
        if (!plan.boxRead()) rows.add(Ui.hint("open your Hunting Box"));
        else if (plan.rows().stream().anyMatch(row -> !row.known())) rows.add(Ui.hint("? open the Attribute Menu"));
        long cost = plan.cost();
        return Ui.card(Ui.header("Shard goals", cost > 0
                ? Ui.value(number(cost) + (plan.allPriced() ? "" : "+") + " coins", Tone.SUCCESS)
                : Ui.value(plan.open() + " open")), rows);
    }

    /** A shard with a price is sold at the Bazaar, and the press only opens its page. */
    private static Optional<MenuButtons.MenuButton> bazaar(GoalPlan.Row row) {
        if (row.cost() <= 0) return Optional.empty();
        String name = row.goal().name().replaceAll("[\\p{C}\\p{Zl}\\p{Zp}§;&/]", "").strip();
        return name.isEmpty() ? Optional.empty() : Optional.of(new MenuButtons.MenuButton("goal_bazaar", "Open the Bazaar",
                "minecraft:gold_ingot", "bz " + name + " Shard", MenuButtons.State.NORMAL, false));
    }

    static Element hover(GoalPlan.Row row, boolean boxRead, String island, boolean bazaar, List<Element> fusion) {
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("In your box", boxRead || row.have() > 0 ? number(row.have()) : "not read yet"));
        rows.add(Ui.row(row.goal().max() ? "To max" : "Goal", row.known() ? number(row.need()) : "open the Attribute Menu"));
        if (row.enough()) rows.add(Ui.hint(row.goal().max() ? "syphon them in the Hunting Box" : "reached"));
        else if (row.known()) {
            rows.add(Ui.row("Missing", number(row.missing()) + (row.cost() > 0 ? " · " + number(row.cost()) + " coins" : "")));
        }
        if (!row.enough()) {
            var from = ShardCatalog.rows(row.goal().id(), island, 3);
            rows.addAll(from.isEmpty() ? List.of(Ui.hint("not known who drops it")) : from);
            rows.addAll(fusion);
        }
        if (bazaar) rows.add(Ui.hint("Click: open the Bazaar"));
        return Ui.card(Ui.header(row.goal().name()), rows);
    }
}
