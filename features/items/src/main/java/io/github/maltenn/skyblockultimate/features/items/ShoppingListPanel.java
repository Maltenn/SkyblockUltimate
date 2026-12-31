package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;
import java.util.function.Function;
import java.util.function.UnaryOperator;

final class ShoppingListPanel {
    /**
     * What else stands beside a recipe.
     *
     * @param unlock how the open recipe is unlocked, empty when it is
     * @param below the amounts the player wants checked
     * @param lock see {@link ShoppingListCard#build}
     */
    record Extras(List<Element> unlock, List<Element> below, Function<String, Optional<String>> lock, boolean cost,
                  BazaarClick bazaar) {
        static final Extras NONE = new Extras(List.of(), List.of(), name -> Optional.empty(), true, null);
    }

    private final ShoppingListPlan.Inputs inputs;
    private final ShoppingListPlan list;
    private String cached;
    private Element panel;
    private Element drawn;
    private Extras with;

    private final UnaryOperator<ShoppingListPlan> placed;
    private final Element where;

    ShoppingListPanel(ShoppingListPlan.Inputs inputs, ShoppingListPlan list) { this(inputs, list, plan -> plan, Element.EMPTY); }

    /**
     * @param placed says where each material of a recipe comes from
     * @param where opens the page of sources, or empty
     */
    ShoppingListPanel(ShoppingListPlan.Inputs inputs, ShoppingListPlan list, UnaryOperator<ShoppingListPlan> placed, Element where) {
        this.inputs = inputs;
        this.list = list;
        this.placed = placed;
        this.where = where;
    }

    /** What the open recipe menu makes, empty in every other menu. */
    static Optional<String> recipe(Menu menu, Prices prices) {
        if (menu == null || menu.item(23).filter(i -> SupercraftPatterns.TABLE.compiled().matcher(i.name()).matches()).isEmpty()
                || menu.item(32).filter(i -> SupercraftPatterns.BUTTON.compiled().matcher(i.name()).matches()).isEmpty())
            return Optional.empty();
        return menu.item(25).flatMap(result -> result.skyblockId().or(() -> prices.idForName(result.name())));
    }

    /** @param toggle the row that puts the recipe's item on the list or takes it off */
    Element draw(Menu menu, boolean recipe, int multiplier, boolean bazaar, Element toggle) {
        return draw(menu, recipe, multiplier, bazaar, toggle, Extras.NONE);
    }

    Element draw(Menu menu, boolean recipe, int multiplier, boolean bazaar, Element toggle, Extras extras) {
        if (menu == null || list.targets().isEmpty()) return Element.EMPTY;
        if (bazaar && menu.type().equals("bazaar_item")) {
            var leaf = BazaarMenus.productId(menu, inputs.prices()).map(list::find).orElse(null);
            if (leaf == null) return Element.EMPTY;
            var rows = new ArrayList<Element>();
            ShoppingListCard.prices(rows, leaf.total(false), leaf.total(true), leaf.price().approximate());
            return Ui.card(Ui.header("Need " + ShoppingListCard.count(leaf.units())), rows);
        }
        String key = recipe ? recipe(menu, inputs.prices()).orElse(null) : null;
        if (key == null) return Element.EMPTY;
        String cacheKey = key + ":" + multiplier;
        // The row under the pointer is this very element, so an older one would not answer to a click.
        if (!cacheKey.equals(cached) || toggle != drawn || extras != with) {
            if (extras.bazaar() != null) extras.bazaar().clear();
            var goal = new ShoppingListBook.Goal(key, multiplier);
            var plan = placed.apply(inputs.plan(new ShoppingListBook(List.of(goal), List.of())));
            var rows = new ArrayList<Element>(extras.unlock());
            rows.addAll(ShoppingListCard.steps(plan, extras.unlock().isEmpty() ? extras.lock() : name -> Optional.empty(), 2));
            rows.addAll(ShoppingListCard.rows(plan, extras.below().isEmpty() ? 6 : 3, currency -> OptionalLong.empty(),
                    extras.cost(), extras.bazaar()));
            if (rows.isEmpty()) rows.add(Ui.line(plan.errors().isEmpty() ? "In stock" : plan.errors().getFirst()));
            else for (var target : list.targets()) {
                if (target.goal().key().equals(key)) rows.add(Ui.hint("On your list: " + target.left() + " left"));
            }
            rows.addAll(extras.below());
            if (toggle != Element.EMPTY) rows.add(toggle);
            if (where != Element.EMPTY) rows.add(where);
            panel = Ui.card(Ui.header("To buy ×" + multiplier), rows);
            cached = cacheKey;
            drawn = toggle;
            with = extras;
        }
        return panel;
    }
}
