package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import io.github.maltenn.skyblockultimate.features.fishing.AreaCatalog.Area;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** The pin selects a view only. Counters and rules always follow the actual fishing location. */
@RegisterFeature(id = "fishing.areas")
public final class FishingAreas implements Feature {
    private static final String PREFIX = "fishing.areas.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> SHOW = Setting.choice(PREFIX + "show", "auto",
            Stream.concat(Stream.of("auto"), AreaCatalog.ALL.stream().map(Area::key)).toArray(String[]::new));
    public static final Setting<Long> HOTSPOT_MINUTES = Setting.wholeNumber(PREFIX + "hotspot_minutes", 2, 1, 10);
    public static final Setting<Boolean> DROPS = Setting.toggle(PREFIX + "drops", true);
    public static final Setting<Boolean> COINS = Setting.toggle(PREFIX + "coins", true);
    public static final Setting<Long> WARN_FACTOR = Setting.wholeNumber(PREFIX + "warn_factor", 200, 100, 1000);
    public static final Setting<Boolean> DRY_ALERT = Setting.toggle(PREFIX + "dry_alert", false);

    public static final ValueKey<String> AREA = ValueKey.of("fishing.area", String.class);
    public static final ValueKey<String> NAME = ValueKey.of("fishing.area_name", String.class);
    public static final ValueKey<Long> CATCHES = ValueKey.of("fishing.area_catches", Long.class);
    public static final ValueKey<Long> CATCH_RATE = ValueKey.of("fishing.area_catches_per_hour", Long.class);
    public static final ValueKey<Long> EARNED = ValueKey.of("fishing.area_coins", Long.class);
    public static final ValueKey<Long> COIN_RATE = ValueKey.of("fishing.area_coins_per_hour", Long.class);
    public static final ValueKey<String> SINCE = ValueKey.of("fishing.area_since", String.class);
    public static final ValueKey<Long> SINCE_TOP = ValueKey.of("fishing.area_since_top", Long.class);
    public static final ValueKey<String> LAST = ValueKey.of("fishing.area_last_rare", String.class);

    // One immutable snapshot lets the HUD invalidate on settings and pinned-area changes too.
    private record Card(String name, long catches, long rate, Long coins, long coinRate, boolean partial, AreaBook.Rows rows) {}
    private static final ValueKey<Card> CARD = ValueKey.of("fishing.area_card", Card.class);
    private final Map<Area, AreaBook> books = new HashMap<>();
    private final Set<String> warned = new HashSet<>();
    private final SpeciesCounter counter = new SpeciesCounter();
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private ValuePublisher<String> area, name, since, last;
    private ValuePublisher<Long> catches, catchRate, earned, coinRate, top;
    private ValuePublisher<Card> card;
    private HelmetDrops helmet;
    private Area current;
    private String liquid;
    private Instant hotspot;
    private Long baseline;
    private Long spent;
    private Long unpriced;
    private Tracker profits;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        var trackers = context.service(Trackers.class);
        profits = trackers.tracker(FishingProfit.TRACKER);
        for (Area a : AreaCatalog.ALL) {
            var tracker = trackers.tracker(Id.of("fishing_area_" + a.key()));
            books.put(a, new AreaBook(tracker));
            context.own(tracker.onReset(this::publish));
        }
        area = context.own(values.publish(AREA));
        name = context.own(values.publish(NAME));
        catches = context.own(values.publish(CATCHES));
        catchRate = context.own(values.publish(CATCH_RATE));
        earned = context.own(values.publish(EARNED));
        coinRate = context.own(values.publish(COIN_RATE));
        since = context.own(values.publish(SINCE));
        top = context.own(values.publish(SINCE_TOP));
        last = context.own(values.publish(LAST));
        card = context.own(values.publish(CARD));

        current = null;
        hotspot = null;
        liquid = values.get(SkyblockValues.BOBBER_LIQUID).orElse(null);
        baseline = values.get(FishingTracker.PROFIT).orElse(null);
        spent = values.get(FishingTracker.COSTS).orElse(null);
        unpriced = values.get(FishingTracker.UNPRICED).orElse(null);
        counter.cancel();
        warned.clear();
        settings.get(DRY_ALERT);
        settings.get(SeaCreatureSpecies.COUNT_DOUBLE);
        context.own(settings.onChange(HOTSPOT_MINUTES, ignored -> update()));
        context.own(settings.onChange(WARN_FACTOR, ignored -> publish()));
        context.own(settings.onChange(HUD, ignored -> publish()));
        context.own(settings.onChange(SHOW, ignored -> publish()));
        context.own(settings.onChange(COINS, ignored -> publish()));
        context.own(settings.onChange(DROPS, ignored -> publish()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            baseline = values.get(FishingTracker.PROFIT).orElse(null);
            spent = values.get(FishingTracker.COSTS).orElse(null);
            unpriced = values.get(FishingTracker.UNPRICED).orElse(null);
            warned.clear();
            moved();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> moved()));
        context.own(values.observe(SkyblockValues.BOBBER_LIQUID, next -> next.ifPresent(value -> {
            liquid = value;
            update();
        })));
        context.own(values.observe(FishingTracker.ACTIVE, ignored -> update()));
        context.own(values.observe(FishingTracker.PROFIT, next -> {
            Long amount = next.orElse(null);
            resolve();
            if (current != null && amount != null && baseline != null && amount > baseline) {
                books.get(current).coins(amount - baseline);
            } else if (current != null && amount != null && baseline != null && amount < baseline
                    && (amount > 0 || profits.sessionCounters().contains(FishingProfit.COINS))) {
                books.get(current).spent(baseline - amount); // Taken back: it came from a sack or the stash.
            }
            baseline = amount;
            publish();
        }));
        context.own(values.observe(FishingTracker.COSTS, next -> {
            Long coins = next.orElse(null);
            resolve();
            // Bait that came back lowers it again, down to 0 for the only one. A reset has no costs in it at all.
            if (current != null && coins != null && spent != null && !coins.equals(spent)
                    && (coins > 0 || FishingCosts.counted(profits))) {
                books.get(current).spent(coins - spent);
            }
            spent = coins;
            publish();
        }));
        context.own(values.observe(FishingTracker.UNPRICED, next -> {
            Long items = next.orElse(null);
            resolve();
            if (current != null && items != null && unpriced != null && items > unpriced) {
                books.get(current).unpriced(items - unpriced);
            }
            unpriced = items;
            publish();
        }));
        SeaCreatureSpecies.listen(context, counter, clock, this::caught);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), AreaPatterns.DROP, match -> {
            long count = match.group("count") == null ? 1 : match.number("count");
            helmet.offer(match.group("item"), settled -> {
                long got = settled.outcome().count(count);
                if (got > 0 && got <= Integer.MAX_VALUE) dropped(match.group("item"), (int) got);
            });
        }));
        // Dyes never come as a DROP! line: the server announces "WOW! <player> found a Carmine Dye #1!" to
        // everyone (Feesh RareDropsPublisher.kt, Skyblocker DyeSpecialEffects.java), so count the item itself.
        context.on(ItemGained.class, gain -> {
            if (gain.count() > 0 && gain.id().startsWith("DYE_") && gain.name().endsWith(" Dye")) {
                dropped(gain.name(), gain.count());
            }
        });
        context.scheduler().every(20, this::refresh);
        update();
        context.own(context.service(Hud.class).add(widget()));
        helmet = HelmetDrops.open(context);
    }

    private void moved() {
        liquid = null;
        hotspot = null;
        counter.cancel();
        update();
    }

    private boolean active() {
        return values.get(FishingTracker.ACTIVE).orElse(false);
    }

    private void update() {
        resolve();
        publish();
    }

    private void resolve() {
        Area previous = current;
        current = new AreaResolver(settings.get(HOTSPOT_MINUTES)).resolve(
                values.get(SkyblockValues.ISLAND).orElse(""), liquid, hotspot, clock.instant()).orElse(null);
        if (previous != current && active()) {
            publish();
            triggers.fire(Id.of("fishing.area_changed"), Map.of("from", previous == null ? "" : previous.key(),
                    "to", current == null ? "" : current.key()));
        }
    }

    private void caught(Species species, boolean inline) {
        Instant now = clock.instant();
        int count = counter.count(now, inline, settings.get(SeaCreatureSpecies.COUNT_DOUBLE));
        if (species.category().equals("hotspot")) hotspot = now;
        resolve();
        if (current == null) return;
        AreaBook book = books.get(current);
        long factor = settings.get(WARN_FACTOR);
        if (book.tracker().session("catches") == 0) warned.removeIf(id -> id.startsWith(current.key() + "."));
        List<String> candidates = settings.get(DRY_ALERT) ? current.tracked().stream()
                .filter(key -> !book.dry(key, factor)).toList() : List.of();
        long interval = book.caught(current, species, count);
        publish();
        if (interval > 0) {
            triggers.fire(Id.of("fishing.area_rare"), Map.of("area", current.key(), "species", species.key(),
                    "name", species.name(), "since", interval, "average", book.average(species.key()).orElseThrow(),
                    "count", count));
        }
        for (String key : candidates) {
            if (book.dry(key, factor) && warned.add(current.key() + "." + key)) {
                alerts.asked(current.name() + " · " + book.since(key) + " " + Plural.of(book.since(key), "catch", "catches") + " without "
                        + SeaCreatureCatalog.byKey(key).orElseThrow().name(), 3);
            }
        }
    }

    private void dropped(String item, int count) {
        resolve();
        if (current == null) return;
        for (var drop : current.drops()) {
            if (!drop.item().equalsIgnoreCase(item)) continue;
            long interval = books.get(current).dropped(current, drop, count);
            publish();
            triggers.fire(Id.of("fishing.area_drop"), Map.of("area", current.key(), "item", drop.item(),
                    "source", drop.source(), "count", count, "since", interval, "chance", drop.chance()));
            return;
        }
    }

    // Session resets have no event. Avoid reformatting rows on unchanged rates.
    private void refresh() {
        if (current != null && current.hotspot() && Duration.between(hotspot, clock.instant()).toMinutes()
                >= settings.get(HOTSPOT_MINUTES)) {
            update();
            return;
        }
        if (!active()) return;
        if (current != null) {
            var tracker = books.get(current).tracker();
            if (tracker.session("catches") != values.get(CATCHES).orElse(0L)
                    || tracker.session("coins") != values.get(EARNED).orElse(0L)) {
                publish();
                return;
            }
            catchRate.set(Math.round(tracker.perHour("catches")));
            coinRate.set(Math.round(tracker.perHour("coins")));
        }
        values.get(CARD).ifPresent(view -> render(view.rows()));
    }

    private void publish() {
        AreaBook.Rows rows = null;
        if (current == null) {
            area.clear();
            name.clear();
            catches.clear();
            earned.clear();
            catchRate.clear();
            coinRate.clear();
            since.clear();
            top.clear();
            last.clear();
        } else {
            AreaBook book = books.get(current);
            var tracker = book.tracker();
            area.set(current.key());
            name.set(current.name());
            catches.set(Math.round(tracker.session("catches")));
            earned.set(Math.round(tracker.session("coins")));
            catchRate.set(Math.round(tracker.perHour("catches")));
            coinRate.set(Math.round(tracker.perHour("coins")));
            rows = book.rows(current, settings.get(WARN_FACTOR));
            since.set(rows.since());
            if (current.rares().isEmpty()) top.clear();
            else top.set(book.since(current.rares().getFirst()));
            book.last().ifPresentOrElse(s -> last.set(s.name()), last::clear);
        }
        Area pinned = AreaCatalog.byKey(settings.get(SHOW));
        if (!settings.get(HUD) || pinned == null && (!active() || current == null)) {
            card.clear();
        } else {
            render(pinned == null ? rows : books.get(pinned).rows(pinned, settings.get(WARN_FACTOR)));
        }
    }

    private void render(AreaBook.Rows rows) {
        Area pinned = AreaCatalog.byKey(settings.get(SHOW));
        Area viewed = pinned == null ? current : pinned;
        var tracker = books.get(viewed).tracker();
        Long money = settings.get(COINS) && baseline != null ? Math.round(tracker.session("coins")) : null;
        if (!settings.get(DROPS)) rows = new AreaBook.Rows(rows.since(), rows.warning(), "", rows.hint());
        card.set(new Card(viewed.name(), Math.round(tracker.session("catches")),
                Math.round(tracker.perHour("catches")), money, Math.round(tracker.perHour("coins")),
                books.get(viewed).partial(), rows));
    }

    static HudWidget widget() {
        return HudWidget.builder("fishing.areas").hiddenByDefault().name("hud.fishing.areas")
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.lootshare")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .activity(FishingTracker.ACTIVE, CATCHES, EARNED)
                .happening(reader -> reader.get(CARD).isPresent())
                .content(FishingAreas::content)
                .preview(FishingTracker.ACTIVE, true)
                .preview(CARD, new Card("Crimson Isle", 412, 860, 412000L, 1200000, false,
                        new AreaBook.Rows("Thunder 120 · Jawbus 870", false, "Vial ×1 · 1 in 860 · 0.5% chance",
                                "Last Thunder · 14 caught · 1 per 310 catches")))
                .build();
    }

    static Element content(ValueReader reader) {
        Card view = reader.get(CARD).orElse(null);
        if (view == null) return Element.EMPTY;
        var rows = view.rows();
        List<Element> lines = new ArrayList<>();
        if (rows.since().isEmpty()) lines.add(Ui.row("Catches", Long.toString(view.catches())));
        else lines.addAll(Ui.rowLines("Catches since", rows.since(), rows.warning() ? Tone.WARNING : Tone.NEUTRAL));
        if (view.coins() != null) lines.add(Ui.row("Profit", FishingProfit.amount(view.coins(), view.partial())
                + Ui.perHour(view.coinRate(), FishingProfit.compact(view.coinRate()))));
        if (!rows.drops().isEmpty()) {
            int name = rows.drops().indexOf(" · ");
            lines.add(Ui.row(rows.drops().substring(0, name), rows.drops().substring(name + 3)));
        }
        if (!rows.hint().isEmpty()) lines.add(Ui.hint(rows.hint()));
        return Ui.card(view.rate() > 0 ? Ui.header(view.name(), Ui.value(view.rate() + " catches/h")) : Ui.header(view.name()), lines);
    }
}
