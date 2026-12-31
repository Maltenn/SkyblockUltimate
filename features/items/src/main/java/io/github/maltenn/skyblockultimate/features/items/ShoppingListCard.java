package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import java.util.function.Function;

record ShoppingListCard(Element normal, Element details) {
    static ShoppingListCard build(ShoppingListPlan plan, int limit, String islands, String mode) {
        return build(plan, limit, islands, mode, currency -> OptionalLong.empty());
    }

    static ShoppingListCard build(ShoppingListPlan plan, int limit, String islands, String mode,
                                  Function<String, OptionalLong> balance) {
        return build(plan, limit, islands, mode, balance, name -> Optional.empty(), true);
    }

    /**
     * @param balance how much of a shop currency the player has, by its id
     * @param lock what keeps the recipe of an item locked, by the item's name
     * @param cost whether to say what it costs
     */
    static ShoppingListCard build(ShoppingListPlan plan, int limit, String islands, String mode,
                                  Function<String, OptionalLong> balance, Function<String, Optional<String>> lock, boolean cost) {
        if (!allowed(islands, mode)) return null;
        var rows = steps(plan, lock, 3);
        rows.addAll(rows(plan, limit, balance, cost, null));
        if (rows.isEmpty()) return null;
        if (plan.progress() > 0) rows.add(Ui.meter((float) plan.progress()));
        var details = new ArrayList<Element>();
        plan.errors().forEach(e -> details.add(Ui.hint(e)));
        for (var target : plan.targets()) {
            String status = target.done() ? "Done" : target.ready() ? "Ready" : target.left() + " left";
            if (target.saving() > 0) status = "Buy it finished · saves " + Format.coins(target.saving());
            details.add(Ui.row(target.name(), status));
            target.details().forEach(line -> details.add(Ui.hint(line)));
        }
        if (cost) prices(details, plan.instant(), plan.order(), approximate(plan));
        if (cost && plan.instant() > 0 && plan.order() > 0 && plan.instant() != plan.order()) {
            details.add(Ui.row(plan.instant() > plan.order() ? "Buy orders save" : "Instant buy saves",
                    Format.coins(Math.abs(plan.instant() - plan.order()))));
        }
        for (var leaf : plan.leaves()) {
            var shop = leaf.price().shop();
            long have = leaf.stock().amount();
            if (have > 0) details.add(Ui.row(leaf.name(), "have " + leaf.stock().prefix() + count(have)));
            if (shop.isPresent()) {
                if (!shop.get().where().isEmpty()) details.add(Ui.hint(leaf.name() + ": " + shop.get().where()));
            } else if (cost && !plan.npc() && (leaf.total(false) < 0 || leaf.total(true) < 0))
                details.add(Ui.row(leaf.name(), "No price"));
            if (!leaf.stock().age().isEmpty()) details.add(Ui.hint(leaf.name() + leaf.stock().suffix()));
        }
        return new ShoppingListCard(Ui.card(Ui.header("Shopping list"), rows), Ui.card(Ui.header("Shopping list"), details));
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

    /** The sum of each shop currency, where it says more than the one row that costs it. */
    private static void currencies(List<Element> rows, ShoppingListPlan plan, Function<String, OptionalLong> balance) {
        var need = new LinkedHashMap<String, Long>();
        var names = new HashMap<String, String>();
        var twice = new HashSet<String>();
        for (var leaf : plan.leaves()) {
            leaf.price().shop().ifPresent(shop -> {
                if (names.put(shop.currency(), shop.name()) != null) twice.add(shop.currency());
                need.merge(shop.currency(), shop.cost(leaf.units()), ShopOffer::add);
            });
        }
        need.forEach((currency, sum) -> {
            var have = balance.apply(currency);
            if (have.isPresent()) rows.add(Ui.symbolRow(names.get(currency), count(have.getAsLong()) + "/" + count(sum),
                    have.getAsLong() >= sum ? Tone.SUCCESS : Tone.NEUTRAL));
            else if (twice.contains(currency)) rows.add(Ui.symbolRow(names.get(currency), count(sum)));
        });
    }

    static List<Element> rows(ShoppingListPlan plan, int limit) {
        return rows(plan, limit, currency -> OptionalLong.empty(), true, null);
    }

    /** What can be made right now, parts before what they are for, and which targets are still locked. */
    static List<Element> steps(ShoppingListPlan plan, Function<String, Optional<String>> lock, int limit) {
        var rows = new ArrayList<Element>();
        var said = new HashSet<String>();
        for (var target : plan.targets()) {
            var locked = target.steps().stream().flatMap(step -> lock.apply(step.name()).stream()).findFirst();
            if (locked.isPresent()) {
                rows.add(Ui.row(target.name(), locked.get().isEmpty() ? "Locked" : "Locked · " + locked.get()));
                continue;
            }
            for (var step : target.steps()) {
                if (!step.now() || !said.add(step.key())) continue;
                if (step.key().equals(target.goal().key())) {
                    rows.add(Ui.row(step.name(), (step.forge() ? "Ready to forge ×" : "Ready ×") + count(step.batches()), Tone.SUCCESS));
                } else rows.add(Ui.row(step.forge() ? "Forge first" : "Craft first", step.name() + " ×" + count(step.batches())));
            }
        }
        return rows.size() <= limit ? rows : new ArrayList<>(rows.subList(0, limit));
    }

    /** @param bazaar remembers which rows open the Bazaar on their item, or null where rows cannot be clicked */
    static List<Element> rows(ShoppingListPlan plan, int limit, Function<String, OptionalLong> balance,
                              boolean showCost, BazaarClick bazaar) {
        var rows = new ArrayList<Element>();
        for (var leaf : plan.leaves().stream().limit(limit).toList()) {
            String text = (leaf.stock().uncertain() ? "~" : leaf.stock().mark()) + "×" + count(leaf.units());
            double cost = showCost ? leaf.total(plan.orders()) : -1;
            if (cost > 0) text += " · " + (plan.orders() && leaf.price().approximate() ? "~" : "") + Format.coins(cost);
            var shop = leaf.price().shop();
            String chip = shop.isPresent() ? shop.get().text(leaf.units()) : !leaf.place().isEmpty() ? leaf.place() : switch (leaf.price().route()) {
                case AUCTION -> "AH";
                case FORGE -> "Forge";
                case GATHER -> "Gather";
                case BAZAAR -> "";
            };
            var row = Ui.itemRow(leaf.key(), leaf.name(), text + (chip.isEmpty() ? "" : " · " + chip));
            rows.add(bazaar == null || leaf.price().route() != ShoppingListPrice.Route.BAZAAR ? row : bazaar.row(row, leaf.name()));
            if (!leaf.stored().isEmpty()) rows.add(Ui.hint(leaf.stored()));
        }
        if (showCost && plan.cost() > 0) rows.add(Ui.row("Total",
                (plan.orders() && approximate(plan) ? "~" : "") + Format.coins(plan.cost())));
        currencies(rows, plan, balance);
        if (plan.leaves().size() > limit) rows.add(Ui.hint("+" + (plan.leaves().size() - limit) + " more"));
        return rows;
    }
}
