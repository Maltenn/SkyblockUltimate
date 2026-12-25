package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record ShoppingListCard(Element normal, Element details) {
    static ShoppingListCard build(ShoppingListPlan plan, int limit, String islands, String mode) {
        if (plan.leaves().isEmpty() || !allowed(islands, mode)) return null;
        var rows = rows(plan, limit);
        if (plan.progress() > 0) rows.add(Ui.meter((float) plan.progress()));
        var details = new ArrayList<Element>();
        plan.errors().forEach(e -> details.add(Ui.hint(e)));
        for (var target : plan.targets()) {
            String status = target.done() ? "Done" : target.ready() ? "Ready" : target.left() + " left";
            if (target.saving() > 0) status = "Buy it finished · saves " + Format.coins(target.saving());
            details.add(Ui.row(target.name(), status));
            target.details().forEach(line -> details.add(Ui.hint(line)));
        }
        prices(details, plan.instant(), plan.order(), approximate(plan));
        if (plan.instant() > 0 && plan.order() > 0 && plan.instant() != plan.order()) {
            details.add(Ui.row(plan.instant() > plan.order() ? "Buy orders save" : "Instant buy saves",
                    Format.coins(Math.abs(plan.instant() - plan.order()))));
        }
        for (var leaf : plan.leaves()) {
            if (!plan.npc() && (leaf.total(false) < 0 || leaf.total(true) < 0))
                details.add(Ui.row(leaf.name(), "No price"));
            if (!leaf.stock().age().isEmpty()) details.add(Ui.hint(leaf.name() + leaf.stock().suffix()));
        }
        return new ShoppingListCard(Ui.card(Ui.header("Buy list"), rows), Ui.card(Ui.header("Buy list"), details));
    }

    static boolean allowed(String islands, String mode) {
        if (islands.isBlank()) return true;
        for (String token : islands.split("[,;]")) {
            if (!token.isBlank() && Islands.id(token).equals(Islands.id(mode))) return true;
        }
        return false;
    }

    static String count(long n) { return String.format(Locale.US, "%,d", n); }

    private static boolean approximate(ShoppingListPlan plan) {
        return plan.leaves().stream().anyMatch(l -> l.price().approximate());
    }

    static void prices(List<Element> rows, double instant, double order, boolean approximate) {
        if (instant > 0) rows.add(Ui.row("Instant buy", Format.coins(instant)));
        if (order > 0) rows.add(Ui.row("Buy order", (approximate ? "~" : "") + Format.coins(order)));
    }

    static List<Element> rows(ShoppingListPlan plan, int limit) {
        var rows = new ArrayList<Element>();
        for (var leaf : plan.leaves().stream().limit(limit).toList()) {
            String text = (leaf.stock().uncertain() ? "~" : leaf.stock().mark()) + "×" + count(leaf.units());
            double cost = leaf.total(plan.orders());
            if (cost > 0) text += " · " + (plan.orders() && leaf.price().approximate() ? "~" : "") + Format.coins(cost);
            String chip = switch (leaf.price().route()) {
                case AUCTION -> "AH";
                case FORGE -> "Forge";
                case GATHER -> "Gather";
                case BAZAAR -> "";
            };
            rows.add(Ui.row(leaf.name(), text + (chip.isEmpty() ? "" : " · " + chip)));
            if (!leaf.stored().isEmpty()) rows.add(Ui.hint(leaf.stored()));
        }
        if (plan.cost() > 0) rows.add(Ui.row("Total",
                (plan.orders() && approximate(plan) ? "~" : "") + Format.coins(plan.cost())));
        if (plan.leaves().size() > limit) rows.add(Ui.hint("+" + (plan.leaves().size() - limit) + " more"));
        return rows;
    }
}
