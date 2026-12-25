package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.SupercraftMath.Plan;
import io.github.maltenn.skyblockultimate.features.items.SupercraftReading.Ingredient;
import io.github.maltenn.skyblockultimate.features.items.SupercraftReading.Reading;
import io.github.maltenn.skyblockultimate.features.items.SupercraftReading.Source;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;

@RegisterFeature(id = "items.supercraft_max")
public final class SupercraftMax implements Feature, Tooltips.ShiftProvider {
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("items.supercraft_max.tooltip", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("items.supercraft_max.panel", true);
    public static final Setting<Boolean> SHIFT_DETAILS = Setting.toggle("items.supercraft_max.shift_details", true);
    public static final Setting<Boolean> SACKS = Setting.toggle("items.supercraft_max.sacks", true);
    public static final Setting<Boolean> COST = Setting.toggle("items.supercraft_max.cost", true);

    static final ValueKey<Long> MAX = ValueKey.of("items.supercraft_max", Long.class);
    static final ValueKey<Long> MAX_ITEMS = ValueKey.of("items.supercraft_max_items", Long.class);
    static final ValueKey<String> ITEM = ValueKey.of("items.supercraft_item", String.class);
    static final ValueKey<String> LIMIT = ValueKey.of("items.supercraft_limit", String.class);
    static final ValueKey<Long> SHORT = ValueKey.of("items.supercraft_short", Long.class);
    static final ValueKey<Double> NEXT_COST = ValueKey.of("items.supercraft_next_cost", Double.class);
    static final ValueKey<Boolean> ESTIMATE = ValueKey.of("items.supercraft_estimate", Boolean.class);
    static final ValueKey<Boolean> LOCKED = ValueKey.of("items.supercraft_locked", Boolean.class);
    private static final Id READ = Id.of("items.supercraft_read");

    private ValuePublisher<Long> max;
    private ValuePublisher<Long> maxItems;
    private ValuePublisher<String> item;
    private ValuePublisher<String> limit;
    private ValuePublisher<Long> shortfall;
    private ValuePublisher<Double> nextCost;
    private ValuePublisher<Boolean> estimate;
    private ValuePublisher<Boolean> locked;
    private record Tips(List<TooltipLine> normal, List<TooltipLine> shift) {}
    private final Set<Long> announced = new HashSet<>();
    private final Set<String> reported = new HashSet<>();
    private Settings settings;
    private SkyblockState state;
    private Prices prices;
    private Values values;
    private Triggers triggers;
    private InstantSource clock;
    private Tracker saved;
    private SackBook book;
    private long oldest;
    private Map<Integer, SkyblockItem> inventory;
    private Menu menu;
    private Reading reading;
    private Plan plan;
    private Element card = Element.EMPTY;
    private Map<List<String>, Tips> tips = Map.of();

    @Override
    public void activate(FeatureContext context) {
        state = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        saved = context.service(Trackers.class).tracker(Id.of("items.sack_contents"));
        max = context.own(values.publish(MAX));
        maxItems = context.own(values.publish(MAX_ITEMS));
        item = context.own(values.publish(ITEM));
        limit = context.own(values.publish(LIMIT));
        shortfall = context.own(values.publish(SHORT));
        nextCost = context.own(values.publish(NEXT_COST));
        estimate = context.own(values.publish(ESTIMATE));
        locked = context.own(values.publish(LOCKED));
        inventory = null;
        reset();
        for (var setting : List.of(TOOLTIP, PANEL, SHIFT_DETAILS, SACKS, COST)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(context.service(MenuPanels.class).add(context.featureId(),
                contents -> menu != null && menu.equals(contents.menu().orElse(null)) ? card : Element.EMPTY));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
        context.on(MenuChanged.class, e -> read(e.menu().orElse(null)));
        context.on(InventorySnapshot.class, e -> {
            inventory = e.slots();
            if (reading != null && reading.ingredients().stream().anyMatch(i -> i.have().isEmpty())) refresh();
        });
        context.on(PricesUpdated.class, ignored -> updateCost());
        context.on(ProfileChanged.class, event -> {
            // The first profile line of a connection comes after its inventory: only a switch makes that one wrong.
            if (event.previous().isPresent()) inventory = null;
            book = null;
            refresh();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            book = null;
            refresh();
        }));
        read(state.menu().orElse(null));
    }

    private void reset() {
        menu = null;
        book = null;
        announced.clear();
        reported.clear();
        clear();
    }

    private void clear() {
        reading = null;
        plan = null;
        tips = Map.of();
        card = Element.EMPTY;
        for (var publisher : List.of(max, maxItems, item, limit, shortfall, nextCost, estimate, locked)) publisher.clear();
    }

    private void read(Menu next) {
        if (next == null || !SupercraftReading.matches(next, TextPattern::compiled)) {
            if (menu != null) reset();
            return;
        }
        if (menu != null && !menu.title().equals(next.title())) reset();
        menu = next;
        reading = SupercraftReading.read(menu, prices::idForName, TextPattern::compiled).orElse(null);
        if (reading == null || (reading.setAmount().isEmpty()
                && reading.ingredients().stream().noneMatch(i -> i.source() == Source.GAME))) {
            for (String line : lore()) {
                if (reported.add(line)) state.reportUnparsed("supercraft", line);
            }
        }
        if (reading == null) clear();
        else refresh();
    }

    private List<String> lore() {
        return menu.item(SupercraftReading.BUTTON_SLOT).orElseThrow().lore();
    }

    private void refresh() {
        if (reading == null) return;
        var ids = new HashMap<String, Long>();
        var names = new HashMap<String, Long>();
        oldest = -1;
        boolean fallback = settings.get(SACKS);
        if (fallback && inventory != null && reading.ingredients().stream().anyMatch(i -> i.have().isEmpty())) {
            for (var stack : inventory.values()) {
                ids.merge(stack.id(), (long) stack.count(), Long::sum);
                names.merge(stack.name(), (long) stack.count(), Long::sum);
            }
            reading.ingredients().forEach(i -> names.putIfAbsent(i.name(), 0L));
        }
        plan = SupercraftMath.plan(reading, ids, names,
                (id, name) -> fallback ? stored(id, name) : OptionalLong.empty());
        plan.maxCrafts().ifPresentOrElse(max::set, max::clear);
        plan.maxItems().ifPresentOrElse(maxItems::set, maxItems::clear);
        plan.limit().map(Ingredient::name).ifPresentOrElse(limit::set, limit::clear);
        if (plan.maxCrafts().isPresent()) shortfall.set(plan.totalShort());
        else shortfall.clear();
        item.set(reading.item());
        estimate.set(plan.estimate());
        locked.set(reading.locked());
        tips = settings.get(TOOLTIP) ? Map.of(lore(), tooltip()) : Map.of();
        updateCost();
        long count = plan.maxCrafts().orElse(-1);
        if (announced.add(count)) {
            triggers.fire(READ, Map.of("item", reading.item(), "max", count, "max_items", plan.maxItems().orElse(-1),
                    "limit", plan.limit().map(Ingredient::name).orElse(""), "estimate", plan.estimate(), "locked", reading.locked()));
        }
    }

    private OptionalLong stored(Optional<String> id, String name) {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return OptionalLong.empty();
        if (book == null) {
            book = new SackBook();
            SackCodec.decodeMeta(saved.label("sacks").orElse(""), saved.label("meta").orElse("0")).ifPresent(meta -> {
                for (String slug : meta.slugs()) {
                    saved.label("sack." + slug).flatMap(s -> SackCodec.decode(slug, s))
                            .ifPresent(data -> book.restore(slug, data.sack(), data.entries()));
                }
                book.lastUnaccountedMillis = meta.lastUnaccountedMillis();
            });
        }
        var entry = id.flatMap(book::find).or(() -> book.findName(name));
        if (entry.isEmpty()) return OptionalLong.empty();
        // Even an exact saved entry is only an estimate of current Supercraft availability.
        oldest = Math.max(oldest, book.ageMillis(entry.get().slug(), clock.millis()));
        return OptionalLong.of(entry.get().amount());
    }

    private void updateCost() {
        if (plan == null) return;
        var price = settings.get(COST) ? SupercraftMath.nextCost(plan, prices) : OptionalDouble.empty();
        price.ifPresentOrElse(nextCost::set, nextCost::clear);
        card = settings.get(PANEL) ? panel(price) : Element.EMPTY;
    }

    private static String number(long n) {
        return String.format(Locale.ROOT, "%,d", n);
    }

    private static String cut(String name) {
        return name.length() <= MenuValue.NAME_LIMIT ? name : name.substring(0, MenuValue.NAME_LIMIT - 1) + "…";
    }

    private String heading() {
        if (plan.maxCrafts().isEmpty()) return "Max unknown";
        long most = plan.maxCrafts().getAsLong();
        return (plan.estimate() && most > 0 ? "Max ~" : "Max ") + number(most);
    }

    private String missing(boolean compact) {
        if (plan.shortForNext().size() != 1) return number(plan.totalShort()) + " items";
        String name = plan.shortForNext().keySet().iterator().next().name();
        return number(plan.totalShort()) + " " + (compact ? cut(name) : name);
    }

    private Element panel(OptionalDouble price) {
        var rows = new ArrayList<Element>();
        if (reading.perCraft() > 1) plan.maxItems().ifPresent(n -> rows.add(Ui.row("Items", number(n))));
        plan.limit().ifPresent(i -> {
            // One missing item is the limit itself, and the next row names it.
            if (plan.shortForNext().size() != 1) rows.add(Ui.row("Limit", cut(i.name())));
            rows.add(Ui.row("Next craft", "+" + missing(true)));
        });
        price.ifPresent(n -> rows.add(Ui.row("Cost", Format.coins(n))));
        if (plan.maxCrafts().isEmpty()) uncounted().ifPresent(name -> rows.add(Ui.hint(cut(name) + " not counted")));
        else if (plan.estimate()) rows.add(Ui.hint(oldest < 0 ? "Sacks not read" : "Sacks read " + SackCard.age(oldest) + " ago"));
        if (reading.locked()) rows.add(Ui.hint("Recipe locked"));
        Tone tone = plan.maxCrafts().isEmpty() ? Tone.NEUTRAL : plan.maxCrafts().getAsLong() == 0 ? Tone.DANGER : Tone.SUCCESS;
        return Ui.card(plan.maxCrafts().isEmpty() ? Ui.header("Supercraft")
                : Ui.header("Supercraft", Ui.flat(Span.of(heading(), tone.text()))), rows);
    }

    private Optional<String> uncounted() {
        return plan.details().stream().filter(d -> d.crafts().isEmpty()).findFirst().map(d -> d.ingredient().name());
    }

    private Tips tooltip() {
        String text = heading();
        int color = TooltipLine.GREEN;
        if (plan.maxCrafts().isEmpty()) {
            text += " · " + uncounted().orElseThrow() + " not counted";
            color = TooltipLine.GRAY;
        } else if (plan.maxCrafts().getAsLong() == 0) {
            text += " · need " + missing(false);
            color = TooltipLine.RED;
        } else {
            text += " crafts";
            if (reading.perCraft() > 1) text += " · " + number(plan.maxItems().getAsLong()) + " items";
        }
        if (reading.locked()) {
            text += " · recipe locked";
            color = TooltipLine.GRAY;
        }
        var normal = List.of(new TooltipLine(text, color));
        if (!settings.get(SHIFT_DETAILS)) return new Tips(normal, normal);
        var shift = new ArrayList<>(normal);
        for (var d : plan.details()) {
            if (shift.size() == 10) break;
            Ingredient i = d.ingredient();
            String have = i.have().isPresent() ? number(i.have().getAsLong()) : "?";
            String crafts = d.crafts().isPresent() ? number(d.crafts().getAsLong()) : "?";
            shift.add(new TooltipLine(i.name() + "  " + (i.source() == Source.ESTIMATE ? "~" : "") + have
                    + " · " + number(i.perCraft()) + " each · " + crafts + "×"
                    + (plan.limit().filter(i::equals).isPresent() ? " ◀" : ""), TooltipLine.GRAY));
        }
        return new Tips(normal, List.copyOf(shift));
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem stack, boolean shiftDown) {
        return List.of();
    }

    @Override
    public List<TooltipLine> iconLines(List<String> lore, boolean shiftDown) {
        var match = tips.get(lore);
        return match == null ? List.of() : shiftDown ? match.shift() : match.normal();
    }
}
