package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Consumer;

@RegisterFeature(id = "combat.dragon_profit", islands = {"the_end", "combat_3"})
public final class DragonProfit implements Feature {
    public static final Setting<Boolean> CARD_ON = Setting.toggle("combat.dragon_profit.card", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("combat.dragon_profit.chat", true);
    public static final Setting<Boolean> COUNT_NO_EYES = Setting.toggle("combat.dragon_profit.count_no_eyes", true);
    public static final Setting<Boolean> ESSENCE = Setting.toggle("combat.dragon_profit.essence", true);
    public static final Setting<String> EYE_COST = Setting.choice("combat.dragon_profit.eye_cost", "sell", "sell", "buy");
    public static final Setting<Long> LOOT_SECONDS = Setting.wholeNumber("combat.dragon_profit.loot_seconds", 45, 15, 120);

    public static final ValueKey<Double> FIGHT_DAMAGE = ValueKey.of("dragon.fight_damage", Double.class);
    public static final ValueKey<Long> FIGHT_WEIGHT_MIN = ValueKey.of("dragon.fight_weight_min", Long.class);
    public static final ValueKey<Long> FIGHT_PLACE = ValueKey.of("dragon.fight_place", Long.class);
    public static final ValueKey<Long> FIGHT_WEIGHT = ValueKey.of("dragon.fight_weight", Long.class);
    public static final ValueKey<Long> FIGHT_EYE_COST = ValueKey.of("dragon.fight_eye_cost", Long.class);
    public static final ValueKey<Long> LAST_PLACE = ValueKey.of("dragon.last_place", Long.class);
    public static final ValueKey<Long> LAST_WEIGHT = ValueKey.of("dragon.last_weight", Long.class);
    public static final ValueKey<Double> LAST_DAMAGE = ValueKey.of("dragon.last_damage", Double.class);
    public static final ValueKey<Long> LAST_LOOT = ValueKey.of("dragon.last_loot", Long.class);
    public static final ValueKey<Long> LAST_EYE_COST = ValueKey.of("dragon.last_eye_cost", Long.class);
    public static final ValueKey<Long> LAST_PROFIT = ValueKey.of("dragon.last_profit", Long.class);
    public static final ValueKey<String> LAST_KIND = ValueKey.of("dragon.last_kind", String.class);
    public static final ValueKey<Long> PROFIT_SESSION = ValueKey.of("dragon.profit_session", Long.class);
    public static final ValueKey<Long> PROFIT_TOTAL = ValueKey.of("dragon.profit_total", Long.class);
    public static final ValueKey<Long> PROFIT_PER_FIGHT = ValueKey.of("dragon.profit_per_fight", Long.class);
    public static final ValueKey<Long> PROFIT_PER_HOUR = ValueKey.of("dragon.profit_per_hour", Long.class);
    public static final ValueKey<Long> PROFIT_FIGHTS = ValueKey.of("dragon.profit_fights", Long.class);
    public static final ValueKey<Long> PROFIT_EYES = ValueKey.of("dragon.profit_eyes", Long.class);
    public static final ValueKey<Long> BEST_WEIGHT = ValueKey.of("dragon.best_weight", Long.class);
    public static final ValueKey<Long> BEST_PLACE = ValueKey.of("dragon.best_place", Long.class);
    static final ValueKey<DragonCards.Card> CARD = ValueKey.of("dragon.card", DragonCards.Card.class);
    static final ValueKey<Boolean> RECENT = ValueKey.of("dragon.profit_recent", Boolean.class);

    private record History(Tracker tracker) implements DragonLedger.Store {
        public long total(String key) { return Math.round(tracker.total(key)); }
        public long session(String key) { return Math.round(tracker.session(key)); }
        public void add(String key, long amount) { tracker.add(key, amount); }
        public Optional<String> label(String key) { return tracker.label(key); }
        public void setLabel(String key, String value) { tracker.setLabel(key, value); }
    }

    private FeatureContext context;
    private SkyblockState state;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Recipes recipes;
    private final AreaTab areaTab = new AreaTab();
    private Prices prices;
    private Triggers triggers;
    private DragonLedger book;
    private Altar altar = new Altar();
    private boolean carriesEye;
    private long altarShown;
    private DragonFight fight;
    private DragonFight recent;
    private Instant hide;
    private List<DragonFight.Shown> damages = List.of();
    private ValuePublisher<DragonCards.Card> card;
    private ValuePublisher<Boolean> showing;
    private ValuePublisher<Double> damage;
    private ValuePublisher<Double> lastDamage;
    private ValuePublisher<String> lastKind;
    private final Map<ValueKey<Long>, ValuePublisher<Long>> numbers = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        state = context.service(SkyblockState.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        recipes = context.service(Recipes.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        Tracker tracker = context.service(Trackers.class).tracker(Id.of("dragon_profit"));
        book = new DragonLedger(new History(tracker));
        context.own(tracker.onReset(() -> {
            publishBook();
            refresh();
        }));
        card = context.own(values.publish(CARD));
        showing = context.own(values.publish(RECENT));
        damage = context.own(values.publish(FIGHT_DAMAGE));
        lastDamage = context.own(values.publish(LAST_DAMAGE));
        lastKind = context.own(values.publish(LAST_KIND));
        for (var key : List.of(FIGHT_WEIGHT_MIN, FIGHT_PLACE, FIGHT_WEIGHT, FIGHT_EYE_COST, LAST_PLACE, LAST_WEIGHT, LAST_LOOT,
                LAST_EYE_COST, LAST_PROFIT, PROFIT_SESSION, PROFIT_TOTAL, PROFIT_PER_FIGHT, PROFIT_PER_HOUR,
                PROFIT_FIGHTS, PROFIT_EYES, BEST_WEIGHT, BEST_PLACE))
            numbers.put(key, context.own(values.publish(key)));
        publishBook();
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.dragon_profit").hiddenByDefault()
                .name("hud.combat.dragon_profit").placement(Placement.below(Id.of("combat.end_protector"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD)
                .happening(v -> v.get(RECENT).orElse(false) || v.get(CARD).map(DragonCards.Card::live).orElse(false))
                .content(v -> v.get(CARD).map(c -> v.get(HudWidget.EXPANDED).orElse(false)
                        ? c.details() : c.content()).orElse(Element.EMPTY))
                .preview(CARD, DragonCards.preview()).build()));
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.ISLAND)) {
            context.own(values.observe(key, ignored -> restart()));
        }
        WarpMemory.onProfile(context, this::publishBook, this::restart);
        Zealots.onKill(context, () -> {
            if (fight == null || fight.down == null || fight.zealot) return;
            fight.zealot = true;
            refresh();
        });
        context.own(settings.onChange(CARD_ON, ignored -> refresh()));
        context.own(settings.onChange(LOOT_SECONDS, ignored -> poll()));
        listen(AreaBosses.EYE, m -> altar.total(m.number("eyes")));
        listen(DragonPatterns.MINE, m -> {
            if (fight != null && fight.down != null) finish(false);
            altar.mine(m.number("eyes"));
        });
        listen(DragonPatterns.OTHER, m -> altar.other(m.group("player"), m.number("eyes")));
        listen(DragonPatterns.RECOVERED, m -> altar.recovered());
        listen(AreaBosses.EGG, m -> {
            if (fight != null && fight.down == null) finish(true);
            altar.reset();
        });
        listen(AreaBosses.SPAWN, m -> spawn(DragonKind.of(m.group("kind")), false));
        listen(AreaBosses.DOWN, m -> down());
        listen(ProtectorPatterns.DOWN, m -> {
            if (fight != null && fight.down != null) finish(false);
        });
        listen(EndFightPatterns.DAMAGER, m -> {
            if (fight != null && fight.summary(clock.instant()) && fight.top == 0 && m.number("position") == 1)
                fight.top = parse(m.group("damage"));
        });
        listen(EndFightPatterns.YOUR_DAMAGE, this::summary);
        context.on(TabWidgetChanged.class, e -> e.widget().ifPresent(this::areaTab));
        context.on(SidebarChanged.class, e -> {
            if (fight != null && fight.down == null && inEnd()) sidebar(e.sidebar().lines());
        });
        context.on(ItemGained.class, e -> {
            if (fight == null || !inEnd()) return;
            String area = values.get(SkyblockValues.AREA).orElse("").strip();
            if (area.isEmpty() || area.equals("Dragon's Nest"))
                gain(e.id(), e.priceKey(), e.name(), e.count(), "pickup");
        });
        context.on(InventorySnapshot.class, e -> {
            boolean carries = false;
            for (var item : e.slots().values()) carries |= item.id().equals("SUMMONING_EYE");
            carriesEye = carries;
        });
        context.on(ChatReceived.class, this::sacks);
        context.scheduler().every(10, this::poll);
        context.own((Subscription) () -> finish(true));
        state.tabList().widgets().forEach(this::areaTab);
    }

    private void restart() {
        areaTab.forget();
        finish(true);
        altar = new Altar();
        recent = null;
        refresh();
        publishBook();
    }

    private boolean inEnd() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("the_end");
    }

    private void listen(TextPattern pattern, Consumer<TextMatch> action) {
        context.own(context.service(ChatPatterns.class).on(context.featureId(), pattern, m -> {
            if (inEnd()) action.accept(m);
        }));
    }

    private void areaTab(TabWidget widget) {
        if (inEnd()) areaTab.read(widget, this::tab);
    }

    private void tab(TabWidget widget) {
        if (fight != null && fight.down == null && widget.name().equals("Dragon") && inEnd()) ranks(widget.lines());
        if (fight != null || !inEnd()) return;
        var pattern = switch (widget.name()) {
            case "Dragon" -> AreaBosses.DRAGON_TAB;
            case "Eyes placed" -> AreaBosses.EYES_TAB;
            default -> null;
        };
        if (pattern == null) return;
        var match = pattern.compiled().matcher(widget.header());
        var lines = widget.lines().iterator();
        while (!match.matches() || (pattern == AreaBosses.DRAGON_TAB && match.group("kind") == null)) {
            if (!lines.hasNext()) return;
            match.reset(lines.next());
        }
        if (pattern == AreaBosses.EYES_TAB) altar.seen(Long.parseLong(match.group("eyes")));
        else spawn(DragonKind.of(match.group("kind")), !altar.watched());
    }

    private void ranks(List<String> lines) {
        var listed = new ArrayList<DragonFight.Shown>();
        for (String line : lines) {
            var match = LineMatcher.once(EndFightPatterns.TAB_DAMAGE, line);
            if (match == null) continue;
            double unit = switch (match.group("unit").toLowerCase(Locale.ROOT)) {
                case "k" -> 1e3;
                case "m" -> 1e6;
                case "b" -> 1e9;
                default -> 1;
            };
            String damage = match.group("damage");
            int decimals = damage.indexOf('.') < 0 ? 0 : damage.length() - damage.indexOf('.') - 1;
            listed.add(new DragonFight.Shown(parse(damage) * unit, unit / Math.pow(10, decimals)));
        }
        if (!listed.isEmpty()) damages = listed;
        if (fight.ranks(damages)) refresh();
    }

    private void spawn(DragonKind kind, boolean late) {
        var now = clock.instant();
        altar.spawned(kind, now, late).ifPresent(round -> {
            finish(false);
            recent = null;
            damages = List.of();
            var price = settings.get(EYE_COST).equals("buy") ? prices.bazaarBuy("SUMMONING_EYE") : OptionalDouble.empty();
            fight = new DragonFight(kind, round.mine(), late, now,
                    price.isPresent() ? price : sold("SUMMONING_EYE"));
            refresh();
        });
    }

    private static double parse(String s) { return Double.parseDouble(s.replace(",", "")); }

    private void sidebar(List<String> lines) {
        for (int i = 0; i + 1 < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (!line.startsWith("Dragon HP:")) continue;
            var hp = EndFightPatterns.BOSS_HP.compiled().matcher(line);
            if (!hp.matches() || !hp.group("boss").equals("Dragon")) continue;
            var match = EndFightPatterns.DAMAGE.compiled().matcher(lines.get(i + 1).strip());
            if (match.matches()) {
                double next = parse(match.group("damage"));
                if (next > fight.damage) {
                    fight.damage = next;
                    fight.ranks(damages);
                    refresh();
                }
            }
            return;
        }
    }

    private void down() {
        if (fight == null || fight.down != null) return;
        altar.down();
        fight.down = clock.instant();
        refresh();
    }

    private void summary(TextMatch m) {
        if (fight == null || !fight.summary(clock.instant())) return;
        fight.damage = parse(m.group("damage"));
        fight.place = m.number("position");
        if (fight.place == 1 && fight.top == 0) fight.top = fight.damage;
        triggers.fire(Id.of("dragon.result"), Map.of("kind", fight.kind.label(), "place", fight.place,
                "damage", fight.damage, "top_damage", fight.top, "weight", fight.weight().total(),
                "eyes", fight.eyes, "late", fight.late));
        refresh();
    }

    private void sacks(ChatReceived event) {
        if (fight == null || fight.down == null || !event.text().startsWith("[Sacks]") || !inEnd()
                || event.hover().isEmpty() || !state.compiled(SackPatterns.SUMMARY).matcher(event.text()).matches()) return;
        SackGains.read(event.hover(), state.compiled(SackPatterns.ROW), prices::idForName, recipes).added()
                .forEach((name, count) ->
                        prices.idForName(name).ifPresent(id -> gain(id, id, name, count, "sack")));
    }

    private void gain(String id, String key, String name, long count, String source) {
        if (fight == null || count <= 0) return;
        if (key.startsWith("ENDER_DRAGON;")) id = key;
        if (DragonLoot.lookup(id, fight.kind, fight.down != null, fight.zealot) == null) return;
        if (expired()) {
            finish(false);
            return;
        }
        fight.add(id, name, count, sold(key), source);
        refresh();
    }

    /** What selling one brings after fees. An eye not bought is worth what it would have sold for. */
    private OptionalDouble sold(String key) {
        var worth = prices.worthOf(key);
        return worth.isEmpty() ? worth
                : OptionalDouble.of(SaleFees.of(values).after(prices, key, worth.getAsDouble()));
    }

    private boolean expired() {
        return fight.down != null && !clock.instant().isBefore(fight.down.plusSeconds(settings.get(LOOT_SECONDS)));
    }

    private void poll() {
        if (fight != null && expired()) finish(false);
        if (recent != null && !clock.instant().isBefore(hide)) {
            recent = null;
            refresh();
        }
        if (altarShown != altarState()) refresh();
    }

    /** What the altar card shows as one number, 0 for nothing: only while the altar fills and the player takes part or can. */
    private long altarState() {
        if (fight != null || recent != null || altar.current() != null || altar.total() == 0
                || altar.mine() == 0 && !carriesEye || !settings.get(CARD_ON) || !inEnd()
                || !values.get(SkyblockValues.AREA).orElse("").strip().equals("Dragon's Nest")) return 0;
        return altar.total() * 10 + altar.mine();
    }

    private void announce(DragonFight f) {
        while (f.announced < f.entries.size()) {
            var e = f.entries.get(f.announced++);
            triggers.fire(Id.of("dragon.loot"), Map.of("item", e.name(), "id", e.id(), "count", e.count(),
                    "value", e.coins(), "source", e.source()));
        }
    }

    private void finish(boolean interrupted) {
        var f = fight;
        fight = null;
        if (f == null || !f.participant()) return;
        f.interrupted = interrupted;
        // SkyHanni DragonFeatures.kt constant, UNVERIFIED until a live recording.
        if (f.down != null && f.damage > 0 && settings.get(ESSENCE))
            f.add("ESSENCE_DRAGON", "~Dragon Essence", f.kind == DragonKind.SUPERIOR ? 10 : 5,
                    sold("ESSENCE_DRAGON"), "essence");
        var r = book.book(f, settings.get(COUNT_NO_EYES));
        announce(f);
        publishBook();
        triggers.fire(Id.of("dragon.profit"), Map.of("kind", f.kind.label(), "loot", r.loot(),
                "eye_cost", r.cost(), "profit", r.profit(), "eyes", r.eyes(),
                "items", f.entries.stream().mapToLong(DragonFight.Entry::count).sum(), "partial", r.partial()));
        if (!interrupted) {
            recent = f;
            hide = clock.instant().plusSeconds(20);
            if (settings.get(CHAT)) context.service(Alerts.class).chat(DragonCards.line(f), DragonCards.hover(f, book));
        }
        refresh();
    }

    private void number(ValueKey<Long> key, long n) {
        if (n == 0) numbers.get(key).clear();
        else numbers.get(key).set(n);
    }

    private void refresh() {
        var f = fight == null ? recent : fight;
        boolean active = f != null && f.participant();
        boolean live = active && f.down == null;
        if (live && f.damage > 0) damage.set(f.damage);
        else damage.clear();
        number(FIGHT_WEIGHT_MIN, live ? f.minimum() : 0);
        number(FIGHT_PLACE, live && !f.outside ? f.livePlace : 0);
        number(FIGHT_WEIGHT, live && f.livePlace > 0 ? f.live() : 0);
        number(FIGHT_EYE_COST, live ? f.cost() : 0);
        if (active) announce(f);
        if (active && !live) showing.set(true);
        else showing.clear();
        if (active && settings.get(CARD_ON)) {
            card.set(DragonCards.build(f, book));
        } else {
            long place = altarState() == 0 ? 0 : book.usualPlace();
            if (place == 0) card.clear();
            else card.set(DragonCards.altar(altar.total(), altar.mine(), place));
        }
        altarShown = altarState();
    }

    private void publishBook() {
        var profile = book.stats(false);
        var session = book.stats(true);
        number(PROFIT_FIGHTS, profile.fights());
        number(PROFIT_EYES, book.store().total("eyes"));
        number(BEST_PLACE, book.best("best_place", 0));
        number(BEST_WEIGHT, book.best("best_weight", 0));
        number(PROFIT_PER_HOUR, session.rate());
        number(PROFIT_PER_FIGHT, profile.average());
        if (session.counted() > 0) numbers.get(PROFIT_SESSION).set(session.profit());
        else numbers.get(PROFIT_SESSION).clear();
        if (profile.counted() > 0) numbers.get(PROFIT_TOTAL).set(profile.profit());
        else numbers.get(PROFIT_TOTAL).clear();
        var history = book.recent();
        var r = history.isEmpty() ? null : history.getFirst();
        if (r == null) lastKind.clear();
        else lastKind.set(r.kind().label());
        if (r == null || r.damage() == 0) lastDamage.clear();
        else lastDamage.set(r.damage());
        number(LAST_PLACE, r == null ? 0 : r.place());
        number(LAST_WEIGHT, r == null ? 0 : r.weight());
        number(LAST_LOOT, r == null ? 0 : r.loot());
        number(LAST_EYE_COST, r == null ? 0 : r.cost());
        if (r == null) numbers.get(LAST_PROFIT).clear();
        else numbers.get(LAST_PROFIT).set(r.profit());
    }
}
