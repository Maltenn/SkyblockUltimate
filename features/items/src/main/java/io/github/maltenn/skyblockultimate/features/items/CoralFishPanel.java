package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** The list beside Coral's menu, and what its rows answer to the pointer. */
record CoralFishPanel(Element card, Map<Element, PanelPart> parts) {
    static final CoralFishPanel NONE = new CoralFishPanel(Element.EMPTY, Map.of());

    static CoralFishPanel build(CoralFishPlan plan, int most) {
        var reading = plan.reading();
        if (plan.missing() == 0) {
            return new CoralFishPanel(Ui.card(Ui.line("All " + reading.total() + " fish shown")), Map.of());
        }
        var rows = new ArrayList<Element>();
        var parts = new IdentityHashMap<Element, PanelPart>();
        int shown = Math.min(most, plan.ready().size());
        for (var row : plan.ready().subList(0, shown)) rows.add(row(row, plan.market(), parts));
        if (plan.ready().size() > shown) rows.add(Ui.hint("+" + (plan.ready().size() - shown) + " more"));
        var unpriced = plan.unpriced();
        int left = Math.min(most - shown, unpriced.size());
        if (left > 0) {
            rows.add(Ui.hint("No price known"));
            for (var row : unpriced.subList(0, left)) rows.add(row(row, true, parts));
            if (unpriced.size() > left) rows.add(Ui.hint("+" + (unpriced.size() - left) + " more"));
        } else if (!unpriced.isEmpty()) {
            rows.add(Ui.hint(unpriced.size() + " without a price"));
        }
        if (reading.unlisted() > 0) rows.add(Ui.hint(reading.unlisted() + " not named here"));
        if (plan.cost() > 0) rows.add(Ui.row(plan.partial() ? "At least" : "Total", Format.coins(plan.cost())));
        return new CoralFishPanel(Ui.card(Ui.header("Fish shown", Ui.value(reading.shown() + "/" + reading.total())), rows),
                parts);
    }

    private static Element row(CoralFishPlan.Row row, boolean market, Map<Element, PanelPart> parts) {
        String icon = row.id().orElse("minecraft:gray_dye");
        String name = row.fish().name();
        Element element = row.owned() ? Ui.itemRow(icon, row.fish().label(), "Owned", Tone.SUCCESS)
                : Ui.itemRow(icon, row.fish().label(), row.price() > 0 ? Format.coins(row.price()) : "");
        var lore = new ArrayList<String>();
        Optional<MenuButton> click = Optional.empty();
        if (row.owned()) {
            lore.add("You have it:");
            lore.addAll(row.places());
        } else if (market) {
            lore.add(row.price() > 0 ? String.format(Locale.US, "Lowest BIN: %,.0f coins", row.price()) : "No BIN known");
            lore.add("Click to search auctions");
            click = Optional.of(new MenuButton("coral_fish_search", "Search auctions", icon, "ahs " + name,
                    MenuButtons.State.NORMAL, false));
        } else {
            return element;
        }
        parts.put(element, new PanelPart(Optional.of(new ItemTip(icon, name, List.copyOf(lore))), click));
        return element;
    }
}
