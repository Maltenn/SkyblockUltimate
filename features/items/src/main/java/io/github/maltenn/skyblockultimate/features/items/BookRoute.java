package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.*;

/** Says when lower books and an Anvil make an enchanted book for less, and when held books sell better combined. */
@RegisterFeature(id = "items.book_route")
public final class BookRoute implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.book_route.panel", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.book_route.tooltip", true);
    public static final Setting<Long> MIN_PERCENT = Setting.wholeNumber("items.book_route.min_percent", 5, 0, 90);
    public static final Setting<Long> MIN_COINS = Setting.wholeNumber("items.book_route.min_coins", 50_000, 0, 1_000_000_000);

    private Prices prices;
    private Settings settings;
    private BazaarTax tax;
    private final Map<String, Integer> held = new HashMap<>();
    private final Map<String, List<TooltipLine>> tips = new HashMap<>();
    private final Map<MenuItem, List<Tooltips.MenuLine>> icons = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        tax = context.service(BazaarTax.class);
        held.clear();
        clear();
        context.on(PricesUpdated.class, ignored -> clear());
        context.on(MenuChanged.class, ignored -> icons.clear());
        context.on(InventorySnapshot.class, snapshot -> {
            var before = Map.copyOf(held);
            held.clear();
            for (var item : snapshot.slots().values()) {
                if (item.id().equals("ENCHANTED_BOOK")) held.merge(prices.priceKey(item), item.count(), Integer::sum);
            }
            if (!before.equals(held)) tips.clear();
        });
        for (var setting : List.of(MIN_PERCENT, MIN_COINS)) {
            context.own(settings.onChange(setting, ignored -> clear()));
        }
        context.own(context.service(Values.class).observe(BazaarTax.PERCENT, ignored -> clear()));
        var tooltips = context.service(Tooltips.class);
        context.own(tooltips.add(context.featureId(), this::tooltip));
        context.own(tooltips.addMenu(context.featureId(), this::icon));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
    }

    private void clear() {
        tips.clear();
        icons.clear();
    }

    private boolean off() {
        return !settings.get(TOOLTIP) || prices.valuation() == Valuation.NPC;
    }

    private Optional<BookRoutes.Route> route(BookRoutes.Book book) {
        return BookRoutes.buy(book, prices, settings.get(MIN_PERCENT), settings.get(MIN_COINS));
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!item.id().equals("ENCHANTED_BOOK") || off()) return List.of();
        return tips.computeIfAbsent(prices.priceKey(item), key -> {
            var book = BookRoutes.parse(key).orElse(null);
            if (book == null) return List.of();
            var lines = new ArrayList<TooltipLine>();
            BookRoutes.sell(book, held.getOrDefault(key, 0), prices, tax.rate(),
                    settings.get(MIN_PERCENT), settings.get(MIN_COINS)).ifPresent(merge -> lines.add(new TooltipLine(
                    "Combine " + merge.copies() + " to " + Format.roman(merge.to()) + " before selling: +"
                            + Format.coins(merge.gain()), TooltipLine.GREEN)));
            route(book).ifPresent(route -> lines.add(new TooltipLine(text(route), TooltipLine.AQUA).asDetail()));
            return List.copyOf(lines);
        });
    }

    private static String text(BookRoutes.Route route) {
        return "Combine " + route.copies() + "× " + Format.roman(route.from()) + " for " + Format.coins(route.cost())
                + (route.saving().isPresent() ? ", saves " + Format.coins(route.saving().getAsDouble()) : "");
    }

    /** The Bazaar's own list shows one icon for all levels of a book: speak about the highest. */
    private List<Tooltips.MenuLine> icon(Menu menu, MenuItem item) {
        if (off() || !menu.type().equals("bazaar_item") || !item.itemId().equals("minecraft:enchanted_book")) return List.of();
        return icons.computeIfAbsent(item, icon -> {
            BookRoutes.Book top = null;
            int at = -1;
            for (int i = 0; i < icon.lore().size(); i++) {
                var line = BulkSalePatterns.BOOK_LEVEL.compiled().matcher(icon.lore().get(i).strip());
                if (!line.matches()) continue;
                var book = BazaarNames.book(line.group("book"), prices).orElse(null);
                if (book == null || top != null && (!book.enchant().equals(top.enchant()) || book.level() < top.level())) continue;
                top = book;
                at = i;
            }
            if (top == null) return List.of();
            int after = at;
            String level = Format.roman(top.level());
            return route(top).map(route -> List.of(new Tooltips.MenuLine(after,
                    new TooltipLine(level + ": " + text(route), TooltipLine.GREEN)))).orElse(List.of());
        });
    }

    private Optional<BookRoutes.Book> product(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null || !menu.type().equals("bazaar_item")) return Optional.empty();
        // Only a product's own page has this button. Its first lore line is the full product name.
        var button = menu.item("Buy Instantly").filter(item -> !item.lore().isEmpty());
        if (button.isEmpty()) return Optional.empty();
        return BazaarNames.book(button.get().lore().getFirst().strip(), prices).or(() -> contents.items().stream()
                .filter(item -> item.id().equals("ENCHANTED_BOOK"))
                .flatMap(item -> BookRoutes.parse(prices.priceKey(item)).stream()).findFirst());
    }

    private Element panel(MenuContents contents) {
        if (!settings.get(PANEL) || prices.valuation() == Valuation.NPC) return Element.EMPTY;
        return product(contents).flatMap(this::route).map(route -> {
            var rows = new ArrayList<Element>();
            rows.add(Ui.row("Buy " + route.copies() + "× " + Format.roman(route.from()), Format.coins(route.cost())));
            route.saving().ifPresent(saving -> rows.add(Ui.row("Saves", Format.coins(saving), Tone.SUCCESS)));
            int times = route.copies() - 1;
            rows.add(Ui.hint(times + (times == 1 ? " Anvil combine" : " Anvil combines") + ", costs XP levels"));
            return Ui.card(Ui.header("Combine books"), rows);
        }).orElse(Element.EMPTY);
    }
}
