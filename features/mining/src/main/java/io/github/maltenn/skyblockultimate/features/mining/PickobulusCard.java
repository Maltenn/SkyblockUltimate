package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

record PickobulusCard(long blocks, List<PickobulusModel.Material> materials, Long pity,
                      long powder, long seconds, Pair last) {
    record Pair(long predicted, long actual) {}

    static final PickobulusCard PREVIEW = new PickobulusCard(41, List.of(
            new PickobulusModel.Material("Tungsten", 28), new PickobulusModel.Material("Hard Stone", 13)),
            112L, 0, 0, new Pair(41, 38));

    Element render() {
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Blocks", Long.toString(blocks), seconds > 0 ? Tone.NEUTRAL : Tone.ACCENT));
        rows.add(Ui.hint("Visible blocks only"));
        if (seconds > 0) rows.add(Ui.hint("Ready in " + seconds + "s"));
        for (var material : materials) rows.add(Ui.row(material.name(), Integer.toString(material.count())));
        if (powder > 0) rows.add(Ui.row("Mithril Powder", "~" + MiningTab.compact(powder)));
        if (pity != null) {
            rows.add(Ui.row("Mineshaft pity", "about +" + pity));
        }
        if (last != null) rows.add(Ui.row("Last throw", last.actual + " of " + last.predicted + " blocks"));
        return Ui.card(Ui.header("Pickobulus"), rows);
    }
}
