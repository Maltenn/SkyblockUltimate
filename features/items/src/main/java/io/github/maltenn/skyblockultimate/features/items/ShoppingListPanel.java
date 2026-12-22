package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

final class ShoppingListPanel {
    private final ShoppingListPlan.Inputs inputs;
    private final ShoppingListPlan list;
    private String cached;
    private Element panel;

    ShoppingListPanel(ShoppingListPlan.Inputs inputs, ShoppingListPlan list) {
        this.inputs = inputs;
        this.list = list;
    }

    Element draw(Menu menu, boolean recipe, int multiplier, boolean bazaar) {
        if (menu == null || list.targets().isEmpty()) return Element.EMPTY;
        if (bazaar && menu.type().equals("bazaar_item")) {
            var leaf = BazaarMenus.productId(menu, inputs.prices()).map(list::find).orElse(null);
            if (leaf == null) return Element.EMPTY;
            var rows = new ArrayList<Element>();
            ShoppingListCard.prices(rows, leaf.total(false), leaf.total(true), leaf.price().approximate());
            return Ui.card(Ui.header("Need " + ShoppingListCard.count(leaf.units())), rows);
        }
        if (!recipe || menu.item(23).filter(i -> SupercraftPatterns.TABLE.compiled().matcher(i.name()).matches()).isEmpty()
                || menu.item(32).filter(i -> SupercraftPatterns.BUTTON.compiled().matcher(i.name()).matches()).isEmpty())
            return Element.EMPTY;
        var result = menu.item(25).orElse(null);
        if (result == null) return Element.EMPTY;
        String key = result.skyblockId().or(() -> inputs.prices().idForName(result.name())).orElse(null);
        if (key == null) return Element.EMPTY;
        String cacheKey = key + ":" + multiplier;
        if (!cacheKey.equals(cached)) {
            var goal = new ShoppingListBook.Goal(key, multiplier);
            var plan = inputs.plan(new ShoppingListBook(List.of(goal), List.of()));
            var rows = ShoppingListCard.rows(plan, 6);
            if (rows.isEmpty()) rows.add(Ui.line(plan.errors().isEmpty() ? "In stock" : plan.errors().getFirst()));
            else for (var target : list.targets()) {
                if (target.goal().key().equals(key)) rows.add(Ui.hint("On your list: " + target.left() + " left"));
            }
            panel = Ui.card(Ui.header("To buy ×" + multiplier), rows);
            cached = cacheKey;
        }
        return panel;
    }
}
