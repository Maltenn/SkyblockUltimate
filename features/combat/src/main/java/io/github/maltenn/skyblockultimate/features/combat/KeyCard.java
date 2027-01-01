package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

final class KeyCard {
    private KeyCard() {}

    static String compact(double value) {
        // Coins are whole nearly always, and the general way costs half a kilobyte.
        if (value >= 0 && value < 1e15 && value == Math.rint(value)) {
            long whole = (long) value;
            if (whole > 999_990 && whole < 1_000_000) return "1M"; // rounded up, never "1000k"
            if (whole < 1_000) return Long.toString(whole);
            return hundredths(Math.ceilDiv(whole, whole >= 1_000_000 ? 10_000 : 10)) + (whole >= 1_000_000 ? "M" : "k");
        }
        int scale = value > 999_990 ? 6 : value >= 1_000 ? 3 : 0;
        return BigDecimal.valueOf(value).movePointLeft(scale).setScale(2, RoundingMode.CEILING)
                .stripTrailingZeros().toPlainString() + (scale == 6 ? "M" : scale == 3 ? "k" : "");
    }

    private static String hundredths(long n) {
        long rest = n % 100;
        String whole = Long.toString(n / 100);
        if (rest == 0) return whole;
        return whole + (rest < 10 ? ".0" : ".") + (rest % 10 == 0 ? rest / 10 : rest);
    }

    private static String rep(KeyBook.Plan p) {
        return SlayerTracker.grouped(p.tier().gate - p.repShort()) + "/" + SlayerTracker.grouped(p.tier().gate);
    }

    private static String material(KeyBook.Plan p) {
        return p.faction() == KeyFaction.MAGE ? "Mycelium" : "Red Sand";
    }

    private static String estimate(KeyBook.Plan p) {
        if (p.material().approximate() || p.stars().approximate()) return "~";
        return "";
    }

    private static Element rest(KeyBook.Plan p) {
        return Ui.row("Buy rest", (sacksUnknown(p) ? "up to " : estimate(p)) + compact(p.buyCost()) + " coins");
    }

    /** Whether the sacks could still hold what is missing. */
    private static boolean sacksUnknown(KeyBook.Plan p) {
        return p.missingMaterial() > 0 && p.material().sacksUnknown() || p.missingStars() > 0 && p.stars().sacksUnknown();
    }

    static Element hud(KeyBook.Plan p, boolean hollow, boolean cost) {
        var rows = new ArrayList<Element>();
        var header = Ui.header("Keys", Ui.value(p.tier().label + " ×" + p.held(),
                hollow && p.held() == 0 ? Tone.WARNING : Tone.NEUTRAL));
        if (p.affordable() > 0 && p.eligible()) {
            rows.add(Ui.row("Can buy", estimate(p) + p.affordable(), Tone.SUCCESS));
        } else {
            if (p.missingCoins() != null && p.missingCoins() > 0)
                rows.add(Ui.itemRow(Ui.COIN, "Coins short", compact(p.missingCoins()), Tone.WARNING));
            if (p.faction() != null && p.missingMaterial() > 0)
                rows.add(Ui.row(material(p), p.material().mark() + "/" + p.offer().material()));
            if (p.missingStars() > 0)
                rows.add(Ui.row("Stars", p.stars().mark() + "/" + p.offer().stars()));
            if (cost && p.buyCost() != null && p.buyCost() > 0) rows.add(rest(p));
        }
        if (p.repShort() != null && p.repShort() > 0) rows.add(Ui.row("Reputation", rep(p), Tone.WARNING));
        if (p.faction() == null) rows.add(Ui.row("Faction", "Open your Emissary"));
        else if (!p.offer().materialsRead()) rows.add(Ui.hint("Open your Emissary for your prices"));
        else if (p.repShort() == null) rows.add(Ui.hint("Turn on Reputation in /widget"));
        if (sacksUnknown(p)) rows.add(Ui.hint("Open your sacks once to count them"));
        return Ui.card(header, rows);
    }

    static Element panel(List<KeyBook.Plan> plans, KeyBook.Plan target, int best, boolean cost) {
        var rows = new ArrayList<Element>();
        for (var p : plans) {
            String status;
            if (p.repShort() != null && p.repShort() > 0) status = "Reputation " + rep(p);
            else if (p.missingMaterial() > 0) status = "Needs " + estimate(p)
                    + SlayerTracker.grouped(p.missingMaterial()) + " " + material(p);
            else if (p.missingStars() > 0) status = "Needs " + estimate(p) + p.missingStars()
                    + (p.missingStars() == 1 ? " star" : " stars");
            else if (p.missingCoins() == null) status = "Purse not seen yet";
            else if (p.missingCoins() > 0) status = "Needs " + compact(p.missingCoins()) + " coins";
            else if (!p.eligible()) status = "Reputation not seen yet";
            else status = "Can buy " + estimate(p) + p.affordable();
            Tone tone = p.tier().number == best ? Tone.SUCCESS : Tone.NEUTRAL;
            rows.add(Ui.columns(p.tier().label, Ui.value(status, tone), Ui.value(p.held() > 0 ? p.held() + " held" : "")));
        }
        if (cost && target.buyCost() != null && target.buyCost() > 0) rows.add(rest(target));
        if (plans.stream().anyMatch(KeyCard::sacksUnknown)) rows.add(Ui.hint("Open your sacks once to count them"));
        if (plans.stream().noneMatch(p -> p.offer().materialsRead())) rows.add(Ui.hint("Usual prices until you open your Emissary"));
        return Ui.card(Ui.header("Kuudra keys"), rows);
    }

    static Element preview() {
        return hud(new KeyBook.Plan(KeyTier.BURNING, KeyFaction.BARBARIAN, 0,
                new KeyShop.Offer(750000, 16, 2, true), new KeyBook.Stock(8, false, false),
                new KeyBook.Stock(2, false, false), 0L, 8, 0, 0, 0L, 96000d, null), false, true);
    }
}
