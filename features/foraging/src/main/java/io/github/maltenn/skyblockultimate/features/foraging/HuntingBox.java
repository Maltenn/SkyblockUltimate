package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.HuntingBoxStock;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "foraging.hunting_box")
public final class HuntingBox implements Feature {
    private static final String PREFIX = "foraging.hunting_box.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> REQUIRE_SHIFT = Setting.toggle(PREFIX + "require_shift", false).more().onlyIf(HOVER);
    public static final Setting<Boolean> SLOT_MARKS = Setting.toggle(PREFIX + "slot_marks", true);
    public static final Setting<Boolean> SLOT_TEXT = Setting.toggle(PREFIX + "slot_text", true);
    public static final Setting<String> SORT = Setting.choice(PREFIX + "sort", "surplus", "surplus", "value", "count", "name").onlyIf(PANEL);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 12).onlyIf(PANEL);
    public static final Setting<Boolean> ALERT_READY = Setting.toggle(PREFIX + "alert_ready", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).more().onlyIf(ALERT_READY);
    public static final Setting<Long> KEEP_EXTRA = Setting.wholeNumber(PREFIX + "keep_extra", 0, 0, 1000);
    public static final Setting<String> KEEP_NAMES = Setting.text(PREFIX + "keep_names", "");
    public static final Setting<Boolean> SELL_MAXED = Setting.toggle(PREFIX + "sell_maxed", true).more();
    public static final Setting<Boolean> INCLUDE_SENT = Setting.toggle(PREFIX + "include_sent", true).more();
    public static final Setting<String> PRICE_SOURCE = Setting.choice(PREFIX + "price_source",
            SellSource.AUTO, SellSource.AUTO, "insta_sell", "sell_order", "none");
    public static final Setting<Long> STALE_HOURS = Setting.wholeNumber(PREFIX + "stale_hours", 24, 1, 720);

    static final ValueKey<Long> VALUE = ValueKey.of("foraging.box_value", Long.class);
    static final ValueKey<Long> SHARDS = ValueKey.of("foraging.box_shards", Long.class);
    static final ValueKey<Long> KINDS = ValueKey.of("foraging.box_kinds", Long.class);
    static final ValueKey<Long> UNPRICED = ValueKey.of("foraging.box_unpriced", Long.class);
    static final ValueKey<Long> SURPLUS_VALUE = ValueKey.of("foraging.box_surplus_value", Long.class);
    static final ValueKey<Long> SURPLUS_SHARDS = ValueKey.of("foraging.box_surplus_shards", Long.class);
    static final ValueKey<Long> READY = ValueKey.of("foraging.box_ready", Long.class);
    static final ValueKey<Long> PAGES_UNREAD = ValueKey.of("foraging.box_pages_unread", Long.class);
    static final ValueKey<Long> READ_AGE_MINUTES = ValueKey.of("foraging.box_read_age_minutes", Long.class);
    static final ValueKey<Long> SENT_PENDING = ValueKey.of("foraging.box_sent_pending", Long.class);
    static final ValueKey<String> TOP_SELL = ValueKey.of("foraging.box_top_sell", String.class);
    private static final Id READ = Id.of("foraging.box_read");
    private static final Id LEVEL_READY = Id.of("foraging.box_level_ready");
    private static final Id FORGET = Id.of("foraging.box_forget");

    private final Map<ValueKey<Long>, ValuePublisher<Long>> numbers = new HashMap<>();
    private ValuePublisher<String> top;
    private ValuePublisher<BoxCard> card;
    private Settings settings;
    private Tracker tracker;
    private SkyblockState state;
    private Prices prices;
    private Triggers triggers;
    private Alerts alerts;
    private Scheduler scheduler;
    private OneVoice voice;
    private InstantSource clock;
    private Values values;
    private MenuPanels panels;
    private Id owner;
    private Subscription panel;
    private Subscription hover;
    private Subscription slots;
    private SlotOverlays overlays;
    private final Map<Integer, Optional<SlotDecoration>> marks = new HashMap<>();
    private final Set<String> notified = new HashSet<>();
    private String profile;
    private Set<String> saved = Set.of();
    private ValuePublisher<HuntingBoxStock> stock;
    private BoxBook book = new BoxBook();
    private Menu open;
    /** The menu opened before the profile was known, read once it is. */
    private Menu early;
    private BoxReading.Reading page;
    private final BoxReading reader = new BoxReading(TextPattern::compiled);
    /** What the values and the open views show, or null before the first publish. */
    private BoxBook.Totals shown;
    private BoxBook.Coverage shownCoverage;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(owner);
        state = context.service(SkyblockState.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        scheduler = context.scheduler();
        voice = OneVoice.of(context);
        clock = context.service(InstantSource.class);
        panels = context.service(MenuPanels.class);
        values = context.service(Values.class);
        for (var key : List.of(VALUE, SHARDS, KINDS, UNPRICED, SURPLUS_VALUE, SURPLUS_SHARDS, READY,
                PAGES_UNREAD, READ_AGE_MINUTES, SENT_PENDING)) {
            numbers.put(key, context.own(values.publish(key)));
        }
        top = context.own(values.publish(TOP_SELL));
        card = context.own(values.publish(BoxCard.KEY));
        stock = context.own(values.publish(HuntingBoxStock.STOCK));
        context.own(context.service(Hud.class).add(BoxCard.widget()));
        context.own(this::closePanels);
        overlays = context.service(SlotOverlays.class);
        for (Setting<?> setting : List.of(PRICE_SOURCE, PANEL, HOVER, REQUIRE_SHIFT, SLOT_MARKS, SLOT_TEXT,
                ROWS, SORT, KEEP_EXTRA, KEEP_NAMES, SELL_MAXED, INCLUDE_SENT, STALE_HOURS, Attributes.SOURCES)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> publish()));
        }
        settings.get(ALERT_READY);
        settings.get(SOUND);
        context.own(triggers.listen(FORGET, ignored -> forget()));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresentOrElse(this::load, this::reset)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::load);
        context.on(PricesUpdated.class, ignored -> publish());
        context.own(values.observe(Attributes.HUNTING, ignored -> publish()));
        context.own(context.service(ChatPatterns.class).on(owner, ShardLines.SENT,
                match -> ShardLines.read(ShardLines.Source.SENT, match).ifPresent(this::sent)));
        context.on(MenuChanged.class, event -> {
            // Equal menus compare every lore line: only worth it for the box itself.
            var next = event.menu().orElse(null);
            if (profile == null) early = next;
            if (profile == null || next == null || next.items().isEmpty() || !reader.reads(next)
                    || !event.menu().equals(event.previous())) menu(next);
        });
        state.menu().ifPresent(this::menu);
        context.scheduler().every(1200, () -> {
            if (profile != null) numbers.get(READ_AGE_MINUTES).set(book.coverage(clock.millis()).minutes());
        });
    }

    private void reset() {
        profile = null;
        shown = null;
        early = null;
        open = null;
        page = null;
        closePanels();
        book = new BoxBook();
        saved = Set.of();
        notified.clear();
        numbers.values().forEach(ValuePublisher::clear);
        stock.clear();
        top.clear();
        card.clear();
    }

    private void load(String id) {
        if (id.equals(profile)) return;
        var waiting = early;
        reset();
        profile = id;
        var keys = new HashSet<String>();
        book = BoxBook.decode(key -> {
            keys.add(key);
            return tracker.label(key);
        });
        saved = keys;
        publish();
        if (waiting != null) menu(waiting);
    }

    private void save() {
        var labels = book.encode();
        for (String key : saved) if (!labels.containsKey(key)) tracker.removeLabel(key);
        labels.forEach((key, text) -> {
            if (tracker.label(key).filter(text::equals).isEmpty()) tracker.setLabel(key, text);
        });
        saved = labels.keySet();
    }

    private void forget() {
        if (profile == null) return;
        saved.forEach(tracker::removeLabel);
        String id = profile;
        reset();
        load(id);
    }

    private void menu(Menu menu) {
        var reading = profile == null || menu == null || menu.items().isEmpty() ? Optional.<BoxReading.Reading>empty()
                : reader.read(menu);
        if (reading.isEmpty()) {
            closePanels();
            open = null;
            page = null;
            return;
        }
        // The server repaints the whole menu for one icon. Without news the views stay as they are.
        boolean same = open != null && reading.get().equals(page);
        open = menu;
        page = reading.get();
        long now = clock.millis();
        same &= !book.merge(page, now);
        save();
        var coverage = book.coverage(now);
        same &= shown != null && coverage.equals(shownCoverage);
        var total = same ? shown : publish();
        // The timer may have aged the last reading since.
        if (same) numbers.get(READ_AGE_MINUTES).set(coverage.minutes());
        triggers.fire(READ, Map.of("page", (long) page.page(), "pages", (long) page.pages(),
                "shards", total.shards(), "kinds", total.kinds(), "value", total.value(),
                "surplus_value", total.surplusValue(), "complete", coverage.complete()));
    }

    private void sent(ShardLines.Gain gain) {
        if (profile == null) return;
        String id = ShardIds.productId(gain.name());
        var crossed = book.sent(id, gain.name(), gain.count(), clock.millis());
        save();
        var total = publish();
        if (crossed.isEmpty() || !settings.get(INCLUDE_SENT)) return;
        var shard = crossed.get();
        var row = total.rows().stream().filter(r -> r.shard().id().equals(id)).findFirst().orElseThrow();
        if (!row.ready() || !notified.add(id + ":" + shard.level())) return;
        long amount = row.amount();
        if (settings.get(ALERT_READY)) {
            voice.unlessTold(scheduler, OneVoice.shardGoal(id), ShardGoals.TOLD_TICKS, () -> {
                alerts.line(shard.name() + " ready to level", 2);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            });
        }
        triggers.fire(LEVEL_READY, Map.of("name", shard.name(), "id", id, "owned", amount,
                "need", (long) shard.need().orElseThrow(), "level", (long) shard.level()));
    }

    private BoxBook.Totals publish() {
        String source = SellSource.of(settings, PRICE_SOURCE, prices);
        boolean include = settings.get(INCLUDE_SENT);
        var rules = new BoxBook.Rules(settings.get(KEEP_EXTRA), settings.get(KEEP_NAMES), settings.get(SELL_MAXED), include,
                values.get(Attributes.HUNTING).orElse(-1L));
        var total = book.totals(id -> SellSource.shard(prices, id, source), rules);
        if (profile == null) return total;
        var coverage = book.coverage(clock.millis());
        shown = total;
        shownCoverage = coverage;
        boolean npc = source.equals("npc");
        // Without a single NPC price there is nothing to sum: counts only, as with no prices.
        boolean pricing = npc ? total.rows().stream().anyMatch(row -> row.price().isPresent()) : !source.equals("none");
        numbers.get(SHARDS).set(total.shards());
        numbers.get(KINDS).set(total.kinds());
        numbers.get(READY).set(total.ready());
        numbers.get(SURPLUS_SHARDS).set(total.surplus());
        numbers.get(SENT_PENDING).set(total.pending());
        numbers.get(PAGES_UNREAD).set((long) coverage.unread());
        numbers.get(READ_AGE_MINUTES).set(coverage.minutes());
        if (pricing) {
            numbers.get(VALUE).set(total.value());
            numbers.get(UNPRICED).set(total.unpriced());
            numbers.get(SURPLUS_VALUE).set(total.surplusValue());
        } else {
            numbers.get(VALUE).clear();
            numbers.get(UNPRICED).clear();
            numbers.get(SURPLUS_VALUE).clear();
        }
        total.sorted("surplus").stream().filter(row -> !npc || row.price().isPresent()).findFirst()
                .ifPresentOrElse(row -> top.set(row.shard().name()), top::clear);
        var summary = BoxCard.summary(total, coverage, settings.get(STALE_HOURS), pricing);
        if (coverage.pages() > 0) {
            card.set(summary);
            stock.set(new HuntingBoxStock(book.stock()));
        } else {
            card.clear();
            stock.clear();
        }
        if (open != null) refresh(summary, total, coverage, pricing, include);
        return total;
    }

    private void closePanels() {
        if (panel != null) panel.close();
        if (hover != null) hover.close();
        if (slots != null) slots.close();
        panel = null;
        hover = null;
        slots = null;
        marks.clear();
    }

    /** A surplus is written once while the slot shows the same amount. */
    private record Surplus(long amount, boolean text, Optional<SlotDecoration> mark) {}

    private final Map<Integer, Surplus> surpluses = new HashMap<>();

    private Optional<SlotDecoration> mark(int slot, BoxBook.Row row, boolean text) {
        if (row.shard().locked() || row.surplus() <= 0) return BoxCard.mark(row, text);
        var known = surpluses.get(slot);
        if (known == null || known.amount != row.surplus() || known.text != text) {
            known = new Surplus(row.surplus(), text, BoxCard.mark(row, text));
            surpluses.put(slot, known);
        }
        return known.mark;
    }

    // Renew providers to invalidate the registry's cached draw lists even when the mouse hasn't moved.
    private void refresh(BoxCard summary, BoxBook.Totals total, BoxBook.Coverage coverage,
                         boolean pricing, boolean include) {
        closePanels();
        if (settings.get(PANEL)) {
            Element view = summary.panel(total, coverage, settings.get(SORT), settings.get(ROWS), pricing, include);
            panel = panels.add(owner, contents -> open.equals(contents.menu().orElse(null)) ? view : Element.EMPTY);
        }
        boolean text = settings.get(SLOT_TEXT);
        Map<Integer, BoxBook.Row> cards = new HashMap<>();
        var here = new HashSet<>(page.shards());
        for (var row : total.rows()) {
            if (!here.contains(row.shard())) continue;
            int slot = row.shard().slot();
            if (settings.get(HOVER)) cards.put(slot, row);
            if (settings.get(SLOT_MARKS)) marks.put(slot, mark(slot, row, text));
        }
        if (!marks.isEmpty()) {
            Map<Integer, Optional<SlotDecoration>> shown = Map.copyOf(marks);
            slots = overlays.addMenuSlots(owner, (item, menu) ->
                    menu.equals(open) ? shown.getOrDefault(item.slot(), Optional.empty()) : Optional.empty());
        }
        if (!cards.isEmpty()) {
            boolean requireShift = settings.get(REQUIRE_SHIFT);
            String island = settings.get(Attributes.SOURCES) ? values.get(SkyblockValues.ISLAND).orElse("") : null;
            var made = new HoverCards<>(cards, row -> BoxCard.hover(row, pricing, include, island));
            hover = panels.addHover(owner, (menu, item, shift) -> menu.equals(open) && (!requireShift || shift)
                    ? made.get(item.slot()) : Element.EMPTY);
        }
    }
}
