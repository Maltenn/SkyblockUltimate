package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.*;
import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandCompletions;
import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.command.CompletionQuery;
import io.github.maltenn.skyblockultimate.api.command.CompletionSource;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import io.github.maltenn.skyblockultimate.features.items.SetBook.Kind;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** The Armor Sets and Equipment Sets of the Wardrobe (/wardrobe). The Loadouts menu is {@link Loadouts}'s. */
@RegisterFeature(id = "items.wardrobe")
public final class Wardrobe implements Feature, MenuButtons.Provider, CompletionSource {
    private static final String ID = "items.wardrobe";
    public static final Setting<Boolean> NUMBERS = Setting.toggle(ID + ".numbers", true);
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle(ID + ".highlight_equipped", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<String> VIEW = Setting.choice(ID + ".view", "page", "page", "all").onlyIf(PANEL);
    public static final Setting<Long> PANEL_ROWS = Setting.wholeNumber(ID + ".panel_rows", 12, 4, 27).more().onlyIf(PANEL);
    public static final Setting<Boolean> HIDE_EMPTY = Setting.toggle(ID + ".hide_empty", true).more().onlyIf(PANEL);
    public static final Setting<Boolean> HIDE_LOCKED = Setting.toggle(ID + ".hide_locked", true).more().onlyIf(PANEL);
    public static final Setting<Boolean> FAVOURITES_FIRST = Setting.toggle(ID + ".favourites_first", false).onlyIf(PANEL);
    public static final Setting<Boolean> HOVER = Setting.toggle(ID + ".hover", true);
    public static final Setting<Boolean> MODEL = Setting.toggle(ID + ".model", true);
    public static final Setting<Boolean> STATS = Setting.toggle(ID + ".stats", true).more();
    public static final Setting<Boolean> VALUES = Setting.toggle(ID + ".values", true);
    public static final Setting<Boolean> PAGE_BUTTONS = Setting.toggle(ID + ".page_buttons", true);
    public static final Setting<Boolean> WORN_CHECK = Setting.toggle(ID + ".worn_check", true).more();

    public static final Setting<Boolean> COMPLETE = Setting.toggle(ID + ".complete", true);
    public static final Setting<String> FAV_ARMOR = Setting.text(ID + ".favourites.armor", "");
    public static final Setting<String> FAV_EQUIPMENT = Setting.text(ID + ".favourites.equipment", "");

    public static final ValueKey<Long> SLOT = ValueKey.of("wardrobe.slot", Long.class);
    public static final ValueKey<String> LABEL = ValueKey.of("wardrobe.label", String.class);
    public static final ValueKey<Long> PAGE = ValueKey.of("wardrobe.page", Long.class);
    public static final ValueKey<Long> KNOWN = ValueKey.of("wardrobe.known", Long.class);
    public static final ValueKey<Long> EQUIPMENT_SLOT = ValueKey.of("equipment_set.slot", Long.class);
    public static final ValueKey<String> EQUIPMENT_LABEL = ValueKey.of("equipment_set.label", String.class);
    public static final ValueKey<Long> SETS = ValueKey.of("wardrobe.sets", Long.class);
    public static final ValueKey<Long> VALUE = ValueKey.of("wardrobe.value", Long.class);
    public static final ValueKey<Long> WORN = ValueKey.of("wardrobe.worn", Long.class);
    public static final ValueKey<String> WORN_LABEL = ValueKey.of("wardrobe.worn_label", String.class);
    public static final ValueKey<Boolean> WORN_MIXED = ValueKey.of("wardrobe.worn_mixed", Boolean.class);
    private static final List<ValueKey<SkyblockItem>> ARMOR_KEYS =
            List.of(ARMOR_HELMET, ARMOR_CHESTPLATE, ARMOR_LEGGINGS, ARMOR_BOOTS);

    /** What the pieces of each armor set look like, by set number: only as the game sent them, so never saved. */
    private static final Kept<Map<Integer, List<WornPiece>>> SEEN = new Kept<>(HashMap::new);

    private Settings settings;
    private WornLooks looks;
    private Map<Element, WardrobeBook.StoredSet> rows = Map.of();
    private Values values;
    private Tracker tracker;
    private Triggers triggers;
    private Prices prices;
    private ItemUpgrades upgrades;
    private MenuButtons controls;
    private MenuPanels panels;
    private io.github.maltenn.skyblockultimate.api.event.Subscription hoverRegistration;
    private ValuePublisher<Long> sets, value, worn, slot, page, known, equipmentSlot;
    private ValuePublisher<String> label, slotLabel, equipmentLabel;
    private ValuePublisher<Boolean> mixed;
    private ValuePublisher<KeptItems> kept;
    private InstantSource clock;
    private String profile;
    private Integer previous;
    private WardrobeBook book = new WardrobeBook();
    private SetShelf shelf;
    private Menu current, lastRead;
    private Kind kind;
    private List<SkyblockItem> priced;
    private Element panel;
    /** Switches between this page on models and the list of every page. */
    private Element strip = Element.EMPTY;
    private List<MenuButton> buttons;
    private int reads;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        looks = context.service(WornLooks.class);
        SEEN.open(context);
        upgrades = ItemValue.upgrades(context);
        controls = context.service(MenuButtons.class);
        clock = context.service(InstantSource.class);
        kept = context.own(values.publish(KeptItems.WARDROBE));
        sets = context.own(values.publish(SETS));
        value = context.own(values.publish(VALUE));
        worn = context.own(values.publish(WORN));
        label = context.own(values.publish(WORN_LABEL));
        mixed = context.own(values.publish(WORN_MIXED));
        slot = context.own(values.publish(SLOT));
        slotLabel = context.own(values.publish(LABEL));
        page = context.own(values.publish(PAGE));
        known = context.own(values.publish(KNOWN));
        equipmentSlot = context.own(values.publish(EQUIPMENT_SLOT));
        equipmentLabel = context.own(values.publish(EQUIPMENT_LABEL));
        shelf = null;
        // Until 0.1.0-alpha.8 the numbers of these sets were kept by Loadouts.
        shelf = new SetShelf(context, tracker, context.service(Trackers.class).tracker(Id.of(Loadouts.ID)),
                Map.of(ARMOR, FAV_ARMOR, EQUIPMENT, FAV_EQUIPMENT), NUMBERS, HIGHLIGHT, this::publish);
        publish();
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), shelf::decorate));
        context.own(this::save);
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isEmpty()) return;
            save();
            closeHover();
            profile = null;
            current = lastRead = null;
            previous = null;
            book = new WardrobeBook();
            changed();
        });
        context.own(values.observe(PROFILE_ID, id -> id.ifPresent(this::identify)));
        values.get(PROFILE_ID).ifPresent(this::identify);
        // An island transfer may retain all four armor values without publishing them again.
        context.own(values.observe(ISLAND, ignored -> previous = values.get(WORN).map(Long::intValue).orElse(null)));
        for (var key : ARMOR_KEYS) context.own(values.observe(key, ignored -> match(true)));
        context.own(settings.onChange(WORN_CHECK, ignored -> {
            previous = null;
            match(false);
        }));
        // The shelf hears of it first.
        for (var setting : List.of(FAV_ARMOR, FAV_EQUIPMENT)) {
            context.own(settings.onChange(setting, ignored -> invalidate()));
        }
        for (var setting : List.of(PANEL, HIDE_EMPTY, HIDE_LOCKED, FAVOURITES_FIRST, VALUES, PAGE_BUTTONS)) {
            context.own(settings.onChange(setting, ignored -> invalidate()));
        }
        context.own(settings.onChange(PANEL_ROWS, ignored -> invalidate()));
        context.own(settings.onChange(VIEW, ignored -> invalidate()));
        panels = context.service(MenuPanels.class);
        for (var setting : List.of(HOVER, MODEL, STATS, VALUES)) {
            context.own(settings.onChange(setting, ignored -> {
                if (setting == MODEL) invalidate();
                panels.refresh(); // the card under the pointer follows
            }));
        }
        context.own(this::closeHover);
        context.on(MenuChanged.class, event -> read(event.menu().orElse(null)));
        context.own(settings.onChange(ItemValue.STARS, ignored -> priced = null));
        context.on(PricesUpdated.class, ignored -> priced = null);
        context.service(SkyblockState.class).menu().ifPresent(this::read);
        context.own(panels.add(context.featureId(), this::panel, this::part));
        context.own(controls.add(context.featureId(), this));
        CommandCompletions commands;
        try {
            commands = context.service(CommandCompletions.class);
        } catch (IllegalStateException missing) {
            return;
        }
        context.own(commands.register("wardrobe", this));
        context.own(commands.register("wd", this));
    }

    private void publish() {
        if (shelf == null) return; // still being built
        shelf.publish(ARMOR, slot, slotLabel).map(i -> (long) i.page()).ifPresentOrElse(page::set, page::clear);
        shelf.publish(EQUIPMENT, equipmentSlot, equipmentLabel);
        shelf.count(ARMOR, known);
    }

    /** Pages for /wd in chat. */
    @Override
    public List<Completion> candidates(CompletionQuery query) {
        if (query.argIndex() != 0 || !settings.get(COMPLETE)) return List.of();
        SetBook numbered = shelf.book();
        int pages = numbered.pages(ARMOR);
        List<Completion> results = new ArrayList<>();
        for (int page = 1; page <= (pages == 0 ? 3 : pages); page++) {
            int current = page;
            var entries = numbered.known(ARMOR).values().stream().filter(i -> i.page() == current).toList();
            String tip = entries.stream().limit(3).map(SetShelf::label).collect(Collectors.joining(", "));
            if (entries.size() > 3) tip += " +" + (entries.size() - 3);
            double boost = entries.stream().anyMatch(i -> i.state() == SetBook.State.EQUIPPED) ? 2
                    : entries.stream().anyMatch(i -> numbered.favourite(ARMOR, i.number())) ? 1 : 0;
            results.add(new Completion(Integer.toString(page), Optional.of(tip).filter(t -> !t.isEmpty()), boost, false));
        }
        return results;
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        var stored = WardrobeBook.load(tracker.label("wardrobe_pieces").orElse(""));
        stored.loadSeen(tracker.label("wardrobe_seen").orElse(""));
        if (profile == null) stored.merge(book);
        else {
            current = lastRead = null;
            closeHover();
        }
        book = stored;
        previous = null;
        profile = id;
        changed();
    }

    private void save() {
        if (profile == null) return;
        tracker.setLabel("wardrobe_pieces", book.save());
        tracker.setLabel("wardrobe_seen", book.saveSeen());
    }

    private void keep() {
        if (profile == null) kept.clear();
        else kept.set(KeptItems.of(book));
    }

    private void invalidate() {
        panel = null;
        buttons = null;
        controls.invalidate();
    }

    private void changed() {
        invalidate();
        save();
        keep();
        long count = book.known(ARMOR).stream().filter(WardrobeBook.StoredSet::usable).count();
        if (count == 0) sets.clear();
        else sets.set(count);
        book.equipped(ARMOR).filter(WardrobeBook.StoredSet::complete).map(s -> Math.round(s.total()))
                .filter(n -> n > 0).ifPresentOrElse(value::set, value::clear);
        match(false);
    }

    private void match(boolean wornChange) {
        var result = settings.get(WORN_CHECK)
                ? WardrobeMatch.find(book, ARMOR_KEYS.stream().map(values::get).toList())
                : new WardrobeMatch(Optional.empty(), false);
        if (result.mixed()) mixed.set(true);
        else mixed.clear();
        if (result.set().isEmpty()) {
            worn.clear();
            label.clear();
            return;
        }
        int number = result.set().get();
        String name = book.known(ARMOR).stream().filter(s -> s.number() == number).findFirst().orElseThrow().label();
        worn.set((long) number);
        if (name.isBlank()) label.clear();
        else label.set(name);
        Integer from = previous;
        previous = number;
        if (wornChange && from != null && from != number) {
            triggers.fire(Id.of("wardrobe.worn_changed"), Map.of("from", from.longValue(), "to", (long) number, "label", name));
        }
    }

    int reads() { return reads; }

    private void closeHover() {
        if (hoverRegistration != null) hoverRegistration.close();
        hoverRegistration = null;
    }

    private void read(Menu menu) {
        Kind next = menu == null ? null : SetShelf.kind(menu);
        if ((next != ARMOR && next != EQUIPMENT) || menu.items().isEmpty()) {
            current = null;
            closeHover();
            return;
        }
        if (menu.equals(current)) return;
        closeHover();
        hoverRegistration = panels.addHover(Id.of(ID), this::hover);
        current = menu;
        kind = next;
        book.seen(kind, SetBook.page(menu), clock.millis());
        if (menu.equals(lastRead)) {
            save();
            keep();
            return;
        }
        lastRead = menu;
        priced = null;
        reads++;
        book.read(kind, menu, new MenuContents(Optional.of(menu), List.of()), SetBook.page(menu), this::estimate);
        changed();
    }

    private OptionalDouble estimate(SkyblockItem item) {
        var price = prices.valuation() == Valuation.NPC ? prices.worth(item)
                : ItemValue.estimate(item, prices, ItemValue.counted(upgrades, settings.get(ItemValue.STARS)));
        return price.orElse(0) > 0 ? price : OptionalDouble.empty();
    }

    Element panel(MenuContents contents) {
        if (current == null || !current.equals(contents.menu().orElse(null))) return Element.EMPTY;
        if (!contents.items().equals(priced) && shows(current, contents)) {
            // MenuExtras may ask for hover before the first panel. Drop its unpriced cached card.
            closeHover();
            hoverRegistration = panels.addHover(Id.of(ID), this::hover);
            priced = contents.items();
            book.enrich(kind, current, contents, this::estimate);
            see();
            changed();
        }
        if (panel == null) {
            rows = new IdentityHashMap<>();
            boolean models = kind == ARMOR && settings.get(MODEL) && looks.available();
            strip = models ? Ui.choices(List.of("Page", "All"), settings.get(VIEW).equals("page") ? 0 : 1) : Element.EMPTY;
            panel = WardrobePanel.overview(book, kind, SetBook.page(current), shelf.book(), settings, rows, strip,
                    models && settings.get(VIEW).equals("page") ? this::worn : null);
        }
        return panel;
    }

    /**
     * Whether the full items are those of this menu. For a frame or two after a page turn they are already the
     * next page's, or none yet, and would wipe the prices and looks of this one.
     */
    private static boolean shows(Menu menu, MenuContents contents) {
        return menu.items().stream().flatMap(item -> item.skyblockId().stream()).filter(id -> !id.isBlank()).toList()
                .equals(contents.items().stream().map(SkyblockItem::id).toList());
    }

    /** Notes how the armor on this page looks. */
    private void see() {
        if (kind != ARMOR || !looks.available()) return;
        for (int col = 0; col < WardrobeBook.WIDTH; col++) {
            var set = book.column(kind, col);
            if (set == null) continue;
            List<WornPiece> worn = new ArrayList<>();
            for (var piece : set.pieces()) {
                int slot = col + WardrobeBook.WIDTH * worn.size();
                worn.add(piece.empty() ? WornPiece.NONE
                        : new WornPiece(piece.skyblockId(), looks.menuSlot(slot, piece.skyblockId())));
            }
            SEEN.of(values).put(set.number(), worn);
        }
    }

    /** The set to draw on the player's model, or empty for icons. A set not seen since the start is drawn from the item list. */
    private List<WornPiece> worn(WardrobeBook.StoredSet set) {
        if (kind != ARMOR || set == null || !settings.get(MODEL) || !looks.available()) return List.of();
        var seen = SEEN.of(values).get(set.number());
        var ids = set.pieces().stream().map(WardrobeBook.Piece::skyblockId).toList();
        return seen != null && seen.stream().map(WornPiece::itemId).toList().equals(ids) ? seen
                : ids.stream().map(id -> new WornPiece(id, Optional.empty())).toList();
    }

    private Optional<PanelPart> part(Element element) {
        if (strip != Element.EMPTY && element == strip) {
            return Optional.of(PanelPart.local(() -> settings.set(VIEW, settings.get(VIEW).equals("page") ? "all" : "page")));
        }
        var set = rows.get(element);
        if (set == null || !set.usable() || !settings.get(HOVER)) return Optional.empty();
        var part = PanelPart.card(shift -> card(set, shift));
        // Point at the set's own column, where a click puts it on.
        return Optional.of(IntStream.range(0, WardrobeBook.WIDTH).filter(col -> book.column(kind, col) == set).findFirst()
                .stream().mapToObj(col -> part.at(IntStream.rangeClosed(0, 4).mapToObj(row -> col + row * WardrobeBook.WIDTH)
                        .toList())).findFirst().orElse(part));
    }

    private Element card(WardrobeBook.StoredSet set, boolean shift) {
        return WardrobePanel.hover(set, book.equipped(kind), shift, settings, worn(set));
    }

    Element hover(Menu menu, MenuItem item, boolean shift) {
        if (!menu.equals(current) || item.slot() < 0 || item.slot() >= WardrobeBook.NAV) return Element.EMPTY;
        var set = book.column(kind, item.slot() % WardrobeBook.WIDTH);
        return card(set, shift);
    }

    @Override public String layout() { return "side"; }

    @Override
    public List<MenuButton> buttons(Optional<Menu> menu) {
        if (current == null || kind != ARMOR || !current.equals(menu.orElse(null))
                || !settings.get(PAGE_BUTTONS)) return List.of();
        if (buttons != null) return buttons;
        List<MenuButton> result = new ArrayList<>();
        int pages = SetBook.pages(current);
        for (int page = 1; page <= pages; page++) {
            int p = page;
            boolean favourite = book.known(ARMOR).stream().anyMatch(s -> s.page() == p && shelf.book().favourite(ARMOR, s.number()));
            boolean equipped = book.equipped(ARMOR).filter(s -> s.page() == p).isPresent();
            String text = "Page " + page + (equipped ? " · Worn" : favourite ? " · Favorite" : "");
            result.add(new MenuButton("wardrobe_" + page, text, "minecraft:leather_chestplate", "wd " + page,
                    page == SetBook.page(current) ? MenuButtons.State.CURRENT : MenuButtons.State.NORMAL, false));
        }
        buttons = List.copyOf(result);
        return buttons;
    }
}
