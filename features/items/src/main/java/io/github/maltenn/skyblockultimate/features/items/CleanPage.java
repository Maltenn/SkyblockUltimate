package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.CleanOut.Line;
import io.github.maltenn.skyblockultimate.features.items.CleanRules.Group;
import io.github.maltenn.skyblockultimate.features.items.CleanRules.Said;
import io.github.maltenn.skyblockultimate.features.items.CleanStock.Spot;
import java.util.ArrayList;
import java.util.List;

/** The page behind {@code /sbu clean}: what has a reason to go, what only the player can say, and what stays. */
final class CleanPage implements RankedPage {
    private static final int LOOK = 20;
    private static final int PLACES = 6;

    private final CleanOut clean;
    private int ticks;

    CleanPage(CleanOut clean) {
        this.clean = clean;
        clean.look();
    }

    @Override public String title() { return "Clean out"; }

    @Override public List<String> tabs() { return List.of("Can go", "Your call", "Keep"); }

    /** The first with something in it. */
    @Override
    public int startTab() {
        return clean.lines().stream().filter(clean::shown).mapToInt(line -> tab(line.verdict().group())).min().orElse(0);
    }

    @Override
    public long version() {
        if (++ticks % LOOK == 0) clean.look();
        return clean.version();
    }

    private static int tab(Group group) { return group.out() ? 0 : group == Group.CHECK ? 1 : 2; }

    @Override
    public String facts() {
        double coins = 0;
        int items = 0, slots = 0;
        for (var line : clean.lines()) {
            if (!line.verdict().group().out() || !clean.shown(line)) continue;
            items++;
            slots += line.held().slots();
            if (line.verdict().group().coins()) coins += line.verdict().coins();
        }
        return items == 0 ? "" : Format.coins(coins) + " coins · " + slots + (slots == 1 ? " slot" : " slots");
    }

    @Override
    public List<Element> summary() {
        var all = new ArrayList<Element>();
        clean.priceNotes().forEach(note -> all.add(Ui.hint(note)));
        double coins = 0;
        int small = 0, slots = 0;
        for (var line : clean.lines()) {
            if (!line.verdict().group().out() || clean.shown(line)) continue;
            small++;
            slots += line.held().slots();
            coins += line.verdict().coins();
        }
        if (small > 0) all.add(Ui.hint("+" + small + " smaller: " + Format.coins(coins) + " coins, " + slots + (slots == 1 ? " slot" : " slots")));
        int unseen = clean.neverOpened();
        if (unseen > 0) all.add(Ui.hint(unseen + (unseen == 1 ? " storage page" : " storage pages") + " never opened"));
        if (clean.coop()) all.add(Ui.hint("Co-op: something here may be a partner's"));
        return all;
    }

    @Override
    public List<Row> rows(int tab) {
        var rows = new ArrayList<Row>();
        for (var group : Group.values()) {
            if (tab(group) != tab) continue;
            for (var line : clean.lines()) {
                if (line.verdict().group() != group || !clean.shown(line)) continue;
                rows.add(row(line, tab == 0 ? group.label : ""));
            }
        }
        return rows;
    }

    private Row row(Line line, String heading) {
        var held = line.held();
        var verdict = line.verdict();
        var first = held.spots().getFirst();
        String age = KitCard.age(first.place(), clean.now());
        String where = where(first) + (held.spots().size() > 1 ? " +" + (held.spots().size() - 1) : "") + (age.isEmpty() ? "" : " · " + age);
        String gain = verdict.group() == Group.DONATE ? verdict.facts().getFirst()[1].replace(" for the set", "")
                : verdict.group() == Group.SALVAGE ? "" : verdict.coins() <= 0 ? "No price" : Format.coins(verdict.coins());
        return new Row(held.row(), held.icon(), held.name() + (held.count() > 1 ? " ×" + Format.shortNumber(held.count()) : ""), ThemeTokens.TEXT,
                verdict.reason(), gain, where, held.spots().stream().allMatch(this::old) ? State.UNKNOWN : State.READY, heading);
    }

    private static String where(Spot spot) {
        return spot.carried() ? spot.where() : spot.place().label();
    }

    private boolean old(Spot spot) { return KitCard.old(spot.place(), clean.now(), clean.old()); }

    @Override
    public String nothing(int tab) {
        return clean.lines().isEmpty() ? "Open your storage once" : tab == 0 ? "Nothing to clear out" : "Nothing here";
    }

    @Override
    public List<Element> details(String id) {
        var line = line(id);
        if (line == null) return List.of();
        var held = line.held();
        var verdict = line.verdict();
        var body = new ArrayList<Element>();
        body.add(Ui.header(held.icon(), held.name(), held.count() > 1 ? Ui.value("×" + Format.shortNumber(held.count())) : Element.EMPTY));
        body.add(Ui.line(verdict.group().label));
        if (verdict.facts().stream().noneMatch(fact -> fact[0].equals(verdict.reason()))) body.add(Ui.hint(verdict.reason()));
        for (var fact : verdict.facts()) body.add(Ui.row(fact[0], fact[1]));
        AccessoryDetails.section(body, "Where");
        int shown = 0;
        for (var spot : held.spots()) {
            if (shown++ == PLACES) {
                AccessoryDetails.note(body, "+" + (held.spots().size() - PLACES) + " more places");
                break;
            }
            String age = KitCard.age(spot.place(), clean.now());
            String amount = held.count() > 1 ? "×" + Format.shortNumber(spot.count()) : "";
            String right = amount + (amount.isEmpty() || age.isEmpty() ? "" : " · ") + age;
            body.add(Ui.row(where(spot), right.isEmpty() ? "Now" : right, old(spot) ? Tone.WARNING : Tone.NEUTRAL));
        }
        if (held.spots().stream().anyMatch(this::old)) AccessoryDetails.note(body, "Seen a while ago. It may have moved since.");
        if (verdict.group() == Group.ALTAR) {
            AccessoryDetails.note(body, "Sacrificing destroys this piece. Only guaranteed essence counts.");
        }
        if (verdict.group() == Group.DONATE) {
            AccessoryDetails.note(body, "It becomes soulbound. You can take it back later and keep the progress.");
        }
        if (verdict.reason().equals("No use seen yet")) {
            AccessoryDetails.note(body, "After " + CleanRules.WATCHED + " days of playing without a use it moves to Can go. So far: " + clean.age(held).watched() + ".");
        }
        if (clean.coop() && verdict.group() != Group.KEEP && held.spots().stream().anyMatch(Spot::chest)) {
            AccessoryDetails.note(body, "Everybody in your co-op uses these chests. Ask before you sell it.");
        }
        return body;
    }

    /** As it is now: a word of the player changes the verdict while the row stays picked. */
    private Line line(String id) {
        return clean.lines().stream().filter(line -> line.held().row().equals(id)).findFirst().orElse(null);
    }

    @Override
    public List<Action> actions(String id) {
        var line = line(id);
        if (line == null) return List.of();
        var held = line.held();
        var group = line.verdict().group();
        var actions = new ArrayList<Action>();
        var said = clean.said(held).orElse(null);
        if (said != null) actions.add(Action.local("Undo", () -> clean.say(held, null)));
        if (said != Said.KEEP && group != Group.KEEP) actions.add(Action.local("Keep", () -> clean.say(held, Said.KEEP)));
        if (said != Said.SPARE && group == Group.CHECK) actions.add(Action.local("Don't need it", () -> clean.say(held, Said.SPARE)));
        if (clean.isMarked(held)) actions.add(Action.local("Unmark", () -> clean.unmark(held)));
        else if (group != Group.KEEP) actions.add(Action.local("Mark in menus", () -> clean.mark(List.of(held))));
        if (clean.atHome() && held.spots().stream().anyMatch(Spot::chest)) {
            actions.add(Action.local("Outline chest", () -> clean.outlineChests(held)).asMain());
        } else if (!clean.inRift()) {
            held.spots().stream().flatMap(spot -> spot.place().open().stream()).findFirst()
                    .ifPresent(button -> actions.add(Action.command(button).asMain()));
        }
        return actions;
    }
}
