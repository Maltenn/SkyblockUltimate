package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.MenuSearch;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "items.storage")
public final class StorageBrowserFeature implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.storage.panel", true);
    public static final Setting<String> TABS = Setting.choice("items.storage.tabs", "matches", "all", "matches", "off");
    public static final Setting<Long> ROWS = Setting.wholeNumber("items.storage.rows", 8, 3, 20);
    public static final Setting<Boolean> LORE = Setting.toggle("items.storage.lore", true);
    public static final Setting<Boolean> SACKS = Setting.toggle("items.storage.sacks", false);
    private static final Id OPEN = Id.of("items.storage_open");
    private static final Id SEARCH = Id.of("items.storage_search");
    private static final Id OPENED = Id.of("items.storage_page_opened");
    private static final long HOUR = 3_600_000L;

    private final Map<String, ValuePublisher<Long>> stats = new HashMap<>();
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private MenuButtons buttons;
    private InstantSource clock;
    private io.github.maltenn.skyblockultimate.api.event.Subscription screen;
    private StorageIndex current;
    private StorageIndex seeded;
    private String query;
    private String browserWords;
    private long settle;
    private long nextAge;
    StorageStore store;
    Prices prices;
    MenuSearch search;

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        buttons = context.service(MenuButtons.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        search = context.service(MenuSearch.class);
        for (String key : List.of("search_hits", "search_pages", "used_slots", "full_pages", "stale_pages",
                "unseen_pages", "oldest_hours")) {
            stats.put(key, context.own(values.publish(ValueKey.of("items.storage_" + key, Long.class))));
        }
        current = seeded = null;
        browserWords = null;
        baseline();
        store = new StorageStore(context, this::changed);
        store.start(context);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> baseline()));
        context.on(PricesUpdated.class, ignored -> {
            store.version++;
            changed();
        });
        var owner = context.featureId();
        context.own(context.service(MenuPanels.class).add(owner, contents -> {
            if (!settings.get(PANEL) || search.query().isEmpty()) return Element.EMPTY;
            return contents.menu().filter(StorageStore::storage).map(menu ->
                    StorageSearchPanel.build(index(search.query()), StorageStore.page(menu.title()),
                            settings.get(ROWS).intValue(), unseen(), now(), stale(), npc(), sacks())).orElse(Element.EMPTY);
        }));
        context.own(buttons.add(owner, new MenuButtons.Provider() {
            private record Key(String title, long version, String query, String mode, boolean rift) {}
            private Key key;
            private List<MenuButtons.MenuButton> cached;

            @Override public String layout() { return "side"; }
            @Override public List<MenuButtons.MenuButton> buttons(Optional<Menu> menu) {
                if (menu.filter(StorageStore::storage).isEmpty()) return List.of();
                var next = new Key(menu.get().title(), store.version, search.query(), settings.get(TABS), rift());
                if (!next.equals(key)) {
                    cached = StorageTabs.build(store.known.keySet(), StorageStore.page(next.title()),
                            index(next.query()), next.mode(), next.rift());
                    key = next;
                }
                return cached;
            }
        }));
        context.own(buttons.onUsed(owner, button -> {
            boolean browser = button.id().equals("client_items_storage");
            if (!browser && !button.id().startsWith("storage_")) return;
            for (var id : store.known.keySet()) {
                if (id.kind() != Kind.RIFT && StorageTabs.command(id).equals(button.command())) {
                    triggers.fire(OPENED, Map.of("kind", id.kind().id, "page", (long) id.number(),
                            "source", browser ? "browser" : "tab"));
                    break;
                }
            }
        }));
        context.own(triggers.listen(OPEN, fields -> {
            if (screen != null) return;
            var model = new StorageBrowser(this, (String) fields.getOrDefault("query", ""));
            context.service(ClientMenus.class).open(owner, model).ifPresentOrElse(handle -> screen = handle, this::closed);
        }));
        context.own(this::close);
        context.scheduler().every(1, this::tick);
    }

    private void close() { if (screen != null) screen.close(); }
    void closed() { screen = null; seeded = null; browserWords = null; }
    void browserWords(String words) { browserWords = words; }
    long now() { return clock.millis(); }
    long stale() { return settings.get(StoragePreview.STALE_HOURS) * HOUR; }
    boolean rift() { return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals(Islands.id("rift")); }
    private boolean npc() { return prices.valuation() == Valuation.NPC; }
    String coins(double amount) { return Format.coins(amount) + (npc() ? " NPC" : ""); }
    Optional<SackStock> sacks() { return settings.get(SACKS) ? values.get(SackStock.STOCK) : Optional.empty(); }
    private int unseen() { return store.known.size() - store.cache.pages().size(); }

    StorageIndex index(String words) {
        boolean live = words.equals(search.query());
        var old = live ? current : seeded;
        if (old != null && old.version == store.version && old.query.equals(words)) return old;
        var result = new StorageIndex(store.cache.pages(), store.version, search.forQuery(words), prices::worthOf);
        if (live) current = result;
        else seeded = result;
        return result;
    }

    private void baseline() {
        query = browserWords == null ? search.query() : browserWords;
        settle = 0;
        buttons.invalidate();
    }

    private void changed() {
        buttons.invalidate();
        if (!store.ready()) {
            baseline();
            close();
            current = seeded = null;
            stats.values().forEach(ValuePublisher::clear);
            return;
        }
        publish();
        publishSearch();
    }

    private void set(String key, long value) {
        if (value > 0) stats.get(key).set(value);
        else stats.get(key).clear();
    }

    private void publish() {
        long time = now();
        nextAge = time + 60_000;
        long used = 0, full = 0, stale = 0, oldest = 0;
        long limit = stale();
        for (var page : store.cache.pages()) {
            used += page.used();
            if (page.full()) full++;
            long age = time - page.seenMillis();
            if (age > limit) stale++;
            oldest = Math.max(age, oldest);
        }
        set("used_slots", used);
        set("full_pages", full);
        set("stale_pages", stale);
        set("oldest_hours", oldest / HOUR);
        set("unseen_pages", unseen());
    }

    private void publishSearch() {
        var index = query.isEmpty() ? null : index(query);
        set("search_hits", index == null ? 0 : index.hits);
        set("search_pages", index == null ? 0 : index.pages.size());
    }

    private void tick() {
        if (!store.ready()) return;
        long time = now();
        if (time >= nextAge) publish();
        String next = browserWords == null ? search.query() : browserWords;
        if (!query.equals(next)) {
            query = next;
            settle = query.isEmpty() ? 0 : time + 500;
            publishSearch();
        }
        if (settle != 0 && time >= settle) {
            settle = 0;
            var result = index(query);
            triggers.fire(SEARCH, Map.of("query", query, "hits", (long) result.hits, "pages", (long) result.pages.size()));
        }
    }
}
