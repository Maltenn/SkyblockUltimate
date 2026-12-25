package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays.Guide;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "items.crafting_helper")
public final class CraftingHelper implements Feature {
    private static final int NAME = 20;
    private static final int LINE = 20;
    private final Map<Element, PanelPart> actions = new IdentityHashMap<>();
    private final Guide[] marks = new Guide[32];
    private final CraftGrid.Matcher matcher = new CraftGrid.Matcher();
    private Menu shown;
    private Recipes recipes;
    private Prices prices;
    private CraftCosts costs;
    private Values values;
    private Settings settings;
    private InventoryQuery inventory;
    private InstantSource clock;
    private SkyblockState state;
    private Triggers triggers;

    @Override public void activate(FeatureContext context) {
        recipes = context.service(Recipes.class);
        prices = context.service(Prices.class);
        costs = context.service(CraftCosts.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        inventory = context.service(InventoryQuery.class);
        clock = context.service(InstantSource.class);
        state = context.service(SkyblockState.class);
        triggers = context.service(Triggers.class);
        CraftChoices.SESSION.open(context);
        shown = null;
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel,
                element -> Optional.ofNullable(actions.get(element))));
        context.own(context.service(SlotOverlays.class).addGuides(context.featureId(), (slot, menu) ->
                menu == shown && slot >= 10 && slot < marks.length ? Optional.ofNullable(marks[slot]) : Optional.empty()));
    }

    private Element action(String label, Runnable run) {
        var row = Ui.row(label, ">");
        actions.put(row, PanelPart.local(run));
        return row;
    }

    private Element panel(MenuContents contents) {
        actions.clear();
        shown = null;
        Menu menu = contents.menu().orElse(null);
        if (menu == null || !menu.type().equals("craft_item") || menu.slots() < 32 || recipes.size() == 0)
            return Element.EMPTY;
        boolean mirror = values.get(SkyblockValues.AREA)
                .filter(a -> state.compiled(DancePatterns.AREA).matcher(a).matches()).isPresent();
        var grid = CraftGrid.read(menu, contents.items(), prices, mirror);
        var choices = CraftChoices.SESSION.of(values);
        Recipe selected = choices.current(recipes, clock.millis());
        var rows = new ArrayList<Element>();
        boolean picked = selected != null;
        if (!picked) {
            var matches = matcher.matches(grid, recipes);
            if (matches.isEmpty()) return Element.EMPTY;
            if (matches.size() > 1) {
                var result = menu.item(grid.result()).flatMap(MenuItem::skyblockId);
                for (var row : matches) {
                    long missing = row.inputs().stream().mapToLong(s -> grid.cell(s.slot(), s).left()).sum();
                    String status = missing > 0 ? " needs " + missing
                            : result.filter(CraftChoices.key(row)::equals).isPresent() ? " making" : " ready";
                    rows.add(action(name(CraftChoices.key(row)) + status,
                            () -> choices.select(row, clock.millis())));
                }
                return Ui.card(Ui.header("Possible crafts"), rows);
            }
            selected = matches.getFirst();
        }
        Recipe recipe = selected;
        Arrays.fill(marks, null);
        var targets = new RecipeStack[9];
        for (var stack : recipe.inputs()) targets[stack.slot()] = stack;
        for (int index = 0; index < targets.length; index++) {
            var cell = grid.cell(index, targets[index]);
            marks[grid.slot(index)] = guide(cell, targets[index]);
            if (cell.state() == CraftGrid.State.WRONG)
                rows.add(Ui.hint("Wrong item: row " + (index / 3 + 1) + ", column " + (index % 3 + 1)));
        }
        shown = menu;
        ingredients(recipe, grid, rows);
        if (picked)
            rows.add(action("Clear guide", () -> choices.select(null, clock.millis())));
        else rows.add(action("Keep guide", () -> choices.select(recipe, clock.millis())));
        if (settings.get(Setting.toggle("items.recipe_book.enabled", true)))
            rows.add(action("Search recipes", () -> triggers.fire(RecipeBook.OPEN, Map.of("query", "@craft"))));
        var output = recipe.outputs().getFirst();
        return Ui.card(Ui.header((output.count() > 1 ? output.count() + "x " : "") + name(output.key())), rows);
    }

    /** Short enough for the panel to fit beside the menu on a 480 pixel wide screen (1080p at GUI scale 4). */
    private String name(String key) {
        String name = ShoppingListBook.name(prices, key);
        return name.length() <= NAME ? name : name.substring(0, NAME - 1).stripTrailing() + "\u2026";
    }

    static Guide guide(CraftGrid.Cell cell, RecipeStack target) {
        var mark = switch (cell.state()) {
            case EMPTY -> null;
            case RIGHT -> SlotDecoration.text("\u2713", TooltipLine.GREEN);
            case WRONG -> SlotDecoration.text("x" + cell.left(), TooltipLine.RED);
            case EXTRA -> SlotDecoration.text("x", TooltipLine.RED);
            case MISSING -> SlotDecoration.text(Long.toString(cell.left()), TooltipLine.AQUA);
            case SHORT -> SlotDecoration.text("+" + cell.left(), TooltipLine.GOLD);
        };
        boolean picture = cell.state() == CraftGrid.State.MISSING || cell.state() == CraftGrid.State.WRONG;
        return mark == null ? null : new Guide(picture ? target.key() : "", mark);
    }

    private void ingredients(Recipe recipe, CraftGrid grid, List<Element> rows) {
        var need = new LinkedHashMap<String, Long>();
        for (var stack : recipe.inputs()) need.merge(stack.key(), stack.count(), Long::sum);
        var bag = new HashMap<String, Long>();
        inventory.contains(stack -> {
            bag.merge(prices.priceKey(stack), (long) stack.count(), Long::sum);
            return false;
        });
        var sacks = values.get(SackStock.STOCK);
        long crafts = Long.MAX_VALUE;
        boolean npc = prices.valuation() == Valuation.NPC;
        double cost = recipe.coins();
        for (var part : need.entrySet()) {
            String key = part.getKey();
            String label = name(key);
            long placed = grid.cells().values().stream().filter(s -> s.key().equals(key))
                    .mapToLong(RecipeStack::count).sum();
            long carried = bag.getOrDefault(key, 0L);
            long have = carried + placed;
            crafts = Math.min(crafts, have / part.getValue());
            String count = have == 0 ? "Need " + part.getValue() : have + "/" + part.getValue();
            boolean fits = label.length() + count.length() <= LINE;
            rows.add(Ui.itemRow(key, label, fits ? count : ""));
            var stock = sacks.flatMap(s -> s.forItem(key).or(() -> s.forName(ShoppingListBook.name(prices, key)).filter(e -> e.itemId().isEmpty())));
            var detail = new StringJoiner("  ");
            if (!fits) detail.add(count);
            if (placed > 0) detail.add("Grid " + placed);
            if (carried > 0) detail.add("Carried " + carried);
            stock.filter(e -> e.amount() > 0).ifPresent(e -> detail.add("Sacks " + (e.exact() ? "" : "~") + e.amount()));
            var quote = npc ? Optional.<CraftQuote>empty() : costs.quote(key);
            if (have < part.getValue()) quote.ifPresent(q -> detail.add(switch (q.route()) {
                case INSTANT_BUY, BUY_ORDER -> "Bazaar";
                case AUCTION -> "Auction";
                case NPC_SHOP -> "NPC";
                case CRAFT -> "Craft";
            }));
            if (have < part.getValue() && quote.isEmpty()) ShopOffer.find(recipes, prices, key)
                    .ifPresent(offer -> detail.add(offer.text(part.getValue() - have)));
            if (detail.length() > 0) rows.add(Ui.hint(detail.toString()));
            double unit = npc ? prices.worthOf(key).orElse(-1) : quote.map(CraftQuote::unitCost).orElse(-1.0);
            cost += unit > 0 ? unit * part.getValue() : Double.NaN;
        }
        if (crafts > 0 && crafts < Long.MAX_VALUE) rows.add(Ui.row("You can craft", Long.toString(crafts)));
        var output = recipe.outputs().getFirst();
        double value = prices.worthOf(output.key()).orElse(-1) * output.count();
        if (cost > 0 && value > 0) rows.add(Ui.row(npc ? "Cost / NPC" : "Cost / sale",
                Format.coins(cost) + " / " + Format.coins(value)));
    }
}
