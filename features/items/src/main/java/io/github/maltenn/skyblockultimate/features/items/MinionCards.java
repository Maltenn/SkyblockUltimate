package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.MinionCosts.Requirement;
import io.github.maltenn.skyblockultimate.features.items.MinionUpgrades.Path;
import io.github.maltenn.skyblockultimate.features.items.MinionUpgrades.Upgrade;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.StringJoiner;
import java.util.function.Function;

final class MinionCards {
    private MinionCards() {}

    private static String coins(OptionalDouble price) {
        return price.isPresent() ? Format.coins(price.getAsDouble()) : "No price";
    }

    private static void materials(List<Element> body, Requirement r, long sacks, OptionalDouble price, long purse) {
        if (r.remaining() == 0) body.add(Ui.row("Needs", "Ready to craft", Tone.SUCCESS));
        else body.add(Ui.row(r.itemName(), "×" + amount(r.remaining())));
        if (sacks > 0 && r.remaining() > 0) body.add(Ui.row("In sacks", amount(sacks),
                sacks >= r.remaining() ? Tone.SUCCESS : Tone.NEUTRAL));
        if (price.isPresent()) body.add(Ui.row("Cost now", Format.coins(price.getAsDouble()),
                price.getAsDouble() > purse ? Tone.WARNING : Tone.NEUTRAL));
    }

    private static void materials(List<Element> body, Upgrade u, Function<String, String> names, long purse,
                                  boolean details) {
        for (var part : u.parts()) {
            body.add(Ui.row(names.apply(part.key()), "×" + amount(part.need())));
            if (part.have() > 0) body.add(Ui.row("Have", amount(part.have()),
                    part.have() >= part.need() ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        if (details) {
            // Without a price (Ironman, for one) nothing says it can be bought: it is what is missing.
            String missing = u.coins().isPresent() ? "Buy" : "Needs";
            u.buy().entrySet().stream().limit(3).forEach(e ->
                    body.add(Ui.row(missing, names.apply(e.getKey()) + " ×" + amount(e.getValue()))));
        }
        var price = price(u, purse);
        if (price != Element.EMPTY) body.add(price);
        u.where().ifPresent(npc -> body.add(Ui.row("At", npc.replace(" (NPC)", ""))));
    }

    private static Element price(Upgrade u, long purse) {
        if (u.ready() && u.fee() == 0) return Ui.row("Cost now", "Ready to craft", Tone.SUCCESS);
        if (u.coins().isEmpty()) return Element.EMPTY;
        return Ui.row("Cost now", coins(u.coins()), u.coins().orElse(0) > purse ? Tone.WARNING : Tone.NEUTRAL);
    }

    private static String amount(long count) {
        return String.format(Locale.ROOT, "%,d", count);
    }

    /** @param upgrade the recipe, for a tier whose remaining materials the menu does not say */
    static Element next(MinionMenuReading data, Requirement r, long sacks, OptionalDouble price, long purse,
                        Optional<Upgrade> upgrade, Function<String, String> names) {
        if (data.tier() >= 12) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        if (r != null) materials(rows, r, sacks, price, purse);
        else upgrade.ifPresent(u -> materials(rows, u, names, purse, false));
        var before = data.current();
        var after = data.next();
        var table = MinionTable.find(data.name());
        // Boosts are only in the menu's numbers, so never compare one of them with an unboosted one.
        if (table.isPresent() && (before.time().isEmpty() || after.time().isEmpty())) {
            before = new MinionMenuReading.Stats(table.get().stats(data.tier()).time(), before.storage());
            after = new MinionMenuReading.Stats(table.get().stats(data.tier() + 1).time(), after.storage());
        }
        if (table.isPresent() && (before.storage().isEmpty() || after.storage().isEmpty())) {
            before = new MinionMenuReading.Stats(before.time(), table.get().stats(data.tier()).storage());
            after = new MinionMenuReading.Stats(after.time(), table.get().stats(data.tier() + 1).storage());
        }
        double gain = stats(rows, before, after, true);
        if (gain > 0 && r != null && price.isPresent()) {
            rows.add(Ui.row("Coins per 1% speed", Format.coins(price.getAsDouble() / gain)));
        }
        if (data.tier() == 11) rows.add(Ui.hint("Tier XII is an NPC exchange, not a craft"));
        if (rows.isEmpty()) return Element.EMPTY;
        return Ui.card(Ui.header("Next tier", Ui.value(Format.roman(data.tier() + 1))), rows);
    }

    private static String tenths(double value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    private static String seconds(double value) {
        return tenths(value) + "s";
    }

    /** Adds what a tier gains and returns the extra actions in percent. */
    private static double stats(List<Element> rows, MinionMenuReading.Stats before, MinionMenuReading.Stats after,
                                boolean storage) {
        double gain = 0;
        if (before.time().isPresent() && after.time().isPresent()) {
            double oldTime = before.time().getAsDouble();
            double newTime = after.time().getAsDouble();
            gain = 100 * (oldTime / newTime - 1);
            if (gain != 0) rows.add(Ui.row("Speed",
                    seconds(oldTime) + " → " + seconds(newTime) + (gain > 0 ? " (+" : " (−") + tenths(Math.abs(gain)) + "%)"));
        }
        if (storage && before.storage().isPresent() && after.storage().isPresent()
                && before.storage().getAsLong() != after.storage().getAsLong()) {
            rows.add(Ui.row("Storage", before.storage().getAsLong() + " → " + after.storage().getAsLong()));
        }
        return gain;
    }

    /** The next craft of every minion with a tier left, by name. */
    static Map<String, Integer> open(CraftedMinions data) {
        var next = new HashMap<String, Integer>();
        data.icons().forEach((name, icon) -> icon.next().ifPresent(tier -> {
            if (tier < 12) next.put(name, tier);
        }));
        return next;
    }

    /** @param slot the cheapest crafts up to the next minion slot, if one is left */
    static Element overview(CraftedMinions data, List<Upgrade> cheapest, Optional<Path> slot, long unknown,
                            int locked, CraftAccess access) {
        int unique = data.uniqueCrafts();
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Next slot", data.nextSlot()
                .map(s -> s.remaining() + " to go · at " + s.at()).orElse("Max")));
        // Without every page the count is too low, so the price would be of another slot.
        slot.filter(p -> p.complete() && data.complete())
                .ifPresent(p -> rows.add(Ui.row("Slot cost", "~" + Format.coins(p.coins()))));
        var known = cheapest.stream().filter(u -> u.ready() || u.coins().isPresent() || u.held() > 0).toList();
        if (!known.isEmpty()) rows.add(Ui.header("Cheapest upgrades"));
        for (var u : known) {
            String label = u.minion() + " " + Format.roman(u.tier());
            String check = access.check(CraftAccess.key(u.minion(), u.tier()));
            if (!check.isEmpty()) label += " (" + check + ")";
            if (u.ready()) rows.add(Ui.row(label, "Ready", Tone.SUCCESS));
            else rows.add(Ui.row(label, u.coins().isEmpty() && u.held() > 0
                    ? Math.round(Math.floor(100 * u.held())) + "% held" : coins(u.coins())));
        }
        if (locked > 0) rows.add(Ui.hint(locked + (locked == 1 ? " recipe locked" : " recipes locked")));
        if (unknown > 0) rows.add(Ui.hint(unknown + " without a known recipe"));
        return Ui.card(Ui.header("Unique crafts", Ui.value(unique + (data.counted() ? "" : "+"))), rows);
    }

    static Element hover(CraftedMinions.Icon icon, Optional<Upgrade> upgrade, long purse,
                         Function<String, String> names, boolean details, CraftAccess access) {
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Crafted", ranges(icon)));
        int tier = icon.next().orElse(0);
        upgrade.ifPresent(u -> materials(rows, u, names, purse, details));
        if (tier > 1) MinionTable.find(icon.name()).ifPresent(m ->
                stats(rows, m.stats(tier - 1), m.stats(tier), details));
        String key = CraftAccess.key(icon.name(), tier);
        boolean locked = access.locked(key);
        if (locked) rows.add(Ui.hint("Recipe locked"));
        for (var need : access.needs(key)) {
            if (need.state() == AccessoryNeed.State.MET) continue;
            rows.add(Ui.hint((need.state() == AccessoryNeed.State.UNKNOWN ? "Check " : "Needs ") + need.text()));
            if (!need.progress().isEmpty()) rows.add(Ui.hint(need.progress()));
        }
        if (!locked && tier != 0 && upgrade.isEmpty()) rows.add(Ui.hint(tier == 12 ? "Tier XII is an NPC exchange" : "No recipe"));
        return Ui.card(Ui.header(icon.name(), tier == 0 ? Ui.value("Complete", Tone.SUCCESS)
                : Ui.value("Next " + Format.roman(tier))), rows);
    }

    private static String ranges(CraftedMinions.Icon icon) {
        var result = new StringJoiner(", ").setEmptyValue("None");
        for (int i = 1; i <= icon.highest(); i++) {
            if (!icon.crafted().contains(i)) continue;
            int first = i;
            while (icon.crafted().contains(i + 1)) i++;
            result.add(Format.roman(first) + (i == first ? "" : "–" + Format.roman(i)));
        }
        return result.toString();
    }

    /** The status as a word: the game shouts "BLOCKED". */
    static String words(String status) {
        return status.isEmpty() ? status : status.charAt(0) + status.substring(1).toLowerCase(Locale.ROOT);
    }

    static Element island(MinionStatus status, List<MinionStatus.Entry> problems, long hoppers) {
        var header = Ui.header("Minions", Ui.value(status.placed() + "/" + status.slots() + " placed",
                Tone.NEUTRAL));
        List<Element> rows = new ArrayList<>();
        for (var e : problems.stream().limit(4).toList()) rows.add(Ui.row((e.count() > 1 ? "×" + e.count() + " " : "") + e.label(), words(e.status()), Tone.DANGER));
        if (hoppers > 0) rows.add(Ui.row("In hoppers", Format.coins(hoppers) + "+"));
        return Ui.card(header, rows);
    }
}
