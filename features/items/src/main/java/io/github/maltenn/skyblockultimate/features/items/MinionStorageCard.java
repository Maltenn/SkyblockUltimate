package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.Format.shortNumber;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

final class MinionStorageCard {
    private MinionStorageCard() {}

    /**
     * @param makes the product, while nothing is stored yet
     * @param plain whether the speed is the tier's own, without boosts
     * @param unread whether a chest beside the minion was not opened lately
     * @param unknown whether nothing tells the XP of what it makes
     * @param mainItems its main item alone per hour, without second drops
     * @param next what the next tier costs and brings in
     * @param fuel what a Lava Bucket in the empty fuel slot brings in
     */
    record Around(Optional<String> makes, boolean plain, Optional<MinionChests.Chest> chest, boolean unread,
                  boolean unknown, double mainItems, Optional<MinionPayback> next, Optional<Fuel> fuel, boolean taxed) {}

    record Fuel(double perDay, double days) {}

    /** Marks a number that rests on the bundled table, without the player's boosts. */
    private static String base(boolean base) {
        return base ? " base" : "";
    }

    static Element panel(MinionStorageReading reading, XpRates.Estimate xp, ProductionEstimate output,
                         Optional<XpRates.Rate> mainRate, double units, boolean turbo, Around around) {
        var rows = new ArrayList<Element>();
        int missing = xp.unknown().size();
        if (xp.totals().isEmpty()) {
            if (missing > 0 || around.unknown()) rows.add(Ui.hint("Collect once to learn the XP"));
        } else {
            rows.add(total(xp, around.unread()));
        }
        around.makes().ifPresent(name -> rows.add(Ui.row("Makes", name)));
        if (output.actionsPerHour() > 0) {
            String actions = shortNumber(output.actionsPerHour()), items = shortNumber(output.itemsPerHour());
            // One item per action would be the same number twice.
            if (!actions.equals(items)) rows.add(Ui.row("Actions", (around.plain() ? "~" : "") + actions + "/h"));
            if (output.itemsPerHour() > 0) rows.add(Ui.row("Items", "~" + items + "/h"));
            output.coinsPerHour().ifPresent(c -> rows.add(Ui.row("Coins", "~" + Format.coins(c) + "/h")));
        }
        if (reading.full()) {
            rows.add(Ui.row("Storage", "Full", Tone.DANGER));
        } else if (output.hoursToFull().isPresent()) {
            long minutes = output.minutes();
            rows.add(Ui.row("Full in", FactoryCards.shortTime(minutes * 60),
                    output.hoursToFull().getAsDouble() < 1 ? Tone.WARNING : Tone.NEUTRAL));
        }
        if (output.itemsPerHour() > 0) {
            mainRate.ifPresent(r -> rows.add(Ui.row("Earns",
                    "~" + shortNumber(around.mainItems() / units * r.xpPerItem()) + " " + r.skill() + " XP/h" + base(r.base()))));
        }
        around.chest().ifPresent(chest -> rows.add(chestRow(chest)));
        around.next().ifPresent(next -> payback(rows, next));
        around.fuel().ifPresent(fuel -> rows.add(Ui.row("Add Lava Bucket",
                "+" + Format.coins(fuel.perDay()) + "/day · " + days(fuel.days()))));
        // The Coins row above is at the price, so say why these come out a little lower.
        if (around.taxed() && (around.fuel().isPresent() || around.next().filter(n -> n.days().isPresent()).isPresent())) {
            rows.add(Ui.hint("Payback after tax"));
        }
        if (around.unread()) rows.add(Ui.hint("Open its chest to count it"));
        if (missing > 0 && !xp.totals().isEmpty()) rows.add(Ui.hint(missing + (missing == 1 ? " item type" : " item types") + " not learned yet"));
        if (around.plain() && output.actionsPerHour() > 0) rows.add(Ui.hint("Tier speed, without fuel"));
        if (xp.base() || mainRate.filter(XpRates.Rate::base).isPresent()) rows.add(Ui.hint("base: without your XP boosts"));
        if (turbo) rows.add(Ui.hint("Derpy: output doubled"));
        return Ui.card(Ui.header("Storage"), rows);
    }

    private static void payback(List<Element> rows, MinionPayback next) {
        String tier = "Tier " + Format.roman(next.tier());
        if (next.days().isEmpty()) {
            rows.add(Ui.row(tier, Format.coins(next.cost()) + " · storage only"));
            return;
        }
        double days = next.days().getAsDouble();
        rows.add(Ui.row(tier, Format.coins(next.cost()) + " · +" + Format.coins(next.perDay()) + "/day"));
        rows.add(Ui.row("Pays back in", days(days), days > 365 ? Tone.WARNING : Tone.NEUTRAL));
        // Worth a row only when it is the better way to spend the coins.
        next.another().ifPresent(other -> {
            if (other < days) rows.add(Ui.row("One more " + Format.roman(next.now()), days(other)));
        });
    }

    private static String days(double days) {
        if (days < 1) return "~" + Math.max(1, Math.round(days * 24)) + "h";
        if (days >= 730) return "~" + Format.shortNumber(Math.floor(days / 365)) + " years";
        long whole = Math.round(days);
        return "~" + whole + (whole == 1 ? " day" : " days");
    }

    private static Element total(XpRates.Estimate xp, boolean unread) {
        String text = xp.totals().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(e -> shortNumber(e.getValue()) + " " + e.getKey() + " XP")
                .collect(Collectors.joining(", "));
        boolean more = unread || !xp.unknown().isEmpty();
        return xp.exact() && !more ? Ui.row("Held", text)
                : Ui.row("Held", "~" + text + (more ? "+" : "") + base(xp.base()), Tone.NEUTRAL);
    }

    private static Element chestRow(MinionChests.Chest chest) {
        return Ui.row("Chest", shortNumber(chest.total()) + " items · " + (chest.free() == 0 ? "Full"
                : chest.free() + " free"), chest.free() == 0 ? Tone.WARNING : Tone.NEUTRAL);
    }

    /** Beside an open storage chest. */
    static Element chest(MinionChests.Chest chest, XpRates.Estimate xp) {
        var rows = new ArrayList<Element>();
        rows.add(chestRow(chest));
        if (xp.totals().isEmpty() && !xp.unknown().isEmpty()) rows.add(Ui.hint("Collect once to learn the XP"));
        if (!xp.totals().isEmpty()) rows.add(total(xp, false));
        return Ui.card(Ui.header("Minion chest"), rows);
    }

    static Element hover(MenuItem item, Optional<XpRates.Rate> rate) {
        if (rate.filter(r -> r.xpPerItem() == 0).isPresent()) return Element.EMPTY;
        return Ui.card(Ui.header(item.name()), rate.map(r ->
                Ui.row(r.skill() + " XP", "~" + shortNumber(item.count() * r.xpPerItem()) + base(r.base())))
                .orElseGet(() -> Ui.hint("XP not learned yet")));
    }
}
