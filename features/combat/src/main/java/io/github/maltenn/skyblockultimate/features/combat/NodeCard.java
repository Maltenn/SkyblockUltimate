package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;

final class NodeCard {
    record Row(String name, long count, double coins, boolean missing) {}
    record View(List<Row> drops, long unpriced, boolean altar) {}
    static final ValueKey<View> CARD = ValueKey.of("ender_nodes.card", View.class);

    private NodeCard() {}

    static HudWidget widget() {
        return HudWidget.builder("combat.ender_nodes").hiddenByDefault().name("hud.combat.ender_nodes")
                .placement(Placement.below(Id.of("combat.zealots"), 4)).show(Show.WHEN_ACTIVE)
                .activity(EnderNodes.MINED).content(NodeCard::content)
                .preview(EnderNodes.MINED, 38L).preview(EnderNodes.PER_HOUR, 112.0)
                .preview(EnderNodes.NESTS, 3L).preview(EnderNodes.PROFIT, 42000L)
                .preview(EnderNodes.PROFIT_PER_HOUR, 124000L)
                .preview(EnderNodes.NEAR, 2L).preview(EnderNodes.NEAREST, 8.0)
                .preview(CARD, new View(List.of(new Row("Enchanted Obsidian", 12, 32000, false),
                        new Row("Enchanted Ender Pearl", 40, 10000, false)), 0, false)).build();
    }

    private static String number(long n) { return ShortNumber.of(n); }

    private static String hourly(long rate) { return Ui.perHour(rate, number(rate)); }

    static Element content(ValueReader values) {
        View view = values.get(CARD).orElse(null);
        long mined = values.get(EnderNodes.MINED).orElse(0L);
        if (view == null || mined == 0) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Mined", number(mined)
                + hourly(Math.round(values.get(EnderNodes.PER_HOUR).orElse(0.0)))));
        values.get(EnderNodes.PROFIT).filter(coins -> coins > 0).ifPresent(coins -> rows.add(Ui.row(view.altar ? "Profit incl. altar" : "Profit",
                "+" + number(coins) + hourly(values.get(EnderNodes.PROFIT_PER_HOUR).orElse(0L)), Tone.SUCCESS)));
        long nests = values.get(EnderNodes.NESTS).orElse(0L);
        if (nests > 0) rows.add(Ui.row("Nests", number(nests)));
        String hint = values.get(EnderNodes.NPC).orElse(false) ? "NPC prices" : "";
        if (view.unpriced > 0) hint += (hint.isEmpty() ? "" : " · ") + number(view.unpriced) + " without a price";
        long near = values.get(EnderNodes.NEAR).orElse(0L);
        int space = 7 - rows.size() - (near > 0 ? 1 : 0) - (hint.isEmpty() ? 0 : 1);
        for (Row row : view.drops.stream().limit(space).toList()) {
            String price = row.coins > 0 ? number(Math.round(row.coins)) + (row.missing ? "+" : "") : "no price";
            rows.add(Ui.columns(row.name, Ui.value("×" + number(row.count)), Ui.value(price)));
        }
        if (near > 0) rows.add(Ui.row("Nearby", near + (near == 1 ? " node · " : " nodes · ")
                + Math.round(values.get(EnderNodes.NEAREST).orElse(0.0)) + " m"));
        if (!hint.isEmpty()) rows.add(Ui.hint(hint));
        return Ui.card("Ender Nodes", rows.toArray(Element[]::new));
    }
}
