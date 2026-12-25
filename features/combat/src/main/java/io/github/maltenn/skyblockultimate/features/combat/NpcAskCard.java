package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.combat.NpcAskBook.Status;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

record NpcAskCard(List<Status> rows) {
    static NpcAskCard preview() {
        var ask = new NpcAskBook.Ask(NpcAsk.PABLO, "Enchanted Dandelion", Optional.empty(), 0);
        var stock = new SackStock.Entry(ask.itemName(), ask.itemId(), 3, true, 0);
        return new NpcAskCard(List.of(new Status(ask, 0, Optional.of(stock), Optional.empty())));
    }

    private static String count(Status row) {
        var entry = row.sacks().orElseThrow();
        return (entry.exact() ? "" : "~") + entry.amount();
    }

    private static String price(Status row) {
        return row.cost().map(c -> " · buy " + SlayerProfit.compact(Math.round(c))).orElse("");
    }

    static String line(Status row) {
        return row.ask().npc().display + " · " + row.ask().itemName() + " · "
                + (row.phase().equals("in_sacks") ? count(row) + " in sacks" : "none held" + price(row));
    }

    Element render() {
        Status first = rows.getFirst();
        var body = new ArrayList<Element>();
        body.add(switch (first.phase()) {
            case "ready" -> Ui.row("Ready", "Hand it in", Tone.SUCCESS);
            case "in_sacks" -> Ui.row("In sacks", count(first), Tone.WARNING);
            default -> Ui.row("Held", "None" + price(first), Tone.WARNING);
        });
        for (Status row : rows.subList(1, rows.size())) {
            String detail = switch (row.phase()) {
                case "ready" -> "ready";
                case "in_sacks" -> count(row) + " in sacks";
                default -> "none";
            };
            body.add(Ui.row(row.ask().npc().display, row.ask().itemName() + " · " + detail,
                    row.held() > 0 ? Tone.SUCCESS : Tone.WARNING));
        }
        return Ui.card(Ui.header(first.ask().npc().display, Ui.value(first.ask().itemName(), Tone.ACCENT)), body);
    }
}
