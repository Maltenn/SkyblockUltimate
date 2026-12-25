package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.stream.Stream;

/** Read-only comparison. A menu provider sees the pet's custom data even with its card hidden. */
@RegisterFeature(id = "items.george")
public final class GeorgeSale implements Feature {
    private static final String PREFIX = "items.george.";
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 6, 1, 12);
    public static final Setting<Long> MIN_GAIN_PERCENT = Setting.wholeNumber(PREFIX + "min_gain_percent", 5, 0, 50);
    public static final Setting<Boolean> SHOW_UNKNOWN = Setting.toggle(PREFIX + "show_unknown", false);
    public static final Setting<Boolean> EXTRAS = Setting.toggle(PREFIX + "extras", true);
    public static final Setting<Boolean> LEVELLED = Setting.toggle(PREFIX + "levelled", true);

    public static final Setting<Boolean> TAMING = Setting.toggle(PREFIX + "taming", true);

    /** Lowest BINs of the pets still wanted for Taming 60 that you do not carry, while the menu is open. */
    public static final ValueKey<Long> TAMING_COST = ValueKey.of("items.george_taming_cost", Long.class);
    public static final ValueKey<Long> OFFER = ValueKey.of("items.george_offer", Long.class);
    public static final ValueKey<Long> AH_NET = ValueKey.of("items.george_ah_net", Long.class);
    public static final ValueKey<String> BEST = ValueKey.of("items.george_best", String.class);
    public static final ValueKey<Long> GAIN = ValueKey.of("items.george_gain", Long.class);
    public static final ValueKey<Long> KNOWN = ValueKey.of("items.george_known", Long.class);

    private Settings settings;
    private Prices prices;
    private Tracker tracker;
    private GeorgeBook book;
    private InstantSource clock;
    private Triggers triggers;
    private ValuePublisher<Long> offer;
    private ValuePublisher<Long> net;
    private ValuePublisher<String> best;
    private ValuePublisher<Long> gain;
    private ValuePublisher<Long> known;
    private ValuePublisher<Long> tamingCost;
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private List<SkyblockItem> inventory = List.of();
    private GeorgeOffer.Read last;
    private boolean notified;
    private SkyblockItem current;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        book = new GeorgeBook(new GeorgeBook.Store() {
            public Optional<String> get(String key) {
                return tracker.label(key);
            }

            public void put(String key, String value) {
                tracker.setLabel(key, value);
            }
        });
        Values values = context.service(Values.class);
        offer = context.own(values.publish(OFFER));
        net = context.own(values.publish(AH_NET));
        best = context.own(values.publish(BEST));
        gain = context.own(values.publish(GAIN));
        known = context.own(values.publish(KNOWN));
        tamingCost = context.own(values.publish(TAMING_COST));
        inventory = List.of();
        close();
        context.own(context.service(Tooltips.class).add(context.featureId(), this::tooltip));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel,
                element -> Optional.ofNullable(parts.get(element))));
        context.on(InventorySnapshot.class, snapshot -> inventory = pets(snapshot));
        context.on(MenuChanged.class, change -> {
            if (change.menu().filter(GeorgeOffer::matches).isEmpty()) close();
        });
        context.own(settings.onChange(MIN_GAIN_PERCENT, ignored -> refresh()));
        context.own(settings.onChange(LEVELLED, ignored -> refresh()));
    }

    private static List<SkyblockItem> pets(InventorySnapshot snapshot) {
        List<SkyblockItem> pets = List.of();
        for (var item : snapshot.slots().values()) {
            if (item.pet().isEmpty()) continue;
            if (pets.isEmpty()) pets = new ArrayList<>();
            pets.add(item);
        }
        return pets;
    }

    private void close() {
        last = null;
        notified = false;
        known.clear();
        tamingCost.clear();
        parts.clear();
        clearOffer();
    }

    private void clearOffer() {
        current = null;
        offer.clear();
        net.clear();
        best.clear();
        gain.clear();
    }

    private OptionalLong price(String key) {
        var learned = book.learned(key);
        return learned.isPresent() ? learned : GeorgeTable.BUNDLED.coins(key);
    }

    private void learn(GeorgeOffer.Read read) {
        if (read.equals(last)) return;
        last = read;
        String key = read.petKey();
        var learned = book.learned(key);
        var previous = learned.isPresent() ? learned : GeorgeTable.BUNDLED.coins(key);
        book.learn(key, read.coins(), clock.instant());
        if (learned.isEmpty()) tracker.replace("known", tracker.total("known") + 1);
        triggers.fire(Id.of("items.george_offer_seen"), Map.of("pet", key, "coins", read.coins(),
                "known_before", previous.isPresent()));
        if (previous.isPresent() && previous.getAsLong() != read.coins()) {
            triggers.fire(Id.of("items.george_price_changed"), Map.of("pet", key,
                    "old", previous.getAsLong(), "new", read.coins()));
        }
    }

    private GeorgeQuote quote(SkyblockItem item, boolean extras) {
        String key = prices.priceKey(item);
        PetInfo pet = item.pet().orElseThrow();
        boolean compare = pet.exp() <= 0 || settings.get(LEVELLED);
        return GeorgeQuote.quote(price(key), compare ? prices.lowestBin(key) : OptionalDouble.empty(),
                compare ? prices.averageBin(key, 1) : OptionalDouble.empty(), pet.exp(),
                new GeorgeQuote.Extras(extras ? value(pet.heldItem()) : OptionalDouble.empty(),
                        extras ? value(skin(pet)) : OptionalDouble.empty()), settings.get(MIN_GAIN_PERCENT));
    }

    private OptionalDouble value(Optional<String> id) {
        return id.map(prices::valueOf).orElseGet(OptionalDouble::empty);
    }

    private static Optional<String> skin(PetInfo pet) {
        return pet.skin().map(id -> "PET_SKIN_" + id);
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (item.pet().isEmpty() || !settings.get(TOOLTIP)) return List.of();
        var lines = new ArrayList<TooltipLine>();
        var q = quote(item, settings.get(EXTRAS));
        if (q.george().isPresent()) {
            String text = amounts(q);
            if (q.ahNet().isPresent()) {
                text += " · " + verdict(q);
                if (q.levelled()) text += " (AH price is for any level)";
            }
            lines.add(new TooltipLine(text, TooltipLine.GOLD).asDetail());
        } else if (settings.get(SHOW_UNKNOWN)) {
            lines.add(new TooltipLine("George: unknown, offer one to learn", TooltipLine.GRAY));
        }
        if (settings.get(EXTRAS)) {
            var pet = item.pet().orElseThrow();
            pet.heldItem().ifPresent(id -> lines.add(warning("Held item", id, q.extras().held())));
            skin(pet).ifPresent(id -> lines.add(warning("Skin", id, q.extras().skin())));
        }
        return lines;
    }

    private TooltipLine warning(String kind, String id, OptionalDouble value) {
        String amount = value.isPresent() ? " (" + Format.coins(value.getAsDouble()) + ")" : "";
        return new TooltipLine(kind + ": " + prices.nameForId(id).orElseGet(() -> Part.name(id.replaceFirst("^PET_(ITEM|SKIN)_", ""))) + amount
                + " not in George's price", TooltipLine.YELLOW).asDetail();
    }

    private static String amounts(GeorgeQuote q) {
        String text = "George " + (q.george().isPresent() ? Format.coins(q.george().getAsLong()) : "unknown");
        return q.ahNet().isEmpty() ? text : text + " · AH net " + Format.coins(q.ahNet().getAsLong());
    }

    private static String verdict(GeorgeQuote q) {
        return switch (q.best()) {
            case "george" -> "George +" + Format.coins(q.gain());
            case "auction" -> "Auction +" + Format.coins(q.gain());
            case "close" -> "About even";
            default -> "unknown";
        };
    }

    private void refresh() {
        if (current == null) return;
        var q = quote(current, false);
        offer.set(last.coins());
        if (q.ahNet().isPresent()) net.set(q.ahNet().getAsLong());
        else net.clear();
        best.set(q.best());
        gain.set(q.gain());
        if (!notified && q.best().equals("george")) {
            notified = true;
            triggers.fire(Id.of("items.george_better"), Map.of("pet", last.petKey(), "gain", q.gain()));
        }
    }

    private record Row(SkyblockItem item, GeorgeQuote quote) {
        long difference() {
            if (quote.george().isEmpty()) return Long.MIN_VALUE;
            if (quote.ahNet().isEmpty()) return Long.MIN_VALUE + 1;
            return quote.george().getAsLong() - quote.ahNet().getAsLong();
        }

        Element render() {
            String text = amounts(quote);
            if (!quote.best().equals("unknown")) text += " · " + verdict(quote);
            if (quote.levelled() && quote.ahNet().isPresent()) text += " (rough)";
            return Ui.itemRow(item.iconId(), item.name(), text);
        }
    }

    /** The offered pet left the inventory, but it is still the player's. */
    private List<PetInfo> carried(MenuContents contents) {
        return Stream.concat(inventory.stream(), contents.items().stream()).flatMap(item -> item.pet().stream()).toList();
    }

    private Element panel(MenuContents contents) {
        if (contents.menu().filter(GeorgeOffer::matches).isEmpty()) {
            close();
            return Element.EMPTY;
        }
        var read = GeorgeOffer.read(contents);
        if (read.isPresent()) {
            learn(read.get());
            current = contents.items().stream().filter(item -> item.pet().isPresent()).findFirst().orElseThrow();
            refresh();
        } else {
            clearOffer();
        }
        known.set((long) tracker.total("known"));
        var wanted = settings.get(TAMING) ? GeorgeWanted.read(contents.menu().orElseThrow(), carried(contents), prices)
                : GeorgeWanted.NONE;
        if (wanted.cost() > 0) tamingCost.set(wanted.cost());
        else tamingCost.clear();
        parts.clear();
        if (!settings.get(PANEL)) return Element.EMPTY;

        List<Element> rows = new ArrayList<>();
        if (current != null) {
            var q = quote(current, false);
            String rough = q.levelled() && q.ahNet().isPresent() ? " (rough)" : "";
            rows.add(Ui.header(current.iconId(), current.name(), Ui.chip(verdict(q) + rough,
                    q.best().equals("george") ? Tone.SUCCESS : Tone.NEUTRAL)));
            rows.add(Ui.line(amounts(q)));
        }
        wanted.show(rows, parts);
        long limit = settings.get(ROWS);
        inventory.stream().map(item -> new Row(item, quote(item, false)))
                .sorted(Comparator.comparingLong(Row::difference).reversed()).limit(limit)
                .map(Row::render).forEach(rows::add);
        if (inventory.size() > limit) rows.add(Ui.hint("+" + (inventory.size() - limit) + " more"));
        return Ui.card(Ui.header("George"), rows);
    }
}
