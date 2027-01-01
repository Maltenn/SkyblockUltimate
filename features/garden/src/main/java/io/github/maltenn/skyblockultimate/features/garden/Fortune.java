package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StatPatterns;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.regex.Pattern;

import static io.github.maltenn.skyblockultimate.features.garden.FortuneSnapshot.*;

@RegisterFeature(id = "garden.fortune", enabledByDefault = true)
public final class Fortune implements Feature {
    private static final String ID = "garden.fortune";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".menu_panel", true);
    public static final Setting<Boolean> ADVICE = Setting.toggle(ID + ".advice", true);
    public static final Setting<Boolean> TURBO = Setting.toggle(ID + ".turbo", true);
    public static final Setting<String> PREFER = Setting.choice(ID + ".prefer", "auto", "auto", "tab", "menu");
    public static final Setting<Long> STEP = Setting.wholeNumber(ID + ".change_step", 1, 1, 100);
    static final ValueKey<Long> TOTAL = ValueKey.of(ID, Long.class);
    static final ValueKey<String> CROP = ValueKey.of(ID + "_crop", String.class);
    static final ValueKey<String> SOURCE = ValueKey.of(ID + "_source", String.class);
    static final ValueKey<Long> AGE = ValueKey.of(ID + "_age", Long.class);
    static final ValueKey<Double> UNIVERSAL = ValueKey.of(ID + "_universal", Double.class);
    static final ValueKey<Long> PENALTY = ValueKey.of(ID + "_pest_penalty", Long.class);
    static final ValueKey<Double> OTHER = ValueKey.of(ID + "_other", Double.class);
    static final ValueKey<String> NEXT = ValueKey.of(ID + "_next", String.class);
    static final ValueKey<Double> PER = ValueKey.of(ID + "_next_coins_per", Double.class);
    static final ValueKey<FortuneCards.Card> CARD = ValueKey.of(ID + "_card", FortuneCards.Card.class);
    static final Map<String, ValueKey<Double>> CROPS = cropKeys();
    private static final ValueKey<String> PET = ValueKey.of("pet.name", String.class);
    private static final ValueKey<Double> COST = ValueKey.of("garden.plot_next_cost", Double.class);
    private static final ValueKey<Long> COMPOST = ValueKey.of("garden.plot_next_compost", Long.class);
    static final List<ValueKey<SkyblockItem>> ARMOR = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);
    private static final List<String> PLACES = List.of("Helmet", "Chestplate", "Leggings", "Boots");
    private static final Id CHANGED = Id.of(ID + "_changed");
    private static final Id CUT = Id.of(ID + "_penalty");

    private static Map<String, ValueKey<Double>> cropKeys() {
        var keys = new HashMap<String, ValueKey<Double>>();
        for (String crop : FortuneRead.CROPS) keys.put(crop, ValueKey.of(ID + "." + FortuneRead.id(crop), Double.class));
        return Map.copyOf(keys);
    }

    private FeatureContext ctx;
    private Values values;
    private Settings settings;
    private Prices prices;
    private InstantSource clock;
    private Triggers triggers;
    private Tracker tracker;
    private FortuneBook book;
    private Menu open;
    private Optional<TabWidget> lastStats = Optional.empty();
    private Element panel, hover;
    private Subscription expiry, hide;
    private final Map<String, ValuePublisher<Double>> crops = new HashMap<>();
    private ValuePublisher<Long> total, age, penalty;
    private ValuePublisher<String> crop, source, next;
    private ValuePublisher<Double> universal, other, per;
    private ValuePublisher<FortuneCards.Card> card;
    private Gear tool, armor;
    /** The last held item's Fortune lines and what they gave. */
    private List<String> gearLines = List.of();
    private Gear gear = Gear.EMPTY;
    private FortuneParts gearParts = FortuneParts.NONE, wornParts = FortuneParts.NONE;
    /** What better reforges and gems would add to the tool and the armor, until one of them or a price changes. */
    private List<FortuneAdvice.Candidate> toolAdvice = List.of(), armorAdvice = List.of();
    private OptionalDouble brass = OptionalDouble.empty();
    private Pattern gearPattern;
    private String previousCrop, lastFarmed;
    /** The held tool's crop and the second at the last refresh. */
    private String heldCrop;
    private long refreshed;
    private Double previous;
    private int lastPenalty;
    private long fired;
    private boolean identified;
    private ValuePublisher<CropMedals> medalsOut;
    private CropMedals medals = new CropMedals(Map.of());
    /** Menus read before the profile id came. They belong to the profile it names. */
    private record Early(Menu menu, String pet, long time) {}
    private final List<Early> early = new ArrayList<>();

    @Override public void activate(FeatureContext context) {
        if (context.gameContext().island().map(Islands::id).orElse("").equals("garden")) GardenReadings.PLOTS.join(context);
        ctx = context;
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        prices = ctx.service(Prices.class);
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        total = publish(TOTAL);
        crop = publish(CROP);
        source = publish(SOURCE);
        age = publish(AGE);
        universal = publish(UNIVERSAL);
        penalty = publish(PENALTY);
        other = publish(OTHER);
        next = publish(NEXT);
        per = publish(PER);
        card = publish(CARD);
        medalsOut = publish(CropMedals.KEY);
        CROPS.forEach((name, key) -> crops.put(name, publish(key)));
        for (var option : List.of(HUD, PANEL, ADVICE, TURBO, PREFER, STEP)) {
            settings.get(option);
            ctx.own(settings.onChange(option, ignored -> refresh()));
        }
        ctx.own(ctx.service(Hud.class).add(widget()));
        var panels = ctx.service(MenuPanels.class);
        ctx.own(panels.add(ctx.featureId(), contents ->
                open != null && open.equals(contents.menu().orElse(null)) ? panel : Element.EMPTY));
        ctx.own(panels.addHover(ctx.featureId(), (menu, item, shift) ->
                menu.equals(open) && FortuneRead.matches(FortunePatterns.STATS, item.name()) ? hover : Element.EMPTY));

        ctx.own(ctx.service(Tooltips.class).add(ctx.featureId(), item -> {
            var wasted = turbo(item);
            return wasted.isEmpty() ? List.of() : wasted.stream()
                    .map(book -> new TooltipLine(book.title() + " " + book.text(), TooltipLine.YELLOW)).toList();
        }));

        early.clear();
        price();
        load();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            boolean waiting = !early.isEmpty();
            load();
            // The page may still be open: its panel stays.
            if (waiting) menu(ctx.service(SkyblockState.class).menu());
            // The widget came before the id and does not repeat itself.
            tab(ctx.service(SkyblockState.class).tabList().widget("Stats"));
            refresh();
        }));
        ctx.own(values.observe(ContestRewards.BEST, ignored -> {
            medals();
            refresh();
        }));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        ctx.on(ServerChanged.class, ignored -> reset());
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, item -> {
            Gear next = gear(item);
            String crop = held();
            // A crop counter moves many times a second. Only the age of the reading follows from that.
            boolean same = next.equals(tool) && crop.equals(heldCrop) && now() == refreshed;
            tool = next;
            if (!same) refresh();
        }));
        for (var key : ARMOR) ctx.own(values.observe(key, ignored -> {
            armor = worn();
            refresh();
        }));
        ctx.own(values.observe(Pests.ALIVE, ignored -> {
            // Pests can precede Stats in the same tab update. Use its new chance before the notice.
            var stats = ctx.service(SkyblockState.class).tabList().widget("Stats");
            if (garden() && !stats.equals(lastStats)) tab(stats);
            refresh();
        }));
        for (var key : List.of(FarmingRate.CROP, FarmingRate.CROP_ICON, PlotBorders.UNLOCKED,
                VacuumTracker.BONUS, PET, COST, COMPOST)) ctx.own(values.observe(key, ignored -> refresh()));
        ctx.on(PricesUpdated.class, ignored -> {
            price();
            refresh();
        });
        ctx.on(MenuChanged.class, event -> menu(event.menu()));
        menu(ctx.service(SkyblockState.class).menu());
        GardenTab.watch(ctx, "Stats", widget -> {
            tab(widget);
            refresh();
        });
    }

    private void medals() {
        medals = CropMedals.of(book.brackets(), values.get(ContestRewards.BEST).map(CropMedals::best).orElse(Map.of()));
        if (medals.best().isEmpty()) medalsOut.clear();
        else medalsOut.set(medals);
    }

    private List<TurboCrop> turbo(SkyblockItem item) {
        return medals.best().isEmpty() || !settings.get(TURBO) ? List.of() : TurboCrop.wasted(item, medals);
    }

    private void price() {
        brass = VisitorQuote.best(prices, VisitorQuote.Fees.of(values)).map(best -> OptionalDouble.of(best.rate())).orElse(OptionalDouble.empty());
        gearLines = List.of();
        gearPattern = null;
        tool = gear(values.get(SkyblockValues.HELD_ITEM));
        armor = worn();
    }

    private void tab(Optional<TabWidget> widget) {
        lastStats = widget;
        if (expiry != null) expiry.close();
        expiry = null;
        book.clearTab();
        if (!garden() || widget.isEmpty()) return;
        var read = FortuneRead.tab(widget.get().lines(), now());
        book.accept(read);
        if (identified) book.saveChance(tracker);
        // Unchanged lines are not posted again, but they are still what the game shows.
        if (!read.stats().isEmpty()) expiry = ctx.scheduler().after(20 * (FortuneBook.FRESH - 1), () -> {
            tab(ctx.service(SkyblockState.class).tabList().widget("Stats"));
            refresh();
        });
    }

    static HudWidget widget() {
        return HudWidget.builder("garden.fortune").name("Fortune").hiddenByDefault().settings(ID)
                .placement(Placement.below(Id.of("garden.hud"), 4))
                .show(Show.WHEN_ACTIVE).activity(TOTAL).happening(v -> v.get(CARD).isPresent())
                .content(v -> FortuneCards.hud(v.get(CARD).orElse(null),
                        v.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("garden"),
                        v.get(HudWidget.EXPANDED).orElse(true)))
                .preview(SkyblockValues.ISLAND, "garden").preview(CARD, FortuneCards.PREVIEW).build();
    }

    private <T> ValuePublisher<T> publish(ValueKey<T> key) {
        return ctx.own(values.publish(key));
    }

    private static <T> void set(ValuePublisher<T> publisher, T value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private long now() { return clock.instant().getEpochSecond(); }
    private boolean garden() { return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("garden"); }

    private void load() {
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        book = identified ? FortuneBook.restore(tracker) : new FortuneBook();
        if (identified && !early.isEmpty()) {
            for (Early read : early) book.read(read.menu(), read.pet(), read.time());
            book.save(tracker);
        }
        early.clear();
        medals();
        reset();
    }

    private void reset() {
        if (expiry != null) expiry.close();
        expiry = null;
        book.clearTab();
        open = null;
        lastFarmed = "";
        previous = null;
        lastPenalty = -1;
        fired = -1;
        tool = gear(values.get(SkyblockValues.HELD_ITEM));
        armor = worn();
        refresh();
        previous = null;
        lastPenalty = -1;
    }

    /** What the held item gives. Its counter changes with every harvest, its Fortune lines do not. */
    private Gear gear(Optional<SkyblockItem> held) {
        if (held.isEmpty()) return Gear.EMPTY;
        var expression = StatPatterns.STAT.compiled();
        var lore = held.get().lore();
        int known = 0;
        boolean same = expression == gearPattern;
        for (String line : lore) {
            if (!line.contains(" Fortune:")) continue;
            same &= known < gearLines.size() && gearLines.get(known).equals(line);
            known++;
        }
        if (!same || known != gearLines.size()) {
            gearPattern = expression;
            gearLines = lore.stream().filter(line -> line.contains(" Fortune:")).toList();
            gear = FortuneRead.gear(gearLines);
            gearParts = gearLines.isEmpty() ? FortuneParts.NONE : FortuneParts.of(held.get());
            toolAdvice = gearLines.isEmpty() || FarmingRate.crop(held.get()).isEmpty() ? List.of()
                    : FortuneParts.advice(held.get(), "Tool", "FARMING_TOOL", prices);
        }
        return gear;
    }

    private Gear worn() {
        Map<String, Double> stats = null;
        wornParts = FortuneParts.NONE;
        var options = new ArrayList<FortuneAdvice.Candidate>();
        for (var key : ARMOR) {
            var piece = values.get(key);
            if (piece.isEmpty()) continue;
            if (stats == null) stats = new HashMap<>();
            FortuneRead.addGear(stats, piece.get().lore());
            // Only a piece that already gives Farming Fortune is worn for it.
            if (piece.get().lore().stream().noneMatch(line -> line.contains("Farming Fortune:"))) continue;
            wornParts = wornParts.plus(FortuneParts.of(piece.get()));
            options.addAll(FortuneParts.advice(piece.get(), PLACES.get(ARMOR.indexOf(key)), "ARMOR", prices));
        }
        armorAdvice = List.copyOf(options);
        return stats == null ? null : new Gear(stats);
    }

    private void menu(Optional<Menu> screen) {
        open = null;
        if (screen.isPresent() && book.read(screen.get(), values.get(PET).orElse(""), now())) {
            if (screen.get().type().equals("equipment_and_stats")) open = screen.get();
            if (identified) book.save(tracker);
            else {
                early.add(new Early(screen.get(), values.get(PET).orElse(""), now()));
                if (early.size() > 20) early.removeFirst();
            }
            medals();
            refresh();
        }
    }

    private String held() {
        var held = values.get(SkyblockValues.HELD_ITEM).flatMap(FarmingRate::crop);
        if (held.isEmpty()) return "";
        String name = held.get().name();
        if (name.equals("Sunflower")) {
            int hour = SkyblockCalendar.at(clock.instant()).hour();
            if (hour >= 18 || hour < 6) return "Moonflower";
        }
        return FortuneRead.canonical(name);
    }

    private List<FortuneAdvice.Candidate> advice(String crop) {
        if (!settings.get(ADVICE)) return List.of();
        var coins = values.get(COST);
        var options = new ArrayList<FortuneAdvice.Candidate>(toolAdvice);
        options.addAll(armorAdvice);
        FortuneAdvice.crop(crop, book.upgrade(crop), brass, values.get(GardenLevel.LEVEL).orElse(0L)).ifPresent(options::add);
        options.addAll(FortuneAdvice.rank(book.plot(), values.get(COMPOST).orElse(0L),
                coins.isPresent() ? OptionalDouble.of(coins.get()) : OptionalDouble.empty(),
                book.anita(), AnitaPlan.ticket(prices), AnitaPlan.ticketSale(prices, BazaarTax.points(values))));
        return FortuneAdvice.best(options);
    }

    private void refresh() {
        long time = now();
        boolean garden = garden();
        String farming = values.get(FarmingRate.CROP).map(FortuneRead::canonical).orElse("");
        if (garden && !farming.isEmpty()) lastFarmed = farming;
        heldCrop = held();
        refreshed = time;
        String current = farming.isEmpty() ? heldCrop : farming;
        String prefer = settings.get(PREFER);
        Total reading = null;
        for (var entry : crops.entrySet()) {
            Total result = book.trueFortune(entry.getKey(), time, prefer);
            if (entry.getKey().equals(current)) reading = result;
            set(entry.getValue(), result == null ? null : result.value());
        }
        set(universal, book.universal(time));
        set(total, reading == null ? null : Math.round(reading.value()));
        set(crop, reading == null ? null : current);
        String origin = reading == null ? null : reading.source() == Source.TAB ? "tab" : "menu";
        set(source, origin);
        set(age, reading == null ? null : reading.age());
        var pests = values.get(Pests.ALIVE);
        int cut = garden ? book.penaltyPercent(pests.orElse(0L)) : 0;
        set(penalty, cut > 0 ? (long) cut : null);
        if (garden && pests.isPresent()) {
            if (lastPenalty == 0 && cut > 0) triggers.fire(CUT, Map.of("percent", (long) cut, "pests", pests.get()));
            lastPenalty = cut;
        }
        var live = new FortuneBook.Live(tool, armor, values.get(PET).orElse(""), values.get(PlotBorders.UNLOCKED).orElse(0L),
                garden ? values.get(VacuumTracker.BONUS).orElse(0L) : 0, gearParts, wornParts);
        var breakdown = reading == null ? null : book.breakdown(current, reading, live);
        set(other, breakdown == null ? null : breakdown.other());
        var advice = advice(current.isEmpty() ? lastFarmed : current);
        var best = advice.isEmpty() ? null : advice.getFirst();
        set(next, best == null ? null : best.step());
        set(per, best == null || best.coins().isEmpty() ? null : best.per());
        changed(current, reading, origin);
        var wasted = values.get(SkyblockValues.HELD_ITEM).map(this::turbo).orElse(List.of());
        boolean recent = fired >= 0 && clock.millis() - fired < 10_000 && !lastFarmed.isEmpty();
        if (garden && settings.get(HUD) && (!farming.isEmpty() || recent && reading != null)) {
            String icon = values.get(FarmingRate.CROP_ICON).orElseGet(() -> icon(current));
            card.set(new FortuneCards.Card(icon, reading, cut, breakdown, advice, wasted));
        } else card.clear();

        panel = hover = Element.EMPTY;
        if (open != null && settings.get(PANEL)) {
            String focus = current.isEmpty() ? lastFarmed : current;
            panel = FortuneCards.panel(book.menu(), focus);
            var saved = FortuneBook.total(book.menu(), focus, time);
            if (saved != null) hover = FortuneCards.hover(focus, new FortuneCards.Card(icon(focus), saved, cut,
                    book.breakdown(focus, saved, live), advice, wasted));
        }
    }

    private static String icon(String crop) {
        for (var type : FarmingRate.TOOLS.values()) {
            if (FortuneRead.canonical(type.name()).equals(crop)) return type.icon();
        }
        return "blue_orchid";
    }

    private void changed(String current, Total reading, String origin) {
        if (reading != null && previous != null && current.equals(previousCrop)) {
            double delta = reading.value() - previous;
            if (Math.abs(delta) >= settings.get(STEP) && (fired < 0 || clock.millis() - fired >= 2000)) {
                fired = clock.millis();
                triggers.fire(CHANGED, Map.of("crop", current, "fortune", reading.value(), "delta", delta, "source", origin));
                if (hide != null) hide.close();
                hide = ctx.scheduler().after(200, this::refresh);
            }
        }
        previousCrop = current;
        previous = reading == null ? null : reading.value();
    }
}
