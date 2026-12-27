package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.CommandCompletions;
import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.command.CompletionQuery;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

/** Shows and says what is in the sacks. {@link SackCounts} counts it, also for others while this is off. */
@RegisterFeature(id = "items.sack_contents")
public final class SackContents implements Feature, SackCounts.Listener {
    private static final String ID = "items.sack_contents";
    public static final Setting<String> PRICE = Setting.choice(ID + ".price", "market", "market", "insta_sell", "sell_order", "npc");
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 5, 1, 12);
    public static final Setting<String> SORT = Setting.choice(ID + ".sort", "value", "value", "amount", "fill", "name").more();
    public static final Setting<String> FILTER = Setting.text(ID + ".filter", "");
    public static final Setting<Long> NEAR_FULL_PERCENT = Setting.wholeNumber(ID + ".near_full_percent", 90, 50, 100);
    public static final Setting<Long> STALE_HOURS = Setting.wholeNumber(ID + ".stale_hours", 24, 1, 720);
    public static final Setting<Boolean> HOVER = Setting.toggle(ID + ".hover", true);
    public static final Setting<Boolean> REQUIRE_SHIFT = Setting.toggle(ID + ".require_shift", false).more().onlyIf(HOVER);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Boolean> GFS = Setting.toggle(ID + ".gfs", true);
    public static final Setting<Boolean> FULL_ALERT = Setting.toggle(ID + ".full_alert", true);
    public static final Setting<Boolean> FULL_SOUND = Setting.toggle(ID + ".full_sound", false).onlyIf(FULL_ALERT);

    static final ValueKey<Double> VALUE = ValueKey.of("items.sacks_value", Double.class);
    static final ValueKey<Long> ITEMS = ValueKey.of("items.sacks_items", Long.class);
    static final ValueKey<Long> KINDS = ValueKey.of("items.sacks_kinds", Long.class);
    static final ValueKey<Long> UNPRICED = ValueKey.of("items.sacks_unpriced", Long.class);
    static final ValueKey<Long> FULL = ValueKey.of("items.sacks_full", Long.class);
    static final ValueKey<Long> NEAR_FULL = ValueKey.of("items.sacks_near_full", Long.class);
    static final ValueKey<Long> KNOWN = ValueKey.of("items.sacks_known", Long.class);
    static final ValueKey<Double> OLDEST = ValueKey.of("items.sacks_oldest_hours", Double.class);
    static final ValueKey<Long> UNACCOUNTED = ValueKey.of("items.sacks_unaccounted", Long.class);
    static final ValueKey<String> TOP = ValueKey.of("items.sacks_top", String.class);
    static final ValueKey<Double> FILTERED = ValueKey.of("items.sacks_filtered_value", Double.class);

    private static final Id READ = Id.of("items.sack_read");
    private static final Id FILLED = Id.of("items.sack_full");
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private MenuPanels panels;
    private Prices prices;
    private Id owner;
    private Subscription hover;
    private Subscription panel;
    private String profile;
    private SackBook book = new SackBook();
    private Map<String, Long> alerted = new HashMap<>();
    private final Map<String, List<TooltipLine>> tips = new HashMap<>();
    private List<Completion> candidates = List.of();
    private Menu hub;
    private boolean inside;
    private final Map<Integer, String> icons = new HashMap<>();
    private Map<String, Double> stacks = Map.of();
    private List<SackBook.Group> groups = List.of();
    private SackBook.Totals total;
    private List<SackBook.Entry> sorted = List.of();

    private ValuePublisher<Double> value;
    private ValuePublisher<Long> items;
    private ValuePublisher<Long> kinds;
    private ValuePublisher<Long> unpriced;
    private ValuePublisher<Long> full;
    private ValuePublisher<Long> nearFull;
    private ValuePublisher<Long> known;
    private ValuePublisher<Double> oldest;
    private ValuePublisher<Long> unaccounted;
    private ValuePublisher<String> top;
    private ValuePublisher<Double> filtered;
    private ValuePublisher<SackCard> card;

    /** Alerts of this session of the profile, across warps. */
    private static final class Kept {
        private final Map<String, Long> alerted = new HashMap<>();
    }
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Values values;

    public SackContents() {}

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        panels = context.service(MenuPanels.class);
        prices = context.service(Prices.class);
        values = context.service(Values.class);
        value = context.own(values.publish(VALUE));
        items = context.own(values.publish(ITEMS));
        kinds = context.own(values.publish(KINDS));
        unpriced = context.own(values.publish(UNPRICED));
        full = context.own(values.publish(FULL));
        nearFull = context.own(values.publish(NEAR_FULL));
        known = context.own(values.publish(KNOWN));
        oldest = context.own(values.publish(OLDEST));
        unaccounted = context.own(values.publish(UNACCOUNTED));
        top = context.own(values.publish(TOP));
        filtered = context.own(values.publish(FILTERED));
        card = context.own(values.publish(SackCard.KEY));
        context.own(context.service(Hud.class).add(SackCard.widget()));
        context.own(this::closePanels);
        context.own(context.service(Tooltips.class).add(owner, item ->
                inside || !settings.get(TOOLTIP) ? List.of() : tips.getOrDefault(item.id(), List.of())));
        context.own(triggers.listen(SackCounts.FORGET, ignored -> alerted.clear()));
        context.on(PricesUpdated.class, event -> publish());
        for (Setting<?> setting : List.of(PRICE, ROWS, SORT, FILTER, NEAR_FULL_PERCENT)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> publish()));
        }
        for (Setting<?> setting : List.of(STALE_HOURS, HOVER, REQUIRE_SHIFT, PANEL)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> refreshPanels()));
        }
        for (var setting : List.of(TOOLTIP, GFS, FULL_ALERT, FULL_SOUND)) settings.get(setting);
        context.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        context.service(SkyblockState.class).menu().ifPresent(this::menu);
        SackCounts.CONTENTS.open(context, this);
        SackCounts.READING.join(context);
        // Already counting for Pinned sacks: start from there.
        if (profile == null) SackCounts.READING.running(values).filter(c -> c.profile() != null).ifPresent(this::changed);
        CommandCompletions commands;
        try {
            commands = context.service(CommandCompletions.class);
        } catch (IllegalStateException missing) {
            return;
        }
        context.own(commands.register("gfs", this::complete));
    }

    @Override
    public void reset() {
        profile = null;
        alerted = new HashMap<>();
        book = new SackBook();
        tips.clear();
        candidates = List.of();
        sorted = List.of();
        groups = List.of();
        stacks = Map.of();
        for (var publisher : List.of(value, items, kinds, unpriced, full, nearFull, known, oldest,
                unaccounted, top, filtered, card)) publisher.clear();
        closePanels();
    }

    @Override
    public void changed(SackCounts counts) {
        if (!counts.profile().equals(profile)) {
            profile = counts.profile();
            alerted = KEPT.of(values, profile).alerted;
        }
        book = counts.book();
        tips.clear();
        var index = book.index();
        candidates = book.entries("", "amount", Map.of()).stream().map(e -> {
            if (e.amount() > 0 && e.id().isPresent()) tips.put(e.key(), List.of(SackCard.tooltip(book, e)));
            return SackCard.completion(book, e, index.get(e.slug()).name());
        }).toList();
        publish();
    }

    private List<Completion> complete(CompletionQuery query) {
        if (!settings.get(GFS)) return List.of();
        if (query.argIndex() == 0) return candidates;
        if (query.argIndex() != 1 || query.previousArgs().isEmpty()) return List.of();
        return book.findName(query.previousArgs().getFirst()).filter(e -> e.amount() > 0)
                .map(e -> List.of(new Completion(Long.toString(e.amount()), Optional.of("All stored"), 2, false)))
                .orElse(List.of());
    }

    private String sourceLabel() {
        String mode = settings.get(PRICE);
        return mode.equals("npc") || (mode.equals("market") && prices.valuation() == Valuation.NPC) ? " NPC" : "";
    }

    private OptionalDouble price(String id) {
        return switch (settings.get(PRICE)) {
            case "insta_sell" -> prices.bazaarSell(id);
            case "sell_order" -> prices.bazaarBuy(id);
            case "npc" -> prices.npcSell(id);
            default -> prices.worthOf(id);
        };
    }

    private void publish() {
        if (profile == null) return;
        long near = settings.get(NEAR_FULL_PERCENT);
        stacks = book.prices(this::price);
        groups = book.sacks(stacks, near, clock.millis());
        total = book.totals(stacks, near);
        sorted = book.entries("", settings.get(SORT), stacks);
        refreshPanels();
        if (groups.isEmpty() && book.unaccounted == 0) return;
        var read = groups.stream().filter(g -> g.sack().read()).toList();
        long age = read.stream().mapToLong(SackBook.Group::ageMillis).max().orElse(0);
        if (total.unpriced() > 0 && total.value() == 0) value.clear();
        else value.set(total.value());
        items.set(total.count());
        kinds.set(total.kinds());
        unpriced.set(total.unpriced());
        full.set(total.full());
        nearFull.set(total.nearFull());
        known.set((long) read.size());
        oldest.set(Math.round(age / 360000.0) / 10.0);
        unaccounted.set(book.unaccounted);
        top.set(book.entries("", "value", stacks).stream().filter(e -> e.amount() > 0)
                .map(SackBook.Entry::name).findFirst().orElse(""));
        var query = new SackFilter(settings.get(FILTER));
        var matches = sorted.stream().filter(e -> e.amount() > 0)
                .filter(e -> query.matches(e, stacks.getOrDefault(e.key(), Double.NaN))).toList();
        filtered.set(matches.stream().mapToDouble(e -> stacks.getOrDefault(e.key(), 0.0)).sum());
        card.set(SackCard.hud(total, SackCard.rows(book, matches, stacks, settings.get(ROWS)), age, read.size(), sourceLabel()));
    }

    private static final TitleMatch HUB_TITLE = new TitleMatch(SackContentPatterns.HUB);
    private static final TitleMatch SACK_TITLE = new TitleMatch(SackContentPatterns.SACK);

    private void menu(Menu menu) {
        icons.clear();
        hub = menu != null && HUB_TITLE.test(menu.title()) ? menu : null;
        inside = menu != null && SACK_TITLE.test(menu.title());
        if (hub != null) {
            for (var icon : hub.items()) {
                if (!icon.itemId().endsWith("_pane") && SackContentPatterns.SACK.compiled().matcher(icon.name()).matches())
                    icons.put(icon.slot(), icon.name());
            }
        }
        refreshPanels();
    }

    @Override
    public void read(SackReading.Reading reading) {
        var t = group(reading.slug()).totals();
        triggers.fire(READ, Map.of("sack", reading.sack(), "items", t.kinds(),
                "value", Math.round(t.value()), "full", t.full()));
    }

    private SackBook.Group group(String slug) {
        return groups.stream().filter(g -> g.slug().equals(slug)).findFirst().orElse(null);
    }

    private void closePanels() {
        if (hover != null) hover.close();
        if (panel != null) panel.close();
        hover = null;
        panel = null;
    }

    private void refreshPanels() {
        closePanels();
        if (hub == null || profile == null) return;
        if (settings.get(PANEL)) {
            var unread = icons.values().stream().filter(name -> {
                var g = group(book.slugFor(name));
                return g == null || !g.sack().read();
            }).distinct().sorted().toList();
            Element overview = SackCard.panel(total, groups, unread, book.unaccounted, sourceLabel());
            panel = panels.add(owner, contents -> contents.menu().filter(hub::equals).isPresent()
                    ? overview : Element.EMPTY);
        }
        if (settings.get(HOVER)) hover = panels.addHover(owner, (menu, icon, shift) -> {
            if (!menu.equals(hub) || (!shift && settings.get(REQUIRE_SHIFT))) return Element.EMPTY;
            String name = icons.get(icon.slot());
            if (name == null || !name.equals(icon.name())) return Element.EMPTY;
            String slug = book.slugFor(name);
            var entries = sorted.stream().filter(e -> e.slug().equals(slug)).toList();
            var rows = SackCard.rows(book, entries, stacks, settings.get(ROWS));
            var g = group(slug);
            if (g != null) g = new SackBook.Group(slug, g.sack(), g.totals(), book.ageMillis(slug, clock.millis()));
            return SackCard.hover(name, g, rows, entries.size() - rows.size(), entries.stream().anyMatch(book::inDoubt),
                    settings.get(NEAR_FULL_PERCENT), settings.get(STALE_HOURS), sourceLabel());
        });
    }

    @Override
    public void filled(Set<String> keys, long now) {
        List<SackBook.Entry> news = new ArrayList<>();
        for (String key : keys) book.find(key).filter(SackBook::full).filter(e -> filled(e, now)).ifPresent(news::add);
        if (news.isEmpty()) return;
        // One message can fill several sacks, and there is one line above the action bar.
        alerts.line(news.size() == 1 ? news.getFirst().name() + " sack full · " + SackCard.number(news.getFirst().amount())
                : news.stream().limit(3).map(SackBook.Entry::name).collect(Collectors.joining(", "))
                        + (news.size() > 3 ? " +" + (news.size() - 3) + " more" : "") + " sacks full", 3);
        if (settings.get(FULL_SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    /** True when the player should hear about it. */
    private boolean filled(SackBook.Entry e, long now) {
        triggers.fire(FILLED, Map.of("item", e.name(), "item_id", e.id().orElse(""),
                "sack", group(e.slug()).sack().name(), "amount", e.amount(), "capacity", e.capacity().orElseThrow()));
        if (!settings.get(FULL_ALERT) || now - alerted.getOrDefault(e.key(), -600000L) < 600000) return false;
        alerted.put(e.key(), now);
        return true;
    }
}
