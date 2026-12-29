package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "foraging.fusion")
public final class Fusion implements Feature {
    private static final String PREFIX = "foraging.fusion.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> REQUIRE_SHIFT = Setting.toggle(PREFIX + "require_shift", false).more().onlyIf(HOVER);
    public static final Setting<Boolean> SLOT_TEXT = Setting.toggle(PREFIX + "slot_text", true);
    public static final Setting<Boolean> KNOWN = Setting.toggle(PREFIX + "known", true);
    public static final Setting<Boolean> LISTED = Setting.toggle(PREFIX + "listed", true).onlyIf(KNOWN);
    public static final Setting<Boolean> LOG = Setting.toggle(PREFIX + "log", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 12).onlyIf(PANEL);
    public static final Setting<String> PRICE_SOURCE = Setting.choice(PREFIX + "price_source", "insta_sell",
            "insta_sell", "sell_order", "none");

    static final ValueKey<String> OPEN = ValueKey.of("foraging.fusion_open", String.class);
    static final ValueKey<String> OUTPUT = ValueKey.of("foraging.fusion_output", String.class);
    static final ValueKey<Boolean> NEW = ValueKey.of("foraging.fusion_new", Boolean.class);
    static final ValueKey<Long> PROFIT = ValueKey.of("foraging.fusion_profit", Long.class);
    static final ValueKey<Long> REPEATS = ValueKey.of("foraging.fusion_repeats", Long.class);
    static final ValueKey<Boolean> READY_TO_LEVEL = ValueKey.of("foraging.fusion_ready_to_level", Boolean.class);
    static final ValueKey<Long> FUSIONS_SESSION = ValueKey.of("foraging.fusions_session", Long.class);
    static final ValueKey<Long> FUSIONS_TOTAL = ValueKey.of("foraging.fusions_total", Long.class);
    static final ValueKey<Long> SHARDS_SESSION = ValueKey.of("foraging.fusion_shards_session", Long.class);
    static final ValueKey<Long> PROFIT_SESSION = ValueKey.of("foraging.fusion_profit_session", Long.class);
    static final ValueKey<Long> UNPRICED_SESSION = ValueKey.of("foraging.fusion_unpriced_session", Long.class);
    static final ValueKey<Long> REPTILES_SESSION = ValueKey.of("foraging.fusion_reptiles_session", Long.class);
    static final ValueKey<Long> LEARNED = ValueKey.of("foraging.fusion_learned", Long.class);
    private final Map<ValueKey<Long>, ValuePublisher<Long>> numbers = new HashMap<>();
    private ValuePublisher<String> open, output;
    private ValuePublisher<Boolean> fresh, ready;
    private final List<Subscription> views = new ArrayList<>();
    private final FusionRead reader = new FusionRead(TextPattern::compiled);
    private Tracker tracker, boxTracker;
    private Id owner;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private Prices prices;
    private MenuPanels panels;
    private SlotOverlays overlays;
    private InstantSource clock;
    /** The session per profile. It goes on after a warp and starts again when the feature is turned off. */
    private static final AcrossWarps<Map<String, FusionBook.Log>> SESSIONS = new AcrossWarps<>(HashMap::new);
    private Map<String, FusionBook.Log> sessions;
    private String profile;
    private FusionBook book;
    private BoxBook box;
    private Map<String, BoxBook.Row> stored = Map.of();
    /** Age of the box in the open view. */
    private long shownMinutes;
    private Menu menu;
    /** The menu opened before the profile was known, read once it is. */
    private Menu early;
    private FusionRead.Kind kind;
    private List<FusionRead.Icon> icons = List.of();
    private FusionRead.Plan current, last;
    private long closedAt, confirmedAt, fusedAt;
    private String pending;
    /** The shard last made and its doubles in a row, while the player stays at the machine. */
    private String made;
    private long doubled;
    private long madeAt;
    private static final long VISIT_MS = 60_000;

    @Override
    public void activate(FeatureContext context) {
        BoxKeeper.SHARED.join(context);
        owner = context.featureId();
        tracker = context.service(Trackers.class).tracker(owner);
        boxTracker = context.service(Trackers.class).tracker(BoxKeeper.TRACKER);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        panels = context.service(MenuPanels.class);
        overlays = context.service(SlotOverlays.class);
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        open = context.own(values.publish(OPEN));
        output = context.own(values.publish(OUTPUT));
        fresh = context.own(values.publish(NEW));
        ready = context.own(values.publish(READY_TO_LEVEL));
        for (var key : List.of(PROFIT, REPEATS, FUSIONS_SESSION, FUSIONS_TOTAL, SHARDS_SESSION,
                PROFIT_SESSION, UNPRICED_SESSION, REPTILES_SESSION, LEARNED)) {
            numbers.put(key, context.own(values.publish(key)));
        }
        sessions = SESSIONS.of(values);
        var enabled = Setting.toggle(owner + ".enabled", true);
        context.own(() -> {
            closeViews();
            if (!settings.get(enabled)) sessions.clear();
        });
        for (Setting<?> setting : List.of(PANEL, HOVER, REQUIRE_SHIFT, SLOT_TEXT, KNOWN, LISTED, LOG, ROWS, PRICE_SOURCE,
                HuntingBox.STALE_HOURS)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> {
                if (!settings.get(LOG)) pending = null;
                publish();
            }));
        }
        context.own(triggers.listen(Id.of("foraging.box_read"), read -> {
            if (profile == null) return;
            loadBox();
            book.boxRead(id -> box.elsewhere(id, read.get("page")));
            save();
        }));
        context.own(triggers.listen(Id.of("foraging.fusion_reset"), ignored -> {
            if (profile == null) return;
            pending = null;
            book.reset();
            sessions.put(profile, book.session());
            publish();
        }));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::load, this::reset)));
        context.own(values.observe(Attributes.HUNTING, ignored -> publish()));
        context.own(values.observe(BazaarTax.PERCENT, ignored -> {
            if (menu != null) publish();
        }));
        // The box saves a shard sent to it without a page being read.
        context.own(values.observe(HuntingBox.SENT_PENDING, sent -> {
            if (profile == null || sent.isEmpty()) return;
            loadBox();
            if (menu != null) publish();
        }));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::load);
        context.on(PricesUpdated.class, ignored -> {
            if (menu != null) publish();
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, ShardLines.FUSION, match ->
                ShardLines.read(ShardLines.Source.FUSION, match).ifPresent(this::fused)));
        context.own(chat.on(owner, FusionPatterns.PURE, ignored -> reptile()));
        context.on(MenuChanged.class, event -> {
            var next = event.menu().orElse(null);
            if (profile == null) {
                early = next;
                return;
            }
            // Equal menus compare every lore line: only worth it for a menu of the machine.
            if (next == null || reader.kind(next.title()).isEmpty() || !event.menu().equals(event.previous())) read(next);
        });
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private void reset() {
        profile = null;
        early = null;
        menu = null;
        last = current = null;
        pending = null;
        made = null;
        doubled = 0;
        closedAt = Long.MIN_VALUE;
        closeViews();
        clearPreview();
        open.clear();
        numbers.values().forEach(ValuePublisher::clear);
    }

    private void load(String id) {
        if (id.equals(profile)) return;
        var waiting = early;
        reset();
        profile = id;
        book = FusionBook.decode(tracker::label);
        if (sessions.containsKey(id)) book.resume(sessions.get(id));
        else sessions.put(id, book.session());
        loadBox();
        publish();
        if (waiting != null) read(waiting);
    }

    private void loadBox() {
        box = BoxBook.decode(boxTracker::label, box);
        stored = FusionPlan.rows(box);
    }

    private void save() {
        book.encode().forEach(tracker::setLabel);
        publish();
    }

    private void read(Menu next) {
        if (profile == null || Objects.equals(menu, next)) return;
        var page = next == null ? Optional.<FusionRead.Page>empty() : reader.kind(next.title());
        var before = kind;
        kind = page.map(FusionRead.Page::kind).orElse(null);
        current = kind == FusionRead.Kind.CONFIRM ? reader.confirm(next).orElse(null) : null;
        var icons = kind == FusionRead.Kind.PICK || kind == FusionRead.Kind.BOX ? reader.shards(next) : List.<FusionRead.Icon>of();
        // The server repaints the whole menu for one icon. Without news the views stay as they are.
        if (menu != null && kind == before && !icons.isEmpty() && icons.equals(this.icons)
                && box.coverage(clock.millis()).minutes() == shownMinutes) {
            menu = next;
            return;
        }
        this.icons = icons;
        if (current == null && icons.isEmpty()) {
            if (menu != null) {
                closedAt = clock.millis();
                menu = null;
                closeViews();
                open.clear();
                clearPreview();
            }
            return;
        }
        if (current != null) {
            last = current;
            confirmedAt = clock.millis();
            if (book.learn(current)) book.encode().forEach(tracker::setLabel);
        } else clearPreview();
        menu = next;
        open.set(kind.name().toLowerCase(Locale.ROOT));
        publish();
        if (current != null && current.output().isPresent()) {
            var p = model().preview(current);
            var s = p.output().orElseThrow();
            triggers.fire(Id.of("foraging.fusion_read"), Map.of("output", s.icon().name(),
                    "new", s.fresh().orElse(false), "ready", s.ready().orElse(false),
                    "profit", p.value().profit().orElse(-1), "repeats", p.repeats().orElse(-1)));
        }
    }

    private boolean recent(long now) {
        return profile != null && settings.get(LOG) && (menu != null || closedAt >= now - 10000);
    }

    private void fused(ShardLines.Gain gain) {
        long now = clock.millis();
        if (!recent(now)) return;
        boolean known = last != null && confirmedAt <= now
                && last.output().filter(o -> o.name().equalsIgnoreCase(gain.name())).isPresent();
        var inputs = known ? last.inputs() : List.<FusionRead.Input>of();
        var value = model().value(inputs, Optional.of(gain.name()), gain.count());
        book.log(inputs, gain.name(), gain.count(), value);
        pending = gain.name();
        if (!gain.name().equalsIgnoreCase(made) || now - madeAt > VISIT_MS) doubled = 0;
        made = gain.name();
        madeAt = now;
        fusedAt = now;
        save();
        triggers.fire(Id.of("foraging.fusion_done"), Map.of("output", gain.name(), "count", (long) gain.count(),
                "inputs_known", known, "profit", value.profit().orElse(-1), "session", book.session().fusions));
    }

    private void reptile() {
        long now = clock.millis();
        if (pending == null || !recent(now) || now < fusedAt || now - fusedAt > 10000) return;
        String name = pending;
        pending = null;
        book.doubleDrop();
        doubled++;
        save();
        triggers.fire(Id.of("foraging.fusion_pure_reptile"), Map.of("output", name));
    }

    private FusionPlan model() {
        return new FusionPlan(book, box, stored, clock.millis(), settings.get(HuntingBox.STALE_HOURS),
                prices, settings.get(PRICE_SOURCE), values.get(Attributes.HUNTING).orElse(-1L), SaleFees.of(values),
                settings.get(LISTED) ? FusionList.BUNDLED : null);
    }

    private void closeViews() {
        views.forEach(Subscription::close);
        views.clear();
    }

    private void clearPreview() {
        output.clear();
        fresh.clear();
        ready.clear();
        numbers.get(PROFIT).clear();
        numbers.get(REPEATS).clear();
    }

    private void publish() {
        if (profile == null) return;
        var session = book.session();
        numbers.get(FUSIONS_SESSION).set(session.fusions);
        numbers.get(FUSIONS_TOTAL).set(book.total().fusions);
        numbers.get(SHARDS_SESSION).set(session.shards);
        numbers.get(UNPRICED_SESSION).set(session.unpriced);
        numbers.get(REPTILES_SESSION).set(session.reptiles);
        numbers.get(LEARNED).set(book.size());
        if (prices.valuation() == Valuation.NPC || settings.get(PRICE_SOURCE).equals("none")) {
            numbers.get(PROFIT_SESSION).clear();
        } else numbers.get(PROFIT_SESSION).set(session.made - session.used);
        if (menu == null) return;
        closeViews();
        shownMinutes = box.coverage(clock.millis()).minutes();
        var plan = model();
        Element view;
        if (current != null) {
            var p = plan.preview(current);
            p.output().ifPresentOrElse(s -> {
                output.set(s.icon().name());
                s.fresh().ifPresentOrElse(fresh::set, fresh::clear);
                s.ready().ifPresentOrElse(ready::set, ready::clear);
            }, () -> {
                output.clear();
                fresh.clear();
                ready.clear();
            });
            var profit = numbers.get(PROFIT);
            var repeats = numbers.get(REPEATS);
            p.value().profit().ifPresentOrElse(profit::set, profit::clear);
            p.repeats().ifPresentOrElse(repeats::set, repeats::clear);
            view = FusionCard.confirm(plan, p);
        } else {
            boolean first = kind == FusionRead.Kind.BOX;
            var rows = icons.stream().map(plan::ingredient).toList();
            boolean recent = made != null && clock.millis() - madeAt <= VISIT_MS;
            var latest = recent ? FusionCard.made(plan.stock(new FusionRead.Icon(-1, made, OptionalLong.empty()), false),
                    doubled) : List.<Element>of();
            var known = first && settings.get(KNOWN) ? plan.again(icons) : List.<FusionPlan.Preview>of();
            view = FusionCard.page(plan, latest, rows, known, first, settings.get(ROWS));
            decorate(plan, rows, known, first);
        }
        if (settings.get(PANEL) && view != Element.EMPTY) {
            views.add(panels.add(owner, contents -> contents.menu().filter(menu::equals).isPresent() ? view : Element.EMPTY));
        }
    }

    private void decorate(FusionPlan plan, List<FusionPlan.Ingredient> rows, List<FusionPlan.Preview> known, boolean first) {
        if (!known.isEmpty() && settings.get(HOVER)) uses(plan, rows, known);
        if (first && settings.get(SLOT_TEXT)) {
            var marks = new HashMap<Integer, SlotDecoration>();
            for (var i : rows) i.repeats().ifPresent(n -> marks.put(i.stock().icon().slot(),
                    SlotDecoration.text(n > 999 ? "999+" : Long.toString(n), n > 0 ? 0xFFFFFF : 0xAAAAAA)));
            views.add(overlays.addMenuSlots(owner, (item, shown) -> shown.equals(menu)
                    ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty()));
        } else if (!first && settings.get(HOVER)) {
            var stocks = new HashMap<Integer, FusionPlan.Stock>();
            for (var i : rows) stocks.put(i.stock().icon().slot(), i.stock());
            var cards = new HoverCards<>(stocks, stock -> FusionCard.hover(plan, stock));
            boolean shift = settings.get(REQUIRE_SHIFT);
            views.add(panels.addHover(owner, (shown, item, held) -> shown.equals(menu) && (!shift || held)
                    ? cards.get(item.slot()) : Element.EMPTY));
        }
    }

    /** Hovering a shard in the Fusion Box: which partner it goes with. */
    private void uses(FusionPlan plan, List<FusionPlan.Ingredient> rows, List<FusionPlan.Preview> known) {
        var cards = new HashMap<Integer, FusionPlan.Stock>();
        var fusions = new HashMap<String, List<FusionPlan.Preview>>();
        for (var preview : known) for (var input : preview.inputs()) {
            fusions.computeIfAbsent(input.stock().icon().id(), ignored -> new ArrayList<>()).add(preview);
        }
        for (var row : rows) {
            var stock = row.stock();
            if (fusions.containsKey(stock.icon().id())) cards.put(stock.icon().slot(), stock);
        }
        var made = new HoverCards<>(cards, s -> FusionCard.uses(plan, s.icon().name(), fusions.get(s.icon().id())));
        boolean shift = settings.get(REQUIRE_SHIFT);
        views.add(panels.addHover(owner, (shown, item, held) -> shown.equals(menu) && (!shift || held)
                ? made.get(item.slot()) : Element.EMPTY));
    }
}
