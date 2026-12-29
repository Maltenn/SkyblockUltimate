package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaGearRead.*;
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
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Function;

@RegisterFeature(id = "world.diana_gear")
public final class DianaGear implements Feature {
    private static final String PREFIX = "world.diana_gear.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> SOURCES = Setting.toggle(PREFIX + "sources", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", false);
    public static final Setting<Boolean> ALWAYS = Setting.toggle(PREFIX + "always", false);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 5, 1, 9).onlyIf(PANEL);
    public static final Setting<String> SORT = Setting.choice(PREFIX + "sort", "value", "value", "gain", "price");
    public static final Setting<Long> MAX = Setting.wholeNumber(PREFIX + "max_price", 0, 0, 1000000);
    public static final Setting<String> HIDE = Setting.text(PREFIX + "hide", "");
    public static final Setting<Long> STALE = Setting.wholeNumber(PREFIX + "stale_hours", 72, 1, 720);

    static final ValueKey<AttributeLevels> ATTR = ValueKey.of("foraging.attr_table", AttributeLevels.class);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of("diana.ritual_active", Boolean.class);
    static final ValueKey<DianaGearCard> CARD = ValueKey.of("diana.gear_card", DianaGearCard.class);
    static final ValueKey<String> NEXT = ValueKey.of("diana.gear_next", String.class);
    static final ValueKey<Long> UNKNOWN = ValueKey.of("diana.gear_unknown", Long.class);
    static final ValueKey<Long> MISSING = ValueKey.of("diana.gear_missing", Long.class);
    static final ValueKey<Long> MYTHOS = ValueKey.of("diana.gear_mythos", Long.class);
    static final ValueKey<Long> COST = ValueKey.of("diana.gear_next_cost", Long.class);
    static final ValueKey<Double> GAIN = ValueKey.of("diana.gear_next_gain", Double.class);
    static final Id UPGRADED = Id.of("diana.gear_upgraded");
    private static final ValueKey<Long> MP = ValueKey.of("accessory.magical_power", Long.class);
    private static final ValueKey<Long> LEVEL = ValueKey.of("pet.level", Long.class);
    private static final ValueKey<String> ITEM = ValueKey.of("pet.item", String.class);
    private static final ValueKey<Double> CROWN = ValueKey.of("diana.crown_magic_find", Double.class);
    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);

    private FeatureContext ctx;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Tracker tracker;
    private final DianaArmor armor = new DianaArmor();
    private DianaGearBook book;
    private DianaBlade blade = new DianaBlade();
    private DianaPetRules rules = new DianaPetRules();
    private DianaSources sources = new DianaSources();
    private DianaHunter hunter;
    private DianaRateBook rates;
    private boolean identified;
    private ValuePublisher<String> next;
    private ValuePublisher<Long> unknown, missing, mythos, cost;
    private ValuePublisher<Double> gain;
    private ValuePublisher<DianaGearCard> card;
    /** What the last refresh worked out. The panel and the cards wait until a menu asks for them. */
    private record Advice(DianaGearPlan plan, DianaGearMath math, AttributeLevels attrs, Set<String> hide, long at) {}
    private Advice waiting;
    private boolean loading;
    private boolean spade;
    private record Carried(SkyblockItem item, Piece piece, String key) {}
    /** One reading per inventory slot. Most snapshots repeat the same items, and a warp starts over. */
    private final Map<Integer, Carried> carried = new HashMap<>();
    private Element panel = Element.EMPTY;
    private final Map<String, Element> hovers = new HashMap<>();
    private final Set<String> pages = new HashSet<>();
    private MenuContents previous;
    private Subscription pending;

    @Override public void activate(FeatureContext context) {
        ctx = context;
        hunter = new DianaHunter(ctx, this::refresh);
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        clock = ctx.service(InstantSource.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        rates = new DianaRateBook(values, settings, ctx.service(Trackers.class).tracker(DianaRates.TRACKER));
        next = output(NEXT);
        unknown = output(UNKNOWN);
        missing = output(MISSING);
        mythos = output(MYTHOS);
        cost = output(COST);
        gain = output(GAIN);
        card = output(CARD);
        for (var setting : List.of(PANEL, HOVER, SOURCES, HUD, ALWAYS, ROWS, SORT, MAX, HIDE, STALE)) {
            settings.get(setting);
            ctx.own(settings.onChange(setting, ignored -> refresh()));
        }
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder("world.diana_gear").hiddenByDefault()
                .name("Diana gear").placement(Placement.below(Id.of("world.diana_rates"), 4))
                .happening(r -> r.get(CARD).isPresent() && !r.get(HudWidget.EXPANDED).orElse(false))
                .content(r -> r.get(HudWidget.EXPANDED).orElse(false) ? Element.EMPTY
                        : r.get(CARD).map(DianaGearCard::render).orElse(Element.EMPTY))
                .preview(CARD, new DianaGearCard("Golden Fleece", "+12.4% · 15M")).build()));
        var panels = ctx.service(MenuPanels.class);
        ctx.own(panels.add(ctx.featureId(), this::contents));
        ctx.own(panels.addHover(ctx.featureId(), (menu, item, shift) -> settings.get(HOVER) && visible()
                ? hover(menu, item)
                : Element.EMPTY));
        ctx.own(this::cancel);
        load();
        ctx.own(values.observe(DianaRates.TIER, tier -> {
            if (tier.isPresent()) return;
            rates.load(clock.millis());
            refresh();
        }));
        for (var setting : List.of(DianaRates.TRACKING, DianaRates.BURROW, DianaRates.MF))
            ctx.own(settings.onChange(setting, ignored -> refresh()));
        ctx.own(settings.onChange(DianaRates.GRIFFIN, ignored -> refresh()));
        ctx.on(TabWidgetChanged.class, e -> {
            if (e.name().equals("Stats")) e.widget().ifPresent(this::stats);
        });
        ctx.on(MenuChanged.class, e -> e.menu().ifPresent(this::stats));
        var state = ctx.service(SkyblockState.class);
        state.menu().ifPresent(this::stats);
        state.tabList().widget("Stats").ifPresent(this::stats);
        for (var key : List.of(SkyblockValues.PROFILE_ID, SkyblockValues.PROFILE, SkyblockValues.ALPHA))
            ctx.own(values.observe(key, ignored -> load()));
        ctx.on(ServerChanged.class, ignored -> reset());
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        for (var key : List.of(ACTIVE, DianaCreatures.RITUAL, DianaCreatures.SPADE, DianaRates.FIND,
                DianaRates.TOTAL, DianaRates.TIER, ATTR, MP, CROWN, LEVEL, ITEM, DianaCreatures.GRIFFIN,
                DianaCreatures.PET, DianaCreatures.RARITY))
            ctx.own(values.observe(key, ignored -> refresh()));
        for (var key : ARMOR) ctx.own(values.observe(key, item -> {
            if (inRift()) return;
            String slot = SLOTS.get(ARMOR.indexOf(key));
            armor.wear(slot, item.orElse(null));
            if (item.isPresent()) read(slot, piece(item.get()));
            else book.forget(slot);
            changed();
        }));
        for (var slot : SLOTS.subList(4, 8)) {
            ctx.own(values.observe(equipmentKey(slot), value -> value.ifPresent(name -> equipmentName(slot, name))));
        }
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, value -> {
            value.ifPresent(this::held);
            boolean now = DianaCreatures.holdsSpade(values);
            if (now != spade) {
                spade = now;
                refresh();
            }
        }));
        ctx.on(InventorySnapshot.class, snapshot -> {
            if (inRift()) return;
            boolean update = false;
            Set<String> current = new HashSet<>();
            for (var slot : snapshot.slots().entrySet()) if (relevant(slot.getValue())) {
                var seen = carried.get(slot.getKey());
                if (seen == null || !seen.item.equals(slot.getValue())) {
                    var read = piece(slot.getValue());
                    seen = new Carried(slot.getValue(), read, "carried/" + read.identity());
                    carried.put(slot.getKey(), seen);
                }
                var p = seen.piece;
                String key = seen.key;
                current.add(key);
                if (!p.equals(book.get(key))) {
                    read(key, p);
                    update = true;
                }
            }
            if (book.retainCarried(current) || update) changed();
        });
        ctx.on(PricesUpdated.class, ignored -> refresh());
        ctx.on(MenuChanged.class, event -> {
            if (event.menu().isEmpty()) {
                previous = null;
                sources.closed();
                return;
            }
            var facts = facts(event.menu().get());
            // The perks are the same everywhere, the stats are not.
            if (inRift()) facts.keySet().removeIf(key -> !key.startsWith("perk/"));
            else if (sources.read(event.menu().get(), facts) && identified) sources.save(tracker);
            if (facts.isEmpty()) return;
            facts.forEach((key, amount) -> read("flat/" + key, new Piece("SOURCE", key, amount,
                    null, -1, -1, -1, -1, "")));
            changed();
        });
    }

    private <T> ValuePublisher<T> output(ValueKey<T> key) { return ctx.own(values.publish(key)); }

    private void cancel() {
        if (pending != null) pending.close();
        pending = null;
        previous = null;
        pages.clear();
        sources.closed();
    }

    private void reset() {
        cancel();
        book.resetSession();
        refresh();
    }

    private static ValueKey<String> equipmentKey(String slot) {
        return ValueKey.of("items.equipment_" + slot, String.class);
    }

    /** The Rift has its own armor, equipment and inventory. Nothing there says what is worn outside. */
    private boolean inRift() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("the_rift");
    }

    /** One save and one plan, however many pieces are known already. */
    private void load() {
        loading = true;
        try {
            restore();
        } finally {
            loading = false;
        }
        changed();
    }

    private void restore() {
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        book = identified ? DianaGearBook.load(tracker) : new DianaGearBook();
        blade = identified ? DianaBlade.load(tracker) : new DianaBlade();
        rules = identified ? DianaPetRules.load(tracker) : new DianaPetRules();
        sources = identified ? DianaSources.load(tracker) : new DianaSources();
        reset();
        rates.load(clock.millis());
        armor.clear();
        if (!inRift()) for (var key : ARMOR) values.get(key).ifPresent(i -> {
            armor.wear(SLOTS.get(ARMOR.indexOf(key)), i);
            read(SLOTS.get(ARMOR.indexOf(key)), piece(i));
        });
        // These names can arrive before the profile does.
        for (var slot : SLOTS.subList(4, 8))
            values.get(equipmentKey(slot)).ifPresent(name -> equipmentName(slot, name));
        values.get(SkyblockValues.HELD_ITEM).ifPresent(this::held);
    }

    private void read(String key, Piece p) {
        if (book.read(key, p, clock.millis()))
            ctx.service(Triggers.class).fire(UPGRADED, Map.of("slot", key, "item", p.id()));
    }

    private void held(SkyblockItem item) {
        if (!relevant(item) || inRift()) return;
        Piece p = piece(item);
        read(p.blade() ? "weapon" : "carried/" + p.identity(), p);
        if (p.blade() && blade.read(item) && identified) blade.save(tracker);
        changed();
    }

    private void equipmentName(String slot, String name) {
        if (inRift() || book.get(slot) != null && book.get(slot).name().equals(name)) return;
        armor.wear(slot, null);
        Piece p = book.entries().stream().map(DianaGearBook.Seen::piece).filter(i -> i.name().equals(name))
                .findFirst().orElseGet(() -> Piece.named(name.equals("Empty") ? "EMPTY" : "UNKNOWN", name));
        read(slot, p);
        changed();
    }

    private void changed() {
        if (loading) return;
        if (identified) book.save(tracker);
        refresh();
    }

    private boolean active() {
        return values.get(ACTIVE).or(() -> values.get(DianaCreatures.RITUAL)).orElse(false);
    }

    private boolean visible() { return active() && hunts() || settings.get(ALWAYS); }

    /** Somebody without a Griffin or a spade has no use for Diana advice in every menu. */
    private boolean hunts() {
        return hunter.present() || book.get("griffin") != null || book.entries().stream()
                .anyMatch(e -> e.piece().id().startsWith("GRIFFIN;") || e.piece().id().endsWith("_SPADE"));
    }

    // MenuPanels supplies full item data during layout. Defer all analysis until the next tick.
    private Element contents(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null) return Element.EMPTY;
        if (!equipment(menu) && !menu.type().equals("pets") && !menu.type().equals("wardrobe") && !DianaPetRules.menu(menu)
                && !menu.title().contains("Equipment Sets")
                && !DianaGearPatterns.STORAGE.compiled().matcher(menu.title()).matches()) {
            return shown(menu);
        }
        if (!contents.equals(previous)) {
            previous = contents;
            if (pending == null) pending = ctx.scheduler().after(1, () -> {
                pending = null;
                if (previous != null) scan(previous);
            });
        }
        return shown(menu);
    }

    private Element shown(Menu menu) {
        if (!settings.get(PANEL)) return Element.EMPTY;
        // Who opens the page of Magic Find asks for it, Diana or not. Every menu comes by here, so its title goes first.
        if (!visible()) return menu.title().contains("Magic Find") && settings.get(SOURCES) && !inRift()
                ? sources.anyDay(menu, hidden(), this::price) : Element.EMPTY;
        if (DianaPetRules.menu(menu)) return rules.panel(math());
        if (!panel(menu)) return Element.EMPTY;
        if (settings.get(SOURCES) && !inRift()) {
            var missing = sources.panel(menu, hidden(), this::price);
            if (missing != Element.EMPTY) return missing;
        }
        build();
        return panel;
    }

    private void scan(MenuContents contents) {
        if (inRift()) return;
        var menu = contents.menu().orElseThrow();
        if (DianaPetRules.menu(menu)) {
            if (!rules.read(menu)) return;
            if (identified) rules.save(tracker);
            refresh();
            return;
        }
        boolean pets = menu.type().equals("pets");
        boolean worn = equipment(menu);
        var seenSlots = new HashSet<String>();
        boolean update = false;
        for (var item : contents.items()) {
            String slot = slot(item);
            if (worn && SLOTS.contains(slot)) {
                seenSlots.add(slot);
                armor.wear(slot, item);
                read(slot, piece(item));
            } else if (relevant(item)) {
                Piece p = piece(item);
                read((pets ? "pet/" : "storage/") + p.identity(), p);
                if (pets && p.id().startsWith("GRIFFIN;")) {
                    var old = book.get("griffin");
                    if (old == null || old.id().compareTo(p.id()) < 0
                            || old.id().equals(p.id()) && old.level() <= p.level()) {
                        // Until all pets were seen once, a better Griffin is one we had not read yet.
                        if (book.get("petsComplete") == null) book.read("griffin", p, clock.millis());
                        else read("griffin", p);
                    }
                }
            } else continue;
            update = true;
        }
        if (worn && menu.items().stream().anyMatch(i -> i.slot() >= menu.slots() - 9)) {
            for (String slot : SLOTS) if (!seenSlots.contains(slot) && (SLOTS.indexOf(slot) < 4
                    ? values.get(ARMOR.get(SLOTS.indexOf(slot))).isEmpty()
                    : values.get(equipmentKey(slot)).orElse("").equals("Empty"))) {
                read(slot, Piece.named("EMPTY", "Empty"));
                update = true;
            }
        }
        if (pets && !menu.title().contains(":") && contents.items().stream().anyMatch(i -> i.pet().isPresent())) {
            String page = menu.titleDetail().orElse("1/1");
            int slash = page.indexOf('/');
            if (slash > 0) {
                pages.add(page);
                String total = page.substring(slash + 1);
                long count = pages.stream().filter(s -> s.endsWith("/" + total)).count();
                if (Long.toString(count).equals(total)) {
                    read("petsComplete", Piece.named("PETS", "Pets"));
                    update = true;
                }
            }
        }
        if (update) changed();
    }

    private static <T> void set(ValuePublisher<T> out, T value) {
        if (value == null) out.clear();
        else out.set(value);
    }

    /** The odds always know a Griffin while they run, if only an assumed one. */
    private boolean ratesOff() { return values.get(DianaRates.TIER).isEmpty(); }

    private void stats(TabWidget widget) {
        if (ratesOff() && rates.read(widget.lines(), true, clock.millis())) refresh();
    }

    private void stats(Menu menu) {
        if (ratesOff() && rates.menu(menu, clock.millis())) refresh();
    }

    private DianaGearMath math() {
        if (ratesOff()) {
            var own = rates.inputs();
            return new DianaGearMath(own.mf(), own.tracking(), own.griffin());
        }
        return new DianaGearMath(values.get(DianaRates.FIND).orElse(null), values.get(DianaRates.TOTAL).orElse(null),
                values.get(DianaRates.TIER).flatMap(DianaRateInputs::rarity).orElse(null));
    }

    /** The Bazaar sells today's Looting under another id, and the old one has no orders. Source: SBO ItemPrices.kt. */
    static Optional<CraftQuote> quote(Function<String, Optional<CraftQuote>> quotes, String id) {
        return id.equals("ENCHANTMENT_LOOTING_7") ? quotes.apply("ENCHANTMENT_LOOTING_NEW_7").or(() -> quotes.apply(id))
                : quotes.apply(id);
    }

    private Set<String> hidden() {
        return new HashSet<>(Arrays.asList(DianaGearPatterns.IDS.split(settings.get(HIDE).toUpperCase(Locale.ROOT))));
    }

    /** What it costs on the market, nothing on a profile that cannot buy there. */
    private Optional<CraftQuote> price(String id) {
        return ctx.service(Prices.class).valuation() == Valuation.NPC ? Optional.empty()
                : quote(ctx.service(CraftCosts.class)::quote, id);
    }

    private void refresh() {
        if (loading) return;
        var math = math();
        var attrs = values.get(ATTR).orElse(null);
        var hide = hidden();
        var options = new DianaGearPlan.Options(ctx.service(Prices.class).valuation(), settings.get(SORT),
                settings.get(MAX), hide);
        var costs = ctx.service(CraftCosts.class);
        var plan = DianaGearPlan.build(book, math, attrs, options, id -> quote(costs::quote, id));
        var first = plan.rows().isEmpty() ? null : plan.rows().getFirst();
        set(next, first == null ? null : first.name());
        set(cost, first == null ? null : first.cost());
        set(gain, first == null ? null : first.percent());
        missing.set((long) plan.rows().size());
        unknown.set(plan.unknown());
        set(mythos, book.mythos());
        boolean show = settings.get(HUD) && active() && DianaCreatures.holdsSpade(values)
                && values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("hub");
        set(card, show && first != null ? DianaGearCard.of(first) : null);
        waiting = new Advice(plan, math, attrs, hide, clock.millis());
    }

    /** Everything these read refreshes the advice when it changes, so building late shows the same. */
    private void build() {
        if (waiting == null) return;
        var plan = waiting.plan;
        var math = waiting.math;
        var attrs = waiting.attrs;
        var hide = waiting.hide;
        long now = waiting.at;
        waiting = null;
        long oldest = attrs == null ? Long.MAX_VALUE : attrs.readAtMillis();
        oldest = Math.min(oldest, book.oldestInUse());
        String age = oldest == Long.MAX_VALUE ? "" : DianaRateCard.age(now, oldest);
        if (now - oldest > settings.get(STALE) * 3600000L) age += " · old";
        var cloak = book.worn("cloak");
        var helmet = book.worn("helmet");
        String note = "";
        if (cloak != null && cloak.mythos() && book.mythos() != null && !book.owns("GOLDEN_FLEECE")
                && !cloak.id().equals("UNKNOWN") && !hide.contains("GOLDEN_FLEECE") && (cloak.mf() == null || cloak.tracking() == null))
            note = "Golden Fleece not compared: Mythos set drops from " + book.mythos() + " to " + (book.mythos() - 1);
        if (note.isEmpty() && cloak != null && !cloak.id().equals("EMPTY") && !book.owns("GOLDEN_FLEECE")
                && !cloak.id().equals("UNKNOWN") && !hide.contains("GOLDEN_FLEECE") && (cloak.mf() == null || cloak.tracking() == null))
            note = "Golden Fleece not compared: cloak bonus not read";
        if (note.isEmpty() && helmet != null && !helmet.id().equals("EMPTY") && !book.owns("CROWN_OF_GREED")
                && !helmet.id().equals("UNKNOWN") && !hide.contains("CROWN_OF_GREED") && (helmet.mf() == null || helmet.tracking() == null))
            note = "Crown of Greed not ranked: your helmet's bonus is unknown";
        boolean npc = ctx.service(Prices.class).valuation() == Valuation.NPC;
        var steps = blade.steps(plan.rows().stream().noneMatch(r -> r.id().equals("ENCHANTMENT_LOOTING_7")),
                this::price);
        panel = DianaGearCard.panel(plan, math, settings.get(ROWS).intValue(), age, List.of(note, rules.hint(),
                settings.get(SOURCES) ? sources.hint(hide) : "",
                steps.isEmpty() ? "" : "Blade: " + steps.size() + " enchantments to add, hover it to see them"));
        hovers.clear();
        for (var entry : book.entries()) {
            Piece p = entry.piece();
            if (p.id().equals("SOURCE")) {
                if (p.name().startsWith("perk/") && p.mf() > 0) {
                    String name = p.name().substring(5);
                    String id = switch (name) {
                        case "Diana's Favor" -> "DIANAS_FAVOR";
                        case "Elusive Hunter" -> "ELUSIVE_HUNTER";
                        default -> "";
                    };
                    if (!id.isEmpty()) hovers.put(name, DianaGearCard.perk(name, id, p.mf().intValue()));
                } else if (p.mf() > 0) hovers.put(p.name(), Ui.card("Diana gear",
                        Ui.row("Flat Bonuses", "+" + DianaGearCard.number(p.mf()))));
                continue;
            }
            String slot = DianaGearTable.DATA.containsKey(p.id()) ? DianaGearTable.DATA.get(p.id()).getFirst().slot()
                    : p.id().startsWith("GRIFFIN;") ? "griffin" : "";
            if (slot.equals("pet")) slot = "griffin";
            for (String s : SLOTS) if (p.equals(book.get(s))) slot = s;
            boolean stored = p.equals(book.get("storage/" + p.identity())) && !p.equals(book.get(slot));
            String state = stored ? "Owned, not worn" + DianaRateCard.age(now, entry.at()) : "";
            if (p.equals(book.get("carried/" + p.identity())) && !p.equals(book.get(slot)))
                state = "Carried";
            var hover = DianaGearCard.hover(p, slot, plan, state, values.get(MP).orElse(null),
                    book.source("Magic Find", p.name()), book.source("Tracking", p.name()),
                    slot.equals("helmet") && p.id().equals("CROWN_OF_AVARICE") && p.equals(book.get(slot))
                            ? values.get(CROWN).orElse(null) : null,
                    p.blade() && p.equals(book.get("weapon")) ? DianaBlade.rows(steps)
                            : p.equals(book.get(slot)) ? armor.rows(slot, this::price) : List.of());
            hovers.put(p.name(), hover);
            hovers.put(p.id(), hover);
            ctx.service(Prices.class).nameForId(p.id()).ifPresent(name -> hovers.putIfAbsent(name, hover));
        }
        if (attrs != null) attrs.byShard().forEach((id, level) -> {
            if (!DianaGearTable.DATA.containsKey(id)) return;
            Piece p = new Piece(id, level.name(), null, null, -1, -1, -1, level.level(), "");
            var view = DianaGearCard.hover(p, id, plan, level.enabled() ? "Level " + level.level() : "Disabled",
                    null, null, null, null, List.of());
            hovers.put(level.name(), view);
            hovers.put(id, view);
        });
        var activeTier = DianaRateInputs.active(values.get(DianaCreatures.GRIFFIN).orElse(null),
                values.get(DianaCreatures.PET).orElse(""), values.get(DianaCreatures.RARITY).orElse(null));
        if (activeTier.isPresent()) {
            String name = values.get(DianaCreatures.PET).orElse("Griffin");
            String id = "GRIFFIN;" + activeTier.get().ordinal();
            Piece p = new Piece(id, name, null, null, -1, -1, -1, values.get(LEVEL).orElse(-1L).intValue(),
                    values.get(ITEM).orElse(""));
            hovers.putIfAbsent(name, DianaGearCard.hover(p, "griffin", plan, "Active Griffin",
                    null, null, null, null, List.of()));
        }
    }

    private Element hover(Menu menu, MenuItem item) {
        build();
        var title = LineMatch.of(DianaGearPatterns.TITLE, menu.title());
        if (title != null) {
            var view = hovers.get(title.group(1) + "/" + sourceName(item));
            if (view != null) return view;
        }
        for (String line : item.lore()) {
            if (line.isBlank()) continue;
            var perk = DianaGearPatterns.PERK.compiled().matcher(line);
            if (perk.matches() && hovers.containsKey(perk.group(2))) return hovers.get(perk.group(2));
            if (hovers.containsKey(line)) return hovers.get(line);
        }
        return hovers.getOrDefault(item.name(), hovers.getOrDefault(item.skyblockId().orElse(""), Element.EMPTY));
    }
}
