package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaCrownCard.compact;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record DianaLootCard(DianaLootBook.Summary summary, long burrows, long coins, long crown,
                     long term, long profile, long limit, boolean npc, boolean alerts) {
    static DianaLootCard preview() {
        return new DianaLootCard(new DianaLootBook.Summary(4200000, 310000, 23000, 0,
                List.of(new DianaLootBook.Row("GRIFFIN_FEATHER", 4, false, 400000))), 182, 410000,
                0, 4200000, 5000000, 6, false, true);
    }

    private String money(long value) {
        return compact(value) + (npc ? " NPC" : "");
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        long profit = summary.profit();
        if (profit > 0) rows.add(Ui.keyRow("Profit", money(profit) + Ui.perHour(summary.rate(), compact(summary.rate()))));
        if (burrows > 0) rows.add(Ui.row("Burrows", burrows
                + (summary.each() > 0 ? " · " + compact(summary.each()) + " each" : "")));
        if (coins > 0) rows.add(Ui.symbolRow("Coins dug", compact(coins)));
        if (crown > 0) rows.add(Ui.itemRow("CROWN_OF_AVARICE|minecraft:golden_helmet", "Into crown", compact(crown)));
        var drops = new ArrayList<Element>();
        for (var row : summary.rows()) {
            if (!expanded && drops.size() >= limit) break;
            drops.add(Ui.itemRow(row.id(), DianaDrops.title(row.id()) + (row.shared() ? " (shared)" : ""),
                    "×" + row.count() + (row.value() < 0 ? " · no price" : " · " + money(row.value()))));
        }
        if (summary.unknown() > 0) drops.add(Ui.row("No price known", "" + summary.unknown()));
        if (expanded) {
            if (term > 0) drops.add(Ui.row("This event", money(term)));
            if (profile > 0) drops.add(Ui.row("All time", money(profile)));
            if (!alerts) drops.add(Ui.hint("Turn on Rare drops and restarts to count drops"));
        }
        if (!drops.isEmpty()) rows.add(Element.column(Ui.ROW_GAP, drops));
        return Ui.card(Ui.header("Diana profit"), rows);
    }
}
