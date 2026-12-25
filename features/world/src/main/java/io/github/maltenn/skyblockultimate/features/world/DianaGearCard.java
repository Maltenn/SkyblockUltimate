package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.world.DianaGearRead.Piece;
import java.math.BigDecimal;
import java.util.*;

record DianaGearCard(String name, String detail) {
    static String number(Double n) {
        return n == null ? "unknown" : BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();
    }

    static DianaGearCard of(DianaGearPlan.Row row) {
        String gain = row.percent() == null ? "2 more rare mobs"
                : row.percent() < .05 ? "<+0.1%" : String.format(Locale.ROOT, "~+%.1f%%", row.percent());
        return new DianaGearCard(row.name(), gain + (row.cost() == null ? "" : " · " + DianaCrownCard.compact(row.cost())));
    }

    Element render() { return Ui.card("Diana gear", Ui.row(name, detail, Tone.ACCENT)); }

    static Element panel(DianaGearPlan plan, DianaGearMath math, int limit, String age, List<String> notes) {
        var rows = new ArrayList<Element>();
        for (var row : plan.rows().stream().limit(limit).toList()) {
            var card = of(row);
            rows.add(Ui.row(card.name(), card.detail(), Tone.ACCENT));
        }
        for (String note : notes) if (!note.isEmpty()) rows.add(Ui.hint(note));
        rows.add(Ui.hint("Magic Find " + number(math.mf()) + " · Tracking " + number(math.tracking())
                + (plan.hint().isEmpty() ? age : "")));
        if (!plan.hint().isEmpty()) rows.add(Ui.hint(plan.hint()));
        rows.add(Ui.hint("% is more rare drops · sorted by " + plan.order()));
        return Ui.card(Ui.header("Diana gear", Ui.chip("Upgrades", Tone.ACCENT)), rows);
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
        return Ui.card("Diana gear", Ui.row(name + " " + level, "~+" + amount(fact.stat(), amount) + " " + stat(fact.stat())));
    }

    static Element hover(Piece p, String slot, DianaGearPlan plan, String state, Long power,
                         Double menuM, Double menuT, Double crown, List<Element> more) {
        var rows = new ArrayList<Element>();
        if (!state.isEmpty()) rows.add(Ui.hint(state));
        if (p.mf() == null && crown != null && crown > 0) rows.add(Ui.row("Magic Find", "+" + number(crown) + " · crown"));
        if (p.mf() == null && crown == null && menuM != null && menuM > 0) rows.add(Ui.row("Magic Find", "+" + number(menuM) + " · menu"));
        if (p.tracking() == null && menuT != null && menuT > 0) rows.add(Ui.row("Tracking", "+" + number(menuT) + " · menu"));
        if (p.mf() != null && p.mf() > 0) rows.add(Ui.row("Magic Find", "+" + number(p.mf()) + " · item"));
        if (p.tracking() != null && p.tracking() > 0)
            rows.add(Ui.row("Tracking", "+" + number(p.tracking()) + " · item"));
        if (p.chain() > 0) rows.add(Ui.row("Chain", p.chain() + " burrows · item"));
        if (p.mythos()) {
            if (p.level() > 0) rows.add(Ui.row("Unearthed", p.level() + "/8 · item"));
            rows.add(Ui.hint("2x armor stats in the Hub · set bonus not counted"));
        }
        for (var f : DianaGearTable.DATA.getOrDefault(p.id(), List.of())) {
            if (f.stat().equals("mf") && (p.mf() != null || menuM != null || crown != null)
                    || f.stat().equals("tracking") && (p.tracking() != null || menuT != null)
                    || f.stat().equals("chain") && p.chain() != -1) continue;
            if (f.amount() == null) {
                rows.add(Ui.hint(stat(f.stat()) + " not known"));
                continue;
            }
            int multiplier = switch (f.per()) {
                case "tier" -> p.tiers();
                case "level" -> p.level();
                default -> -1;
            };
            String per = multiplier > 0 ? "" : per(f.per());
            rows.add(Ui.row(stat(f.stat()), "~" + amount(f.stat(), f.amount() * Math.max(1, multiplier)) + per));
        }
        if (p.chain() < -1) rows.add(Ui.hint("~" + -p.chain() + " burrows in a chain with Erudite"));
        if (!p.held().isEmpty()) rows.add(Ui.hint(p.held()));
        if (p.held().equals("FOUR_EYED_FISH")) rows.add(Ui.hint("~+5 Magic Find · +2,000 coins per burrow"));
        if (p.blade() && p.looting() >= 6) {
            var book = DianaGearTable.DATA.get("ENCHANTMENT_LOOTING_" + p.looting());
            if (book != null) rows.add(Ui.row("Looting " + p.looting(), "~+" + number(book.getFirst().amount())
                    + " Magic Find"));
        }
        if (p.id().equals("GRIFFIN;4")) rows.add(Ui.hint("King of Kings bonus not counted"));
        if (power != null && power > 0) rows.add(Ui.row("Accessory Power", power.toString()));
        for (var row : plan.rows()) if (row.slot().equals(slot) || row.id().equals(p.id())) {
            var card = of(row);
            rows.add(Ui.row(card.name(), card.detail()));
            if (row.source().endsWith(DianaGearPlan.CRAFTED)) rows.add(Ui.hint("Price to craft it"));
            if (Double.isFinite(row.value())) rows.add(Ui.hint(DianaCrownCard.compact(Math.round(row.value())) + " coins per +1%"));
        }
        rows.addAll(more);
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Diana gear"), rows);
    }
}
