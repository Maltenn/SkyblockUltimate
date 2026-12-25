package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.world.DianaGearRead.Piece;
import java.math.BigDecimal;
import java.util.*;

record DianaGearCard(String name, String detail) {
    static String number(Double n) {
        return n == null ? "?" : BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();
    }

    static DianaGearCard of(DianaGearPlan.Row row) {
        String gain = row.percent() == null ? "2 more rare mobs"
                : row.percent() < .05 ? "under +0.1%" : String.format(Locale.ROOT, "+%.1f%%", row.percent());
        return new DianaGearCard(row.name(), gain + (row.cost() == null ? "" : " · " + DianaCrownCard.compact(row.cost())));
    }

    Element render() { return Ui.card("Diana gear", Ui.row(name, detail, Tone.ACCENT)); }

    static Element panel(DianaGearPlan plan, DianaGearMath math, int limit, String age, List<String> notes) {
        var rows = new ArrayList<Element>();
        for (var row : plan.rows().stream().limit(limit).toList()) {
            var card = of(row);
            rows.add(Ui.row(card.name(), card.detail(), rows.isEmpty() ? Tone.ACCENT : Tone.NEUTRAL));
        }
        for (String note : notes) if (!note.isEmpty()) rows.add(Ui.hint(note));
        rows.add(Ui.hint("Magic Find " + number(math.mf()) + " · Tracking " + number(math.tracking())
                + (plan.hint().isEmpty() ? age : " · " + plan.hint())));
        rows.add(Ui.hint(plan.order() + " · gain in rare drops, estimated"));
        return Ui.card(Ui.header("Diana gear", Ui.chip("Upgrades", Tone.ACCENT)), rows);
    }

    static Element perk(String name, String id, int level) {
        var fact = DianaGearTable.DATA.get(id).getFirst();
        double amount = fact.amount() * level / Character.digit(fact.per().charAt(0), 10);
        return Ui.card("Diana gear", Ui.row(name + " " + level, "~+" + number(amount) + " " + fact.stat()),
                Ui.hint(fact.source()));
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
            rows.add(Ui.hint("2x armor stats in the Hub · live lore · set gain unknown"));
        }
        for (var f : DianaGearTable.DATA.getOrDefault(p.id(), List.of())) {
            if (f.stat().equals("mf") && (p.mf() != null || menuM != null || crown != null)
                    || f.stat().equals("tracking") && (p.tracking() != null || menuT != null)
                    || f.stat().equals("chain") && p.chain() != -1) continue;
            if (f.amount() == null) {
                rows.add(Ui.hint(f.source()));
                continue;
            }
            int multiplier = switch (f.per()) {
                case "tier" -> p.tiers();
                case "level" -> p.level();
                default -> -1;
            };
            String per = f.per().isEmpty() || multiplier > 0 ? "" : " / " + f.per();
            rows.add(Ui.row(f.stat(), "~" + number(f.amount() * Math.max(1, multiplier)) + per));
            rows.add(Ui.hint(f.source()));
        }
        if (p.chain() < -1) rows.add(Ui.hint("~" + -p.chain() + " burrows · Erudite · Fandom"));
        if (!p.held().isEmpty()) rows.add(Ui.hint(p.held()));
        if (p.held().equals("FOUR_EYED_FISH")) rows.add(Ui.hint("~+5 MF · +2,000 coins per burrow · live lore"));
        if (p.blade() && p.looting() >= 6) {
            var book = DianaGearTable.DATA.get("ENCHANTMENT_LOOTING_" + p.looting());
            if (book != null) rows.add(Ui.row("Looting " + p.looting(), "~+" + number(book.getFirst().amount())
                    + " MF · " + book.getFirst().source()));
        }
        if (p.id().equals("GRIFFIN;4")) rows.add(Ui.hint("King of Kings · Legendary amount unknown"));
        if (power != null && power > 0) rows.add(Ui.row("Magical Power", power.toString()));
        for (var row : plan.rows()) if (row.slot().equals(slot) || row.id().equals(p.id())) {
            var card = of(row);
            rows.add(Ui.row(card.name(), card.detail()));
            rows.add(Ui.hint(row.source()));
            if (Double.isFinite(row.value())) rows.add(Ui.hint(DianaCrownCard.compact(Math.round(row.value())) + " coins per +1%"));
        }
        rows.addAll(more);
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Diana gear"), rows);
    }
}
