package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Finds an item on every Backpack, Ender Chest and Rift Storage page the player has opened: beside the
 * storage menus while the search box holds words, and anywhere with {@code /sbu storage}, which also looks
 * at the other places features remember ({@link StoragePlaces}). Without words a page shows a button for
 * each other page. Every press opens one page with one command.
 */
@RegisterFeature(id = "items.storage")
public final class StorageBrowser implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.storage.panel", true);
    public static final Setting<Boolean> BUTTONS = Setting.toggle("items.storage.buttons", true);
    /** What {@code /sbu storage} opens with: every page's items, or the list of pages and results. */
    public static final Setting<Boolean> GRID = Setting.toggle("items.storage.grid", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.storage.rows", 8, 4, 16);
    private static final long HOUR = 3_600_000L;
    private static final int SUGGESTIONS = 20;

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private MenuSearch search;
    private StorageStore store;
    private StorageSearch finder;
    private StoragePlaces places;
    private StoragePanel panel;
    private Subscription screen;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        search = context.service(MenuSearch.class);
        store = StorageStore.open(context, () -> { });
        finder = new StorageSearch(store, search, context.service(Prices.class));
        places = new StoragePlaces(context, store, search);
        panel = new StoragePanel(store);
        context.on(PricesUpdated.class, event -> {
            finder.repriced();
            places.repriced();
        });
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel, panel::part));
        context.own((Subscription) this::close);
        context.own(context.service(ModCommands.class).add(context.featureId(), "storage", new ModCommands.Command() {
            @Override public String run(String input) { return show(input); }
            @Override public List<String> suggest(String typed) { return names(typed); }
        }));
    }

    /** What the title of the open menu says. Every menu asks at every repaint, so a title is read once. */
    private String readTitle;
    private StorageLayout.PageId page;
    private boolean storageMenu;

    private Element panel(MenuContents contents) {
        String title = contents.menu().map(Menu::title).orElse("");
        if (!title.equals(readTitle)) {
            readTitle = title;
            page = StorageLayout.page(title).orElse(null);
            storageMenu = page != null || StorageLayout.overview(title);
        }
        var open = page;
        if (!store.ready() || !storageMenu) return panel.empty();
        panel.at(open, rift(), clock.millis(), stale(settings));
        String words = search.query();
        if (!words.isEmpty()) {
            if (!settings.get(PANEL)) return panel.empty();
            places.look(false, rift());
            return panel.found(finder.find(words), places.find(words), settings.get(ROWS).intValue());
        }
        // The Storage menu is itself a button for each page.
        return open != null && settings.get(BUTTONS) ? panel.buttons() : panel.empty();
    }

    /** From this age on a page's reading is old. */
    static long stale(Settings settings) {
        return settings.get(StoragePreview.STALE_HOURS) * HOUR;
    }

    private boolean rift() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals(Islands.id("rift"));
    }

    private String show(String words) {
        if (!store.ready()) throw new IllegalArgumentException("Your SkyBlock profile is not known yet. Try again in a moment.");
        // Let the chat finish closing before the screen opens.
        context.scheduler().after(1, () -> {
            if (screen != null || !store.ready()) return;
            var menu = new StorageMenu(store, finder, places, values, settings, clock::millis, this::rift, words, search::show,
                    this::close, () -> screen = null);
            context.service(ClientMenus.class).open(context.featureId(), menu).ifPresent(handle -> screen = handle);
        });
        return "";
    }

    private List<String> names(String typed) {
        String start = typed.toLowerCase(Locale.ROOT);
        if (!store.ready()) return List.of();
        places.look(true, rift());
        return Stream.concat(store.pages().stream().flatMap(page -> page.slots().stream()).map(StoragePage.Slot::name),
                        places.names().stream())
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(start)).distinct().sorted()
                .limit(SUGGESTIONS).toList();
    }

    private void close() {
        if (screen != null) screen.close();
        screen = null;
    }
}
