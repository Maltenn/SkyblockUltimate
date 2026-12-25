package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.world.DianaGearRead.Piece;
import java.math.BigDecimal;
import java.util.*;

record DianaGearCard(String name, String detail) {
    static String number(Double n) {
        return n == null ? "" : BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();
    }

    static DianaGearCard of(DianaGearPlan.Row row) {
        String gain = row.percent() == null ? "2 more rare mobs"
                : row.percent() < .05 ? "under +0.1%" : String.format(Locale.ROOT, "+%.1f%%", row.percent());
        return new DianaGearCard(row.name(), gain + (row.cost() == null ? "" : " · " + DianaCrownCard.compact(row.cost())));
    }

    Element render() { return Ui.card("Diana gear", Ui.row(name, detail)); }

    static Element panel(DianaGearPlan plan, DianaGearMath math, int limit, String age, List<String> notes) {
        var rows = new ArrayList<Element>();
        for (var row : plan.rows().stream().limit(limit).toList()) {
            var card = of(row);
            rows.add(Ui.row(card.name(), card.detail()));
        }
        for (String note : notes) if (!note.isEmpty()) rows.add(Ui.hint(note));
        String stats = (math.mf() == null ? "" : " · Magic Find " + number(math.mf()))
                + (math.tracking() == null ? "" : " · Tracking " + number(math.tracking()))
                + (plan.hint().isEmpty() ? age : " · " + plan.hint());
        if (stats.startsWith(" · ")) rows.add(Ui.hint(stats.substring(3)));
        if (!plan.rows().isEmpty()) rows.add(Ui.hint("Estimated gain in rare drops"));
        return Ui.card(Ui.header("Diana gear", Ui.value("Upgrades")), rows);
    }

    private static String label(String stat) {
        return switch (stat) {
            case "mf" -> "Magic Find";
            case "damage taken x" -> "Damage taken ×";
            case "burrow coins x" -> "Burrow coins ×";
            default -> Character.toUpperCase(stat.charAt(0)) + stat.substring(1);
        };
    }

    /** Hypixel's word for a column of the table. */
    private static String stat(String stat) {
        return switch (stat) {
            case "mf" -> "Magic Find";
            case "chain" -> "Chain, burrows";
            case "extra chain" -> "Longer chain, burrows";
            case "tracker %" -> "Tracker";
            case "with Echo %" -> "With Echo";
            default -> {
                String plain = stat.endsWith(" x") || stat.endsWith(" %") ? stat.substring(0, stat.length() - 2) : stat;
                yield Character.toUpperCase(plain.charAt(0)) + plain.substring(1);
            }
        };
    }

    private static String amount(String stat, double amount) {
        return (stat.endsWith(" x") ? "×" : "") + number(amount) + (stat.endsWith(" %") ? "%" : "");
    }

    private static String per(String per) {
        return switch (per) {
            case "" -> "";
            case "mythological" -> " on Diana mobs";
            case "X" -> " at level 10";
            default -> " per " + per;
        };
    }

    static Element perk(String name, String id, int level) {
        var fact = DianaGearTable.DATA.get(id).getFirst();
        double amount = fact.amount() * level / Character.digit(fact.per().charAt(0), 10);
        return Ui.card("Diana gear", Ui.row(name + " " + level, "~+" + number(amount) + " " + label(fact.stat())));
    }

    static Element hover(Piece p, String slot, DianaGearPlan plan, String state, Long power,
                         Double menuM, Double menuT, Double crown, List<Element> more) {
        var rows = new ArrayList<Element>();
        if (!state.isEmpty()) rows.add(Ui.hint(state));
        if (p.mf() == null && crown != null && crown > 0) rows.add(Ui.row("Magic Find", "+" + number(crown)));
        if (p.mf() == null && crown == null && menuM != null && menuM > 0) rows.add(Ui.row("Magic Find", "+" + number(menuM)));
        if (p.tracking() == null && menuT != null && menuT > 0) rows.add(Ui.row("Tracking", "+" + number(menuT)));
        if (p.mf() != null && p.mf() > 0) rows.add(Ui.row("Magic Find", "+" + number(p.mf())));
        if (p.tracking() != null && p.tracking() > 0)
            rows.add(Ui.row("Tracking", "+" + number(p.tracking())));
        if (p.chain() > 0) rows.add(Ui.row("Chain", p.chain() + " burrows"));
        if (p.mythos()) {
            if (p.level() > 0) rows.add(Ui.row("Unearthed", p.level() + "/8"));
            rows.add(Ui.hint("2× armor stats in the Hub"));
        }
        for (var f : DianaGearTable.DATA.getOrDefault(p.id(), List.of())) {
            if (f.stat().equals("mf") && (p.mf() != null || menuM != null || crown != null)
                    || f.stat().equals("tracking") && (p.tracking() != null || menuT != null)
                    || f.stat().equals("chain") && p.chain() != -1) continue;
            if (f.amount() == null) continue;
            int multiplier = switch (f.per()) {
                case "tier" -> p.tiers();
                case "level" -> p.level();
                default -> -1;
            };
            String per = f.per().isEmpty() || multiplier > 0 ? ""
                    : f.per().equals("mythological") ? " on Mythological mobs" : " per " + f.per();
            rows.add(Ui.row(label(f.stat()), "~" + number(f.amount() * Math.max(1, multiplier)) + per));
        }
        if (p.chain() < -1) rows.add(Ui.hint("About " + -p.chain() + " burrows with Erudite"));
        if (p.held().equals("FOUR_EYED_FISH")) rows.add(Ui.hint("Four-Eyed Fish: +5 Magic Find, +2,000 coins per burrow"));
        if (p.blade() && p.looting() >= 6) {
            var book = DianaGearTable.DATA.get("ENCHANTMENT_LOOTING_" + p.looting());
            if (book != null) rows.add(Ui.row("Looting " + p.looting(), "~+" + number(book.getFirst().amount())
                    + " Magic Find"));
        }
        if (power != null && power > 0) rows.add(Ui.row("Accessory Power", String.format(Locale.ROOT, "%,d", power)));
        for (var row : plan.rows()) if (row.slot().equals(slot) || row.id().equals(p.id())) {
            var card = of(row);
            rows.add(Ui.row(card.name(), card.detail()));
            if (Double.isFinite(row.value())) rows.add(Ui.hint(DianaCrownCard.compact(Math.round(row.value())) + " coins per +1%"));
        }
        rows.addAll(more);
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Diana gear"), rows);
    }
}
