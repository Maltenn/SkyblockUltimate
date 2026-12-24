package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Marks the next tile to dig in the Fossil Excavator. Reads and marks only, every click is the player's. */
@RegisterFeature(id = "mining.fossil_solver", islands = {MiningTab.DWARVEN_MINES})
public final class FossilSolver implements Feature {
    private static final String PREFIX = "mining.fossil_solver.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> SHADE = Setting.toggle(PREFIX + "shade", false);
    public static final Setting<Boolean> TILE_CHANCE = Setting.toggle(PREFIX + "tile_chance", true);
    public static final Setting<Boolean> SCRAP_BUTTON = Setting.toggle(PREFIX + "scrap_button", true);
    public static final Setting<Long> SCRAP_AMOUNT = Setting.wholeNumber(PREFIX + "scrap_amount", 16, 1, 2048);
    private static final String SCRAP = "SUSPICIOUS_SCRAP";
    /** Both wait while the card does not show the charges, which only the tooltip tells then. */
    public static final Setting<Boolean> HIDE_DIRT = Setting.toggle(PREFIX + "hide_dirt", false);
    public static final Setting<Boolean> HIDE_TILES = Setting.toggle(PREFIX + "hide_tiles", false);

    static final ValueKey<Long> SLOT = ValueKey.of("mining.fossil_solver_slot", Long.class);
    static final ValueKey<Long> CHANCE = ValueKey.of("mining.fossil_solver_chance", Long.class);
    static final ValueKey<Long> FINISH = ValueKey.of("mining.fossil_solver_finish", Long.class);
    static final ValueKey<Long> PLACES = ValueKey.of("mining.fossil_solver_places", Long.class);
    static final ValueKey<Long> NEEDED = ValueKey.of("mining.fossil_solver_needed", Long.class);
    static final ValueKey<String> FOSSIL = ValueKey.of("mining.fossil_solver_fossil", String.class);
    static final Id FOUND = Id.of("mining.fossil_solver_found");
    static final Id LOST = Id.of("mining.fossil_solver_lost");

    static final SlotDecoration BEST = SlotDecoration.highlight(0xD02F7BFF);
    static final SlotDecoration CERTAIN = SlotDecoration.highlight(0xA03ADF86);
    static final SlotDecoration GOOD = SlotDecoration.highlight(0x482F7BFF);

    private final FossilPlan solver = new FossilPlan();
    private final List<Subscription> shown = new ArrayList<>();
    private FeatureContext context;
    private Settings settings;
    private Prices prices;
    private Triggers triggers;
    private Values values;
    private MenuButtons buttons;
    /** Scrap in the inventory, or -1 before the first reading. */
    private long scrap = -1;
    private ValuePublisher<Long> slot;
    private ValuePublisher<Long> chance;
    private ValuePublisher<Long> finish;
    private ValuePublisher<Long> places;
    private ValuePublisher<Long> needed;
    private ValuePublisher<String> fossil;
    private Menu menu;
    private FossilBoard board;
    private FossilPlan.Plan plan;
    private int kinds = solver.allKinds();
    /** Whether this dig was seen while several fossils were possible, and while it could still be finished. */
    private boolean open, winnable;
    /** What the tooltip filter hides in {@link #menu}. Worked out in {@link #show}, read every frame. */
    private boolean hideDirt, hideTiles;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        buttons = context.service(MenuButtons.class);
        context.own(buttons.add(context.featureId(), new MenuButtons.Provider() {
            @Override public List<MenuButton> buttons(Optional<Menu> menu) { return scrapButton(menu); }
            @Override public String layout() { return "side"; }
        }));
        context.own(settings.onChange(SCRAP_BUTTON, ignored -> buttons.invalidate()));
        context.own(settings.onChange(SCRAP_AMOUNT, ignored -> buttons.invalidate()));
        context.on(InventorySnapshot.class, this::inventory);
        slot = context.own(values.publish(SLOT));
        chance = context.own(values.publish(CHANCE));
        finish = context.own(values.publish(FINISH));
        places = context.own(values.publish(PLACES));
        needed = context.own(values.publish(NEEDED));
        fossil = context.own(values.publish(FOSSIL));
        settings.get(PANEL);
        settings.get(SHADE);
        settings.get(HIDE_DIRT);
        settings.get(HIDE_TILES);
        context.own((Subscription) this::clear);
        context.own(settings.onChange(PANEL, ignored -> show()));
        context.own(settings.onChange(SHADE, ignored -> show()));
        context.own(settings.onChange(HIDE_DIRT, ignored -> show()));
        context.own(settings.onChange(HIDE_TILES, ignored -> show()));
        context.own(context.service(Tooltips.class).hideMenu(context.featureId(), this::hidesTooltip));
        settings.get(TILE_CHANCE);
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), this::tileChance));
        context.on(MenuChanged.class, event -> read(event.menu().orElse(null)));
        read(context.service(SkyblockState.class).menu().orElse(null));
    }

    private void read(Menu now) {
        var next = now == null ? null : FossilBoard.read(now).filter(b -> !b.over()).orElse(null);
        if (next == null) {
            if (board != null) clear();
            return;
        }
        menu = now;
        if (!next.equals(board)) {
            int left = solver.narrow(next, kinds);
            int marked = plan == null ? -1 : plan.best();
            plan = solver.solve(next, left, marked);
            if (plan.state() == FossilPlan.State.DONE) {
                clear();
                return;
            }
            kinds = left == 0 ? solver.allKinds() : left;
            board = next;
            announce();
        }
        show();
    }

    private void inventory(InventorySnapshot snapshot) {
        long now = 0;
        for (int slot = 0; slot < 36; slot++) {
            var item = snapshot.slots().get(slot);
            if (item != null && item.id().equals(SCRAP)) now += item.count();
        }
        if (now == scrap) return;
        scrap = now;
        buttons.invalidate();
    }

    /** Only where scrap is missing: the excavator is open, no dig runs and the inventory has none. */
    private List<MenuButton> scrapButton(Optional<Menu> open) {
        if (scrap != 0 || board != null || !settings.get(SCRAP_BUTTON)
                || open.filter(m -> FossilPatterns.MENU.compiled().matcher(m.title().strip()).matches()).isEmpty()) {
            return List.of();
        }
        long wanted = settings.get(SCRAP_AMOUNT);
        var stock = values.get(SackStock.STOCK).flatMap(sacks -> sacks.forItem(SCRAP)).map(SackStock.Entry::amount);
        if (stock.filter(n -> n == 0).isPresent()) {
            return CorpseLedger.npcOnly(prices) ? List.of() : List.of(new MenuButton("fossil_scrap", "Scrap at the Bazaar",
                    SCRAP, "bz Suspicious Scrap", MenuButtons.State.NORMAL, false));
        }
        long take = Math.min(wanted, stock.orElse(wanted));
        return List.of(new MenuButton("fossil_scrap", "Take " + take + " scrap", SCRAP, "gfs " + SCRAP + " " + take,
                MenuButtons.State.NORMAL, false));
    }

    private List<Tooltips.MenuLine> tileChance(Menu at, MenuItem item) {
        if (at != menu || board == null || plan.state() != FossilPlan.State.DIG || item.slot() >= FossilShapes.TILES
                || !settings.get(TILE_CHANCE)) return List.of();
        if (((board.found() | board.empty()) >> item.slot() & 1) != 0) return List.of();
        double chance = solver.chanceAt(item.slot());
        String text = chance == 0 ? "No fossil here" : percent(chance) + " fossil";
        int colour = chance == 0 ? TooltipLine.GRAY : item.slot() == plan.best() ? TooltipLine.GREEN : TooltipLine.AQUA;
        return List.of(new Tooltips.MenuLine(-1, new TooltipLine(text, colour)));
    }

    private boolean hidesTooltip(Menu at, int slot, String path) {
        if (at != menu || slot >= FossilShapes.TILES) return false;
        return hideTiles ? path.endsWith("_stained_glass_pane")
                : hideDirt && path.equals("brown_stained_glass_pane");
    }

    private void announce() {
        boolean several = plan.fossils().size() > 1;
        if (open && plan.fossils().size() == 1) {
            triggers.fire(FOUND, Map.of("fossil", plan.fossils().getFirst().name(), "charges", (long) board.charges()));
        }
        open = several;
        if (winnable && plan.state() == FossilPlan.State.LOST) {
            triggers.fire(LOST, Map.of("charges", (long) board.charges(), "needed", (long) plan.needed()));
        }
        winnable = plan.state() == FossilPlan.State.DIG;
    }

    private void show() {
        hide();
        if (board == null) return;
        boolean dig = plan.state() == FossilPlan.State.DIG;
        set(slot, dig ? plan.best() : -1);
        set(chance, dig ? Math.round(plan.chance() * 100) : -1);
        set(finish, plan.state() == FossilPlan.State.UNKNOWN || plan.finish() < 0 ? -1 : Math.round(plan.finish() * 100));
        set(places, plan.places() == 0 ? -1 : plan.places());
        set(needed, plan.places() == 0 ? -1 : plan.needed());
        if (plan.fossils().size() == 1) fossil.set(plan.fossils().getFirst().name());
        else fossil.clear();
        if (dig) {
            var marks = marks(plan, settings.get(SHADE));
            var source = menu;
            shown.add(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, at) ->
                    at == source && item.slot() < marks.length ? Optional.ofNullable(marks[item.slot()]) : Optional.empty()));
        }
        if (settings.get(PANEL)) {
            var now = plan;
            int charges = board.charges();
            boolean told = plan.state() != FossilPlan.State.UNKNOWN;
            hideTiles = told && settings.get(HIDE_TILES);
            hideDirt = told && settings.get(HIDE_DIRT);
            String progress = hideTiles || hideDirt ? progress(board) : "";
            shown.add(context.service(MenuPanels.class).add(context.featureId(),
                    ignored -> panel(now, charges, progress, prices)));
        }
    }

    private static void set(ValuePublisher<Long> value, long now) {
        if (now < 0) value.clear();
        else value.set(now);
    }

    private void hide() {
        shown.forEach(Subscription::close);
        shown.clear();
        hideDirt = hideTiles = false;
    }

    /** {@code open} and {@code winnable} stay, since the server may reopen the menu between two digs. */
    private void clear() {
        hide();
        menu = null;
        board = null;
        plan = null;
        kinds = solver.allKinds();
        for (var value : List.of(slot, chance, finish, places, needed)) value.clear();
        fossil.clear();
    }

    static SlotDecoration[] marks(FossilPlan.Plan plan, boolean shade) {
        var marks = new SlotDecoration[FossilShapes.TILES];
        for (int i = 0; i < marks.length; i++) {
            if (i == plan.best()) marks[i] = BEST;
            else if ((plan.certain() >> i & 1) != 0) marks[i] = CERTAIN;
            else if (shade && (plan.good() >> i & 1) != 0) marks[i] = GOOD;
        }
        return marks;
    }

    /** As the tooltip writes it, or empty before the first fossil tile. */
    private static String progress(FossilBoard board) {
        if (board.percent() <= 0) return "";
        return BigDecimal.valueOf(board.percent()).stripTrailingZeros().toPlainString() + "%";
    }

    static Element panel(FossilPlan.Plan plan, int charges, String progress, Prices prices) {
        if (plan.state() == FossilPlan.State.UNKNOWN) return Ui.card("Fossil", Ui.hint("No known fossil fits"));
        var rows = new ArrayList<Element>();
        for (var odds : plan.fossils().subList(0, Math.min(3, plan.fossils().size()))) {
            var spans = new ArrayList<Span>();
            boolean known = plan.fossils().size() == 1;
            if (!known) spans.add(Span.of(percent(odds.chance()), Tone.ACCENT.text()));
            double price = CorpseLedger.priceId(prices, odds.name() + " Fossil")
                    .map(id -> CorpseLedger.price(prices, id)).orElse(0.0);
            if (price > 0) spans.add(Span.of((known ? "" : " ") + compact(Math.round(price)), ThemeTokens.HUD_LABEL));
            rows.add(Ui.row(odds.name(), spans.toArray(Span[]::new)));
        }
        if (plan.fossils().size() > 3) rows.add(Ui.hint("+" + (plan.fossils().size() - 3) + " more"));
        boolean lost = plan.state() == FossilPlan.State.LOST;
        rows.add(Ui.row("Charges", Span.of(Integer.toString(charges), (lost ? Tone.DANGER : Tone.NEUTRAL).text()),
                Span.of(" need " + plan.needed(), ThemeTokens.HUD_LABEL)));
        if (!progress.isEmpty()) rows.add(Ui.row("Progress", progress));
        if (lost) rows.add(Ui.row("Finish", "Not possible", Tone.DANGER));
        else if (plan.finish() >= 0) rows.add(Ui.row("Finish", percent(plan.finish())));
        return Ui.card(Ui.header("Fossil"), rows);
    }

    /** Never claims certainty or hopelessness by rounding. */
    static String percent(double chance) {
        if (chance >= 1 - 1e-9) return "100%";
        return Math.clamp(Math.round(chance * 100), 1, 99) + "%";
    }
}
