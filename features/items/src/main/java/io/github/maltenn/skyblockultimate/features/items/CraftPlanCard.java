package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CraftPlanner.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

record CraftPlanCard(List<Row> rows) {
    record Row(String name, String value, Tone tone) {
        Element draw() {
            return name.isEmpty() ? Ui.hint(value) : Ui.row(name, value, tone);
        }
    }

    static CraftPlanCard preview() {
        return new CraftPlanCard(List.of(
                new Row("Enchanted Cookie", "short 2 items", Tone.DANGER),
                new Row("Enchanted Hay Bale", "ready ×14", Tone.SUCCESS),
                new Row("Frozen Scythe", "locked · Ice X 70.8%", Tone.WARNING),
                new Row("Missing", "2.1k Enchanted Cocoa Beans", Tone.DANGER),
                new Row("Cost", "1.4M", Tone.NEUTRAL)));
    }

    Element draw() {
        return Ui.card(Ui.header("Craft plan"), rows.stream().map(Row::draw).toList());
    }

    private static String cut(String name) {
        return name.length() <= MenuValue.NAME_LIMIT ? name : name.substring(0, MenuValue.NAME_LIMIT - 1) + "…";
    }

    static long units(List<Missing> leaves) {
        return leaves.stream().map(Missing::units).reduce(0L, CraftPlanner::add);
    }

    private static Row summary(Target t) {
        String name = cut(t.name());
        if (!t.resolved()) return new Row(name, t.hint(), Tone.NEUTRAL);
        if (t.done()) return new Row(name, "done", Tone.SUCCESS);
        if (!t.locks().isEmpty()) return new Row(name, "locked · " + t.locks().getFirst(), Tone.WARNING);
        var stock = t.weakest();
        if (t.ready()) {
            String first = t.first().isEmpty() ? "" : " · craft first " + t.first().size();
            return new Row(name, stock.prefix() + (t.forged().contains(t.name()) ? "ready to forge ×" : "ready ×") + t.crafts() + first + stock.suffix(), Tone.SUCCESS);
        }
        if (t.missing().isEmpty()) return new Row(name, "open your sacks once", Tone.WARNING);
        String status = "short " + Format.shortNumber(units(t.missing())) + " items";
        return new Row(name, stock.prefix() + status + stock.suffix(), stock.uncertain() ? Tone.WARNING : Tone.DANGER);
    }

    private static void cost(List<Row> rows, Quote quote) {
        quote.coins().ifPresent(n -> rows.add(new Row("Cost", Format.coins(n), Tone.NEUTRAL)));
        if (!quote.hint().isEmpty()) rows.add(new Row("", quote.hint(), Tone.WARNING));
    }

    private static Row errors(int n) {
        return new Row("", n + (n == 1 ? " entry" : " entries") + " not understood", Tone.WARNING);
    }

    static CraftPlanCard hud(Plan plan, int limit) {
        var rows = new ArrayList<Row>();
        plan.targets().forEach(t -> rows.add(summary(t)));
        if (plan.errors() > 0) rows.add(errors(plan.errors()));
        plan.missing().stream().max(Comparator.comparingLong(Missing::units)).ifPresent(m ->
                rows.add(new Row("Missing", m.stock().prefix() + Format.shortNumber(m.units()) + " " + cut(m.item().name())
                        + m.stock().suffix(), m.stock().uncertain() ? Tone.WARNING : Tone.DANGER)));
        cost(rows, plan.cost());
        return new CraftPlanCard(rows.stream().limit(limit).toList());
    }

    /** @param toggle the row that plans the open recipe or stops doing so, empty for none */
    static Element panel(Target target, Presets presets, String unlock, int errors,
                         BazaarClick bazaar, Element toggle) {
        var rows = new ArrayList<Row>();
        var items = new HashMap<Integer, String>();
        Element heading = Ui.header("Craft amounts");
        if (target != null) {
            heading = Ui.header("Craft plan", Ui.value(Format.shortNumber(target.goal()) + " · " + target.crafts() + " crafts"));
            if (!target.locks().isEmpty()) {
                rows.add(new Row(unlock.isEmpty() ? "Locked" : "Unlock", target.locks().getFirst(), Tone.WARNING));
            }
            if (target.ready() || target.done()) {
                String label = target.done() ? "Done" : target.weakest().prefix() + "Ready";
                rows.add(new Row(label, target.weakest().age().isEmpty() ? "" : target.weakest().age() + " old", Tone.SUCCESS));
            } else if (target.missing().isEmpty() && target.locks().isEmpty()) {
                rows.add(summary(target));
            }
            if (!target.first().isEmpty()) {
                var first = target.first().entrySet().iterator().next();
                rows.add(new Row(target.forged().contains(first.getKey()) ? "Forge first" : "Craft first", cut(first.getKey()) + " ×" + first.getValue(), Tone.NEUTRAL));
            }
            for (var m : target.missing().stream().limit(3).toList()) {
                items.put(rows.size(), m.item().name());
                rows.add(new Row(cut(m.item().name()), m.stock().prefix() + "short " + Format.shortNumber(m.units())
                        + m.stock().suffix(), m.stock().uncertain() ? Tone.WARNING : Tone.DANGER));
            }
            cost(rows, target.cost());
        } else if (!unlock.isEmpty()) {
            rows.add(new Row("Unlock", unlock, Tone.WARNING));
        }
        // Leave a line for every preset, even on a long plan. The heading takes the seventh line.
        var body = new ArrayList<Element>();
        for (int i = 0; i < Math.min(6 - presets.rows().size(), rows.size()); i++) {
            var row = rows.get(i).draw();
            body.add(items.containsKey(i) ? bazaar.row(row, items.get(i)) : row);
        }
        for (var p : presets.rows()) {
            body.add(Ui.row("×" + p.crafts(), p.status(),
                    p.ready() ? Tone.SUCCESS : p.unsure() ? Tone.WARNING : Tone.DANGER));
        }
        int invalid = errors + presets.errors();
        if (invalid > 0 && body.size() < 6) body.add(errors(invalid).draw());
        if (!body.isEmpty() && toggle != Element.EMPTY) body.add(toggle);
        return body.isEmpty() ? Element.EMPTY : Ui.card(heading, body);
    }
}
