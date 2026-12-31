package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Hypixel's XP left, with acquisition costs only while visiting Consumables. */
@RegisterFeature(id = "everyday.level_tasks")
public final class LevelTasks implements Feature {
    private static final String ID = "everyday.level_tasks";
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 8, 3, 20);

    private Settings settings;
    private Prices prices;
    private CraftCosts costs;
    private InstantSource clock;
    private final Map<String, LevelTasksRead.Food> foods = new HashMap<>();
    private boolean nextUnread;
    private LevelTasksRead summary;
    private String title;
    private Element panel;
    private long version;
    private FoodCosts.Market market;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        costs = context.service(CraftCosts.class);
        clock = context.service(InstantSource.class);
        var panels = context.service(MenuPanels.class);
        clear();
        context.own(panels.add(context.featureId(), contents ->
                title != null && contents.menu().filter(menu -> menu.title().equals(title)).isPresent()
                        ? panel() : Element.EMPTY));
        context.on(MenuChanged.class, event -> {
            if (event.menu().isEmpty()) clear();
            else if (event.menu().get().items().isEmpty()) title = null;
            else if (event.contentsArrived() || !foods.isEmpty()) read(event.menu().get());
        });
        context.on(PricesUpdated.class, ignored -> {
            if (!foods.isEmpty()) panels.refresh();
        });
        context.own(settings.onChange(ROWS, ignored -> {
            panel = null;
            panels.refresh();
        }));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private void clear() {
        title = null;
        panel = null;
        summary = null;
        foods.clear();
        nextUnread = false;
    }

    private void read(Menu menu) {
        boolean tasks = LevelTasksPatterns.TITLE.compiled().matcher(menu.title()).matches();
        if (!tasks && foods.isEmpty()) return;
        // Ways to Level Up also has this icon, among the categories, not in the summary slot.
        boolean consumables = LevelTasksPatterns.FOODS.compiled().matcher(menu.title()).matches()
                || menu.items().stream().anyMatch(i -> i.slot() == 4
                        && LevelTasksPatterns.SUMMARY.compiled().matcher(i.name()).matches());
        var read = LevelTasksRead.read(menu);
        // A continuation can have a different title. Require actual gain/progress icons and never
        // carry food prices onto a different category with its own summary.
        List<LevelTasksRead.Food> page = consumables || !foods.isEmpty() && read.need() == 0
                ? LevelTasksRead.foods(menu) : List.of();
        if (!consumables && page.isEmpty()) {
            clear();
            if (!tasks || read.need() == 0) return;
            summary = read;
        } else {
            boolean next = menu.items().stream().anyMatch(i -> LevelTasksPatterns.NEXT.compiled().matcher(i.name()).matches());
            // The navigation button can arrive after the food slots. On a return to page one
            // the map also holds the other page's IDs, including completed foods.
            boolean changed = false;
            for (var food : page) {
                if (!food.equals(foods.put(food.id(), food))) changed = true;
            }
            boolean unread = next && foods.size() == page.size();
            if (read.need() > 0 && !read.equals(summary)) {
                summary = read;
                changed = true;
            }
            if (!changed && unread == nextUnread && menu.title().equals(title)) return;
            nextUnread = unread;
        }
        title = menu.title();
        panel = null;
    }

    private Element panel() {
        if (!foods.isEmpty()) {
            var current = FoodCosts.Market.at(prices, clock.instant());
            long revision = costs.version();
            if (revision != version || !current.equals(market)) panel = null;
            version = revision;
            market = current;
        }
        if (panel == null) panel = build();
        return panel;
    }

    private Element build() {
        var read = summary != null ? summary : LevelTasksRead.fromFoods(List.copyOf(foods.values()));
        if (read.need() == 0) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        var ranked = foods.isEmpty() ? List.<FoodCosts>of() : market.rank(foods.values(), prices, costs);
        int size = ranked.isEmpty() ? read.tasks().size() : ranked.size();
        int max = Ui.shown(size, settings.get(ROWS).intValue());
        if (ranked.isEmpty()) {
            read.tasks().stream().limit(max).forEach(task -> rows.add(Ui.row(task.name(), Format.signed(task.left()))));
        } else {
            rows.add(Ui.columnNames("", "Total", "Coins/XP"));
            ranked.stream().limit(max).forEach(row -> rows.add(row.row()));
            if (nextUnread) rows.add(Ui.hint("Next page not read"));
        }
        if (size > max) rows.add(Ui.hint("+" + (size - max) + " more"));
        return Ui.card(Ui.header("XP left", Ui.value(Format.signed(read.need() - read.have()).substring(1))), rows);
    }
}
