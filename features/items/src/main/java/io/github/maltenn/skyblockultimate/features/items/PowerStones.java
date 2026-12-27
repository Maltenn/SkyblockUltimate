package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStoneReading.*;
import static io.github.maltenn.skyblockultimate.features.items.PowerStoneMath.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

/** Compares Maxwell's powers and prices missing Power Stones from what the menus show. Nothing is clicked or sent. */
@RegisterFeature(id = "items.power_stones")
public final class PowerStones implements Feature {
    private static final String PREFIX = "items.power_stones.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle(PREFIX + "highlight_favorites", true);
    public static final Setting<Boolean> GUIDE_PRICES = Setting.toggle(PREFIX + "guide_prices", true);
    public static final Setting<Boolean> CLICK = Setting.toggle(PREFIX + "bazaar_click", true);
    public static final Setting<String> FOCUS = Setting.choice(PREFIX + "focus", "auto", "auto", "health",
            "defense", "strength", "crit_damage", "crit_chance", "attack_speed", "intelligence", "speed");
    public static final Setting<String> FAVORITES = Setting.text(PREFIX + "favorites", "");

    static final ValueKey<String> SELECTED = ValueKey.of("accessory.power", String.class);
    static final ValueKey<Long> MP = ValueKey.of("accessory.magical_power", Long.class);
    static final ValueKey<Double> MULTIPLIER = ValueKey.of("accessory.power_multiplier", Double.class);
    public static final ValueKey<Long> LEARNED = ValueKey.of("power_stones.learned", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("power_stones.total", Long.class);
    public static final ValueKey<Long> MISSING = ValueKey.of("power_stones.missing", Long.class);
    public static final ValueKey<Double> MISSING_COST = ValueKey.of("power_stones.missing_cost", Double.class);
    public static final ValueKey<String> CHEAPEST_MISSING = ValueKey.of("power_stones.cheapest_missing", String.class);
    public static final ValueKey<String> FOCUS_VALUE = ValueKey.of("power_stones.focus", String.class);
    public static final ValueKey<String> BEST = ValueKey.of("power_stones.best", String.class);
    public static final ValueKey<Double> BEST_LEAD = ValueKey.of("power_stones.best_lead", Double.class);
    public static final ValueKey<String> FAVORITES_VALUE = ValueKey.of("power_stones.favorites", String.class);

    private ValuePublisher<Long> learnedValue;
    private ValuePublisher<Long> totalValue;
    private ValuePublisher<Long> missingValue;
    private ValuePublisher<Double> missingCostValue;
    private ValuePublisher<String> cheapestMissingValue;
    private ValuePublisher<String> focusValue;
    private ValuePublisher<String> bestValue;
    private ValuePublisher<Double> bestLeadValue;
    private ValuePublisher<String> favoritesValue;
    private Id owner;
    private Values values;
    private Settings settings;
    private Prices prices;
    private Tracker tracker;
    private Triggers triggers;
    private MenuPanels panels;
    private BazaarClick bazaar;
    private StoneSource source;
    private SlotOverlays overlays;
    private final List<Subscription> displays = new ArrayList<>();
    private PowerStoneBook book;
    private String profile;
    private Menu current;
    private Reading page;

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        tracker = context.service(Trackers.class).tracker(owner);
        triggers = context.service(Triggers.class);
        panels = context.service(MenuPanels.class);
        bazaar = new BazaarClick(prices);
        source = new StoneSource(prices, values);
        overlays = context.service(SlotOverlays.class);
        context.own((Subscription) this::removeDisplays);
        learnedValue = context.own(values.publish(LEARNED));
        totalValue = context.own(values.publish(TOTAL));
        missingValue = context.own(values.publish(MISSING));
        missingCostValue = context.own(values.publish(MISSING_COST));
        cheapestMissingValue = context.own(values.publish(CHEAPEST_MISSING));
        focusValue = context.own(values.publish(FOCUS_VALUE));
        bestValue = context.own(values.publish(BEST));
        bestLeadValue = context.own(values.publish(BEST_LEAD));
        favoritesValue = context.own(values.publish(FAVORITES_VALUE));
        book = new PowerStoneBook();
        profile = null;
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent() && profile == null) identify(null);
        });
        context.own(values.observe(SELECTED, ignored -> refresh()));
        context.own(values.observe(MP, ignored -> refresh()));
        context.own(values.observe(MULTIPLIER, ignored -> refresh()));
        context.on(PricesUpdated.class, ignored -> refresh());
        for (var key : List.of(SackStock.STOCK, StorageStock.STOCK)) context.own(values.observe(key, ignored -> {
            if (page != null && source.noMarket()) refresh();
        }));
        for (var option : List.of(PANEL, HOVER, HIGHLIGHT, GUIDE_PRICES, FOCUS, FAVORITES))
            context.own(settings.onChange(option, ignored -> refresh()));
        context.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        context.service(SkyblockState.class).menu().ifPresent(this::menu);

        context.own(context.service(Hud.class).add(HudWidget.builder("items.power_stones")
                .name("hud.items.power_stones").hiddenByDefault().placement(Placement.below(Id.of("everyday.magical_power"), 4))
                .activity(SELECTED, BEST, MISSING).content(PowerStoneCard::content)
                .preview(SELECTED, "Bloody").preview(BEST, "Strong").preview(FOCUS_VALUE, "strength")
                .preview(MISSING, 5L).build()));
    }

    private void identify(String id) {
        // Until identification the transient book already merges repeated pages by name.
        var pending = book;
        List<String> changes = List.of();
        boolean merge = profile == null && id != null;
        profile = id;
        book = id == null ? new PowerStoneBook() : PowerStoneBook.decode(tracker.label("book").orElse(""));
        if (merge) {
            book.powers.putAll(pending.powers);
            changes = book.apply(new Reading(List.of(), OptionalLong.empty(),
                    List.copyOf(pending.guide.values()), true), -1);
            if (!pending.powers.isEmpty() || !pending.guide.isEmpty()) save();
        } else {
            current = null;
            page = null;
        }
        refresh();
        fireChanges(changes);
    }

    private void save() {
        if (profile != null) tracker.setLabel("book", book.encode());
    }

    private void menu(Menu menu) {
        current = menu;
        page = menu == null || menu.items().isEmpty() ? null : PowerStoneReading.read(menu).orElse(null);
        if (page == null) {
            removeDisplays();
            return;
        }
        var changes = book.apply(page, values.get(MP).orElse(-1L));
        save();
        refresh();
        fireChanges(changes);
    }

    private void fireChanges(List<String> changes) {
        if (profile == null) return;
        for (String name : changes)
            triggers.fire(Id.of("power_stones.learned_new"), Map.of("name", name));
    }

    private static <T> void update(ValuePublisher<T> publisher, T value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private Map<String, Double> costs() {
        Map<String, Double> result = new TreeMap<>();
        if (source.noMarket()) return result;
        for (var entry : book.guide.values()) {
            if (entry.learned()) continue;
            entry.stone().flatMap(prices::idForName).ifPresent(id -> {
                var price = prices.bazaarBuy(id);
                if (price.isEmpty()) price = prices.lowestBin(id);
                price.ifPresent(value -> result.put(entry.power(), 9 * value));
            });
        }
        return result;
    }

    /** Where the stones of the missing powers are, on a profile without a market. */
    private Map<String, String> sources() {
        Map<String, String> result = new TreeMap<>();
        for (var entry : book.guide.values()) {
            if (entry.learned()) continue;
            entry.stone().map(source::ofName).filter(text -> !text.isEmpty())
                    .ifPresent(text -> result.put(entry.power(), text));
        }
        return result;
    }

    private void refresh() {
        Map<String, Power> powers = new TreeMap<>();
        Set<String> approximate = new HashSet<>();
        var learned = book.learned();
        long count = learned.size();
        long total = book.guide.size();
        var selectedName = key(values.get(SELECTED).orElse(""));
        long mp = values.get(MP).orElse(-1L);
        book.powers.forEach((name, sample) -> {
            Power p = rescale(sample.power(), sample.mp(), mp);
            if (mp < 0 && sample.mp() > 0 && values.get(MULTIPLIER).isPresent()) {
                double ratio = values.get(MULTIPLIER).orElseThrow() / multiplier(sample.mp());
                if (Math.abs(ratio - 1) > 1e-9) p = scale(p, ratio);
            }
            if (p != sample.power()) approximate.add(name);
            powers.put(name, p);
            if (name.equals(selectedName) || p.selectable() && !book.guide.containsKey(name)) learned.add(name);
        });
        Power selected = powers.get(selectedName);
        String focus = focus(settings.get(FOCUS), selected);
        Power best = best(powers.values(), focus, learned).orElse(null);
        Double lead = best == null || selected == null || !selected.hasStats() ? null
                : amount(best, focus) - amount(selected, focus);
        var costs = costs();
        String cheapest = costs.entrySet().stream().min(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(null);
        Double sum = total > 0 && costs.size() == total - count
                ? costs.values().stream().mapToDouble(Double::doubleValue).sum() : null;
        var favorites = NameList.parse(settings.get(FAVORITES));
        // NameList also accepts whitespace-separated words. Keep only whole comma entries here.
        var labels = new LinkedHashMap<String, String>();
        for (String raw : settings.get(FAVORITES).split(","))
            if (favorites.contains(key(raw))) labels.putIfAbsent(key(raw), raw.strip());


        update(learnedValue, total == 0 ? null : count);
        update(totalValue, total == 0 ? null : total);
        update(missingValue, total == 0 ? null : total - count);
        update(missingCostValue, sum);
        update(cheapestMissingValue, cheapest);
        update(focusValue, focus.isEmpty() ? null : focus);
        update(bestValue, best == null ? null : best.name());
        update(bestLeadValue, lead);
        favoritesValue.set(String.join(", ", labels.values()));
        removeDisplays();
        if (page == null) return;
        var card = new PowerStoneCard(powers, approximate, selected, focus, best, lead, labels, count,
                total, costs, sum, settings.get(GUIDE_PRICES), source.noMarket() ? sources() : Map.of());
        refreshDisplays(card, labels.keySet());
    }

    /** A press on a missing power's row opens the Bazaar on its stone. */
    private Element toBazaar(Element row, String power) {
        for (var entry : book.guide.values())
            if (entry.power().equals(power)) entry.stone().ifPresent(stone -> bazaar.row(row, stone));
        return row;
    }

    private void removeDisplays() {
        displays.forEach(Subscription::close);
        displays.clear();
    }

    private void refreshDisplays(PowerStoneCard card, Set<String> favorites) {
        Menu active = current;
        Reading reading = page;
        if (settings.get(PANEL)) displays.add(panels.add(owner, contents -> {
            bazaar.clear();
            return contents.menu().filter(active::equals).isPresent() ? card.panel(reading.guide(), this::toBazaar) : Element.EMPTY;
        }, element -> settings.get(CLICK) ? bazaar.part(element) : Optional.empty()));
        if (settings.get(HOVER)) displays.add(panels.addHover(owner, (menu, item, shift) ->
                active.equals(menu) ? card.hover(reading, item.slot(), shift) : Element.EMPTY));
        if (!reading.guide() && settings.get(HIGHLIGHT) && !favorites.isEmpty()) {
            Set<Integer> slots = new HashSet<>();
            for (var power : reading.powers()) if (favorites.contains(key(power.name()))) slots.add(power.slot());
            displays.add(overlays.addMenuSlots(owner, (item, menu) -> active.equals(menu) && slots.contains(item.slot())
                    ? Optional.of(SlotDecoration.highlight(0x604B9FFF)) : Optional.empty()));
        }
    }
}
