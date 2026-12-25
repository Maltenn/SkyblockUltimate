package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.StewPatterns;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/** Year of the Witch: what the stews not eaten yet still need, beside the Witches Stew menu. */
@RegisterFeature(id = "everyday.witch_stew", islands = {"hub"})
public final class WitchStew implements Feature {
    private static final String ID = "everyday.witch_stew";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> MARKS = Setting.toggle(ID + ".marks", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 8, 1, 30).onlyIf(PANEL);
    /** The sack feature's own setting: how long a sack reading counts as exact. */
    private static final Setting<Long> STALE_HOURS = Setting.wholeNumber("items.sack_contents.stale_hours", 24, 1, 720);

    /** All three only while the menu is open. MISSING counts ingredients and is absent while any amount is unknown. */
    public static final ValueKey<Long> EATEN = ValueKey.of("stew.eaten", Long.class);
    public static final ValueKey<Long> READY = ValueKey.of("stew.ready", Long.class);
    public static final ValueKey<Long> MISSING = ValueKey.of("stew.missing", Long.class);

    private static final SlotDecoration EATEN_MARK = new SlotDecoration(Optional.of("✔"), 0x55FF88, OptionalInt.of(0x3355FF88));
    private static final SlotDecoration READY_MARK = SlotDecoration.highlight(0x88FFD34D);
    /** Letters that fit in one line of a 120 pixel card. */
    private static final int LINE = 17;

    private Settings settings;
    private Values values;
    private Prices prices;
    private InstantSource clock;
    private MenuPanels panels;
    private ValuePublisher<Long> eaten;
    private ValuePublisher<Long> ready;
    private ValuePublisher<Long> missing;
    /** Null while it has not been read. */
    private Collection<SkyblockItem> inventory;
    private InventoryQuery slots;
    private Menu menu;
    private StewRead stews;
    private Element card = Element.EMPTY;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        slots = context.service(InventoryQuery.class);
        panels = context.service(MenuPanels.class);
        var game = context.service(SkyblockState.class);
        eaten = context.own(values.publish(EATEN));
        ready = context.own(values.publish(READY));
        missing = context.own(values.publish(MISSING));
        context.own(panels.add(context.featureId(), contents ->
                stews != null && settings.get(PANEL) && menu.equals(contents.menu().orElse(null)) ? card : Element.EMPTY));
        var overlays = context.service(SlotOverlays.class);
        context.own(settings.onChange(MARKS, ignored -> overlays.refreshMarks()));
        context.own(overlays.addMenuSlots(context.featureId(), (item, shown) -> {
            if (!shown.type().equals(StewPatterns.MENU) || !settings.get(MARKS)) return Optional.empty();
            return StewRead.status(item, game).map(status -> switch (status) {
                case EATEN -> EATEN_MARK;
                case READY -> READY_MARK;
                case OPEN -> null;
            });
        }));
        context.on(InventorySnapshot.class, event -> {
            inventory = event.slots().values();
            refresh();
        });
        context.scheduler().every(10, () -> {
            if (stews != null && look()) refresh();
        });
        context.on(PricesUpdated.class, event -> refresh());
        context.own(values.observe(SackStock.STOCK, ignored -> refresh()));
        for (var setting : List.of(PANEL, ROWS, STALE_HOURS)) context.own(settings.onChange(setting, ignored -> refresh()));
        context.on(MenuChanged.class, event -> read(event.menu().orElse(null), game));
        read(game.menu().orElse(null), game);
    }

    private void read(Menu next, SkyblockState game) {
        var read = next == null || !next.type().equals(StewPatterns.MENU) ? null : StewRead.read(next, game);
        // Before the contents arrive there is nothing to say.
        if (read != null && read.eaten() + read.open() == 0) read = null;
        if (read == null && stews == null) return;
        stews = read;
        menu = read == null ? null : next;
        if (read != null) {
            look();
            eaten.set((long) read.eaten());
            ready.set((long) read.ready());
            refresh();
            return;
        }
        card = Element.EMPTY;
        eaten.clear();
        ready.clear();
        missing.clear();
        panels.refresh();
    }

    /**
     * Snapshots wait until every menu is closed, so with this one open the slots are read themselves:
     * ingredients just given must not count for the next stew. No item at all means they are not loaded.
     */
    private boolean look() {
        var now = new ArrayList<SkyblockItem>();
        slots.contains(item -> {
            now.add(item);
            return false; // visit every slot once
        });
        if (now.isEmpty() || now.equals(inventory)) return false;
        inventory = now;
        return true;
    }

    private void refresh() {
        if (stews == null) return;
        var stock = StewStock.of(stews.needs(), inventory, values.get(SackStock.STOCK).orElse(null), prices,
                clock.millis(), settings.get(STALE_HOURS) * 3_600_000);
        if (stews.unread().isEmpty() && stock.stream().allMatch(
                s -> s.state() == StewStock.State.MISSING || s.state() == StewStock.State.COVERED)) {
            missing.set(stock.stream().filter(s -> s.state() == StewStock.State.MISSING).count());
        } else {
            missing.clear();
        }
        card = card(stews, stock, settings.get(ROWS).intValue());
        panels.refresh();
    }

    private static Element card(StewRead stews, List<StewStock> stock, int max) {
        if (stews.open() == 0) return Ui.card(Ui.line("All stews eaten"));
        var rows = new ArrayList<Element>();
        if (stews.ready() > 0) rows.add(Ui.row("Ready to give", Integer.toString(stews.ready()), Tone.SUCCESS));
        int left = max;
        boolean unknown = false;
        for (var item : stock) {
            unknown |= item.state() == StewStock.State.UNKNOWN;
            if (left-- > 0) add(rows, item);
        }
        for (String line : stews.unread()) if (left-- > 0) wrap(rows, line);
        if (left < 0) rows.add(Ui.hint("+" + -left + " more"));
        if (unknown) rows.add(Ui.hint("?: open your sacks"));
        return Ui.card(Ui.header("Stews eaten", Ui.value(stews.eaten() + "/" + (stews.eaten() + stews.open()))), rows);
    }

    private static void add(List<Element> rows, StewStock item) {
        String amount = item.amount();
        var tone = switch (item.state()) {
            case MISSING -> Tone.WARNING;
            case COVERED -> Tone.SUCCESS;
            case UNKNOWN, UNMATCHED -> Tone.NEUTRAL;
        };
        // Values are a pixel wider per letter than labels, and eight pixels part the two.
        if (item.name().length() * 6 + amount.length() * 7 <= 100) {
            rows.add(Ui.row(item.name(), amount, tone));
            return;
        }
        wrap(rows, item.name());
        rows.add(Ui.row("", amount, tone));
    }

    private static void wrap(List<Element> rows, String text) {
        while (text.length() > LINE) {
            int end = text.lastIndexOf(' ', LINE);
            if (end <= 0) end = LINE;
            rows.add(Ui.line(text.substring(0, end)));
            text = text.substring(end).stripLeading();
        }
        rows.add(Ui.line(text));
    }
}
