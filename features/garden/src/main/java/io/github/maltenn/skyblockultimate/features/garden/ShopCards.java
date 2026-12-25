package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ShopRead.*;

record ShopCards(ShopRates rates, ShopWallet wallet, long now, long staleDays) {
    private static final String DOT = " · ";

    private static String coins(double amount) {
        return (amount < 0 ? "−" : "") + GardenHud.compact(Math.round(Math.abs(amount)));
    }

    private String age(ShopRates.Row row) {
        long days = (now - row.seen()) / 86400;
        return days > staleDays ? DOT + "seen " + days + "d ago" : "";
    }

    private static String one(Unit unit) {
        return unit == Unit.PESTS ? "pest" : unit == Unit.KERNELS ? "Kernel" : unit.title;
    }

    private static String per(Unit unit) {
        return "Per " + one(unit) + (unit.shop == Kind.ANITA ? " medal" : "");
    }

    private Element trade(ShopRates.Row row) {
        var entry = row.entry();
        String label = entry.name() + (entry.count() > 1 ? " ×" + entry.count() : "");
        double rate = row.rate().orElseThrow();
        String buys = row.buys(wallet).map(n -> n > 0 ? DOT + "×" + n
                : DOT + row.shortage(wallet).orElseThrow() + " more needed").orElse("");
        Tone tone = rate <= 0 ? Tone.DANGER : rates.best().get(row.unit()) == row ? Tone.SUCCESS : Tone.NEUTRAL;
        return Ui.row(label, coins(rate) + " per " + one(row.unit()) + buys + age(row), tone);
    }

    private Element other(Unit u) {
        var best = rates.best().get(u);
        if (best != null) return Ui.row(per(u), coins(best.rate().orElseThrow()) + DOT + best.entry().name() + age(best));
        String prompt = switch (u.shop) {
            case ANITA -> "Open Anita";
            case SKYMART -> "Open SkyMart";
            case PESTHUNTER -> "Open Phillip's shop";
            case BAKERY -> "Open the Grand Bakery";
        };
        if (rates.rows().stream().anyMatch(r -> r.unit() == u)) {
            prompt = rates.rows().stream().anyMatch(r -> r.unit() == u && r.rate().isPresent()) ? "No gain" : "No price";
        }
        return Ui.row(u.title, prompt, Tone.NEUTRAL);
    }

    /** Kernels and the Garden's currencies are never on one card, so its wallet does not mix them either. */
    private static boolean counted(Unit unit, Kind shop) {
        return (unit == Unit.KERNELS) == (shop == Kind.BAKERY);
    }

    Element panel(Kind shop, int limit, boolean others) {
        var balance = new StringJoiner(DOT);
        var omitted = new StringJoiner(", ");
        var tail = new ArrayList<Element>();
        for (Unit u : Unit.values()) {
            if (u.shop == shop) wallet.get(u).ifPresent(n -> balance.add(String.format(Locale.ROOT, "%,d ", n) + u.title));
            else if (others && u != Unit.KERNELS && shop != Kind.BAKERY) tail.add(other(u));
            if (counted(u, shop) && rates.worth(u, wallet).isEmpty()) omitted.add(u.title);
        }
        var hints = new StringJoiner(DOT);
        var rows = new ArrayList<Element>();
        int unread = 0, unsold = 0;
        var unpriced = new TreeSet<String>();
        for (Unit u : rates.order(shop, wallet)) {
            for (var row : rates.rows()) {
                if (row.unit() != u) continue;
                if (!row.entry().readable()) unread++;
                else if (row.value().isEmpty()) unsold++;
                else if (row.rate().isEmpty()) unpriced.add(row.missing());
                else if (rows.size() < limit) rows.add(trade(row));
            }
        }
        if (unsold > 0) hints.add(unsold + " not sellable");
        if (unread > 0) hints.add(unread + " not readable");
        if (rates.rows().stream().anyMatch(r -> r.unit().shop == shop && r.rate().isPresent())
                && rates.best().keySet().stream().noneMatch(u -> u.shop == shop)) hints.add("nothing earns coins");
        if (rates.npc()) hints.add("NPC prices");
        var total = rates.total(wallet, Arrays.stream(Unit.values()).filter(u -> counted(u, shop)).toArray(Unit[]::new));
        // Four comparisons and a wallet fill the five extra lines. Share the wallet line in that case.
        boolean share = tail.size() == 4 && total.isPresent() && rows.size() == limit && hints.length() > 0;
        if (!share && hints.length() > 0) tail.addFirst(Ui.hint(hints.toString()));
        if (!unpriced.isEmpty()) tail.addFirst(Ui.hint("No price for " + String.join(", ", unpriced)));
        total.ifPresent(n -> tail.add(Ui.row("Wallet value", coins(n)
                + (omitted.length() == 0 ? "" : " without " + omitted)
                + (share ? DOT + hints : ""))));
        rows.addAll(tail);
        return Ui.card(Ui.header(shop == Kind.BAKERY ? "Grand Bakery" : "Garden shops", Ui.value(balance.toString())), rows);
    }

    static Element hud(ValueReader values) {
        var rows = new ArrayList<Element>();
        for (Unit u : Unit.values()) {
            values.get(GardenShops.rate(u)).ifPresent(rate -> values.get(GardenShops.best(u))
                    .ifPresent(name -> rows.add(Ui.row(per(u), coins(rate) + DOT + name))));
        }
        values.get(GardenShops.WALLET).ifPresent(n -> rows.add(Ui.row("Wallet value", coins(n))));
        return Ui.card(Ui.header("Garden shops"), rows);
    }
}
