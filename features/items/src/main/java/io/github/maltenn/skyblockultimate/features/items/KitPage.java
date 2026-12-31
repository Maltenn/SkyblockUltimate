package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Check;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Found;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The page behind {@code /sbu kit}: a tab for each kit, what is missing by the place it lies in, and what to leave out. */
final class KitPage implements RankedPage {
    private static final int LOOK = 20;
    /** An item of the kit that a row stands for. */
    private record Line(int index, Found found) {}

    private final Kits kits;
    private final List<String> tabs;
    private final Map<String, Line> lines = new HashMap<>();
    private int ticks;
    private int tab;
    private long version;
    private Object seen;

    KitPage(Kits kits) {
        this.kits = kits;
        tabs = kits.kits().stream().map(Kit::name).toList();
        tab = startTab();
    }

    @Override public String title() { return "Kits"; }

    @Override public List<String> tabs() { return tabs; }

    @Override public int startTab() { return Math.max(0, tabs.indexOf(kits.fetching())); }

    private Optional<Kit> kit(int tab) {
        // By name: a profile switch leaves the page without its kits.
        return tab >= tabs.size() ? Optional.empty() : kits.kits().stream().filter(kit -> kit.name().equals(tabs.get(tab))).findFirst();
    }

    @Override
    public String facts() {
        var kit = kit(tab).orElse(null);
        if (kit == null) return "";
        int items = kit.wanted().size();
        return (tabs.size() < 2 ? kit.name() + " · " : "") + items + (items == 1 ? " item" : " items") + " · saved "
                + StoragePanel.ago(kits.now() - kit.savedMillis()) + (kit.name().equals(kits.fetching()) ? " · marked in menus" : "");
    }

    @Override
    public long version() {
        if (ticks++ % LOOK == 0) kit(tab).ifPresent(kits::check);
        Object now = kits.state();
        if (!now.equals(seen)) {
            seen = now;
            version++;
        }
        return version;
    }

    @Override
    public List<Row> rows(int tab) {
        this.tab = tab;
        lines.clear();
        var kit = kit(tab).orElse(null);
        if (kit == null) return List.of();
        Check check = kits.check(kit);
        var rows = new ArrayList<Row>();
        KitCard.byPlace(check.missing()).forEach((place, all) -> all.forEach(found -> rows.add(row(check, found, place))));
        for (var found : check.items()) if (!found.missing()) rows.add(row(check, found, "With you"));
        for (int i = 0; i < kit.items().size(); i++) {
            var item = kit.items().get(i);
            if (!item.out()) continue;
            lines.put("out:" + i, new Line(i, null));
            rows.add(new Row("out:" + i, item.icon(), item.name(), ThemeTokens.TEXT, "", "", "", State.MISSING, "Left out"));
        }
        return rows;
    }

    private Row row(Check check, Found found, String group) {
        int index = index(check, found);
        String id = "item:" + index;
        lines.put(id, new Line(index, found));
        var where = found.where();
        String note = !found.missing() ? "" : where == null ? "In nothing you have opened" : found.another() ? "Another one is with you" : "";
        String amount = found.item().count() < 2 ? "" : found.missing() ? KitCard.amount(found) : "×" + Format.shortNumber(found.have());
        return new Row(id, found.item().icon(), found.item().name(), ThemeTokens.TEXT, note, amount,
                where != null && KitCard.old(where, kits.now(), kits.old()) ? KitCard.age(where, kits.now()) : "",
                found.missing() && where == null ? State.UNKNOWN : State.READY, group);
    }

    private static int index(Check check, Found found) {
        int nth = 0;
        for (var each : check.items()) {
            if (each == found) break;
            nth++;
        }
        var items = check.kit().items();
        for (int i = 0; i < items.size(); i++) if (!items.get(i).out() && nth-- == 0) return i;
        return -1;
    }

    @Override public String nothing(int tab) { return "This kit is empty"; }

    @Override
    public List<Element> details(String id) {
        var line = lines.get(id);
        var kit = kit(tab).orElse(null);
        if (line == null || kit == null || line.index >= kit.items().size()) return List.of();
        var item = kit.items().get(line.index);
        var body = new ArrayList<Element>();
        body.add(Ui.header(item.icon(), item.name(), Element.EMPTY));
        var found = line.found;
        if (found == null) {
            AccessoryDetails.note(body, "Left out by you, or it looked like something picked up.");
            return body;
        }
        if (item.count() > 1) {
            body.add(Ui.row("With you", Format.shortNumber(found.have()) + (item.any() ? "" : " of " + Format.shortNumber(item.count()))));
            body.add(Ui.row("Enough is", Format.shortNumber(item.need())));
        }
        var where = found.where();
        if (!found.missing()) {
            if (item.count() < 2) body.add(Ui.line("You have it with you"));
        } else if (where != null) {
            body.add(Ui.row("Lies in", where.label()));
            if (found.stored() > 1) body.add(Ui.row("There", Format.shortNumber(found.stored())));
            String age = KitCard.age(where, kits.now());
            if (!age.isEmpty()) body.add(Ui.row("Seen", age, KitCard.old(where, kits.now(), kits.old()) ? Tone.WARNING : Tone.NEUTRAL));
            if (found.another()) AccessoryDetails.note(body, "Another one is with you. To use that instead, hold it and type /sbu kit add " + kit.name());
            else if (!found.exact() && item.print().isPresent()) AccessoryDetails.note(body, "Not the very one you saved, but the same item.");
        } else {
            AccessoryDetails.note(body, "It is in no place you have opened since. A new one? Hold it and type /sbu kit add " + kit.name());
            var unseen = kits.unseen();
            if (!unseen.isEmpty()) AccessoryDetails.note(body, "Never opened: " + String.join(", ", unseen));
        }
        return body;
    }

    @Override
    public List<Action> actions(String id) {
        var line = lines.get(id);
        var kit = kit(tab).orElse(null);
        if (line == null || kit == null || line.index >= kit.items().size()) return List.of();
        var item = kit.items().get(line.index);
        var actions = new ArrayList<Action>();
        actions.add(Action.local(item.out() ? "Put in" : "Leave out", () -> change(line.index, item.leaveOut(!item.out()))));
        if (item.count() > 1 && !item.out()) {
            actions.add(Action.local(item.any() ? "Need as many" : "One is enough", () -> change(line.index, item.anyAmount(!item.any()))));
        }
        boolean fetching = kit.name().equals(kits.fetching());
        if (fetching) actions.add(Action.local("Stop marking", kits::stop));
        else if (!kits.check(kit).missing().isEmpty()) actions.add(Action.local("Mark in menus", () -> kit(tab).ifPresent(kits::begin)));
        var found = line.found;
        if (found == null || !found.missing()) return actions;
        KitCard.command(found, kits.inRift()).ifPresent(command -> actions.add(Action.command(command).asMain()));
        if (found.where() != null && found.where().chest() != null && kits.atHome()) {
            actions.add(Action.local("Outline chest", () -> kits.outline(List.of(found))).asMain());
        }
        return actions;
    }

    private void change(int index, Kit.Item item) {
        var kit = kit(tab).orElse(null);
        if (kit == null || index >= kit.items().size() || !kit.items().get(index).name().equals(item.name())) return;
        var items = new ArrayList<>(kit.items());
        items.set(index, item);
        kits.change(kit, items);
    }
}
