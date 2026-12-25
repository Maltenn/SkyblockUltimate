package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.everyday.ProfitBasket.Move;
import io.github.maltenn.skyblockultimate.features.everyday.ProfitPeriods.Period;
import java.time.*;
import java.util.*;

@RegisterFeature(id = "everyday.custom_profit")
public final class CustomProfit implements Feature {
    private static final String ID = "everyday.custom_profit";
    public static final Setting<String> TRACKERS = Setting.text(ID + ".trackers", "");
    public static final Setting<String> PERIOD = Setting.choice(ID + ".period", "session",
            "session", "today", "week", "month", "all");
    /** Counters beside the items. Lower case, so no item can have them. */
    static final String COINS = "coins", COSTS = "costs";
    private static final Id GAIN = Id.of(ID + "_gain");
    private static final Kept<Map<String, ProfitBasket>> MEMORY = new Kept<>(HashMap::new);
    static final ValueKey<Panel> CARD = ValueKey.of(ID + ".card", Panel.class);
    private static final ValueKey<Boolean> RECENT = ValueKey.of(ID + ".recent", Boolean.class);
    private static final long RECENT_MS = 180_000;
    /** A supercraft shows up in the next sack report, at most this much later. */
    private static final long CRAFT_MS = 60_000;

    /** @param count how many, or 0 for a line that is only coins */
    record Row(String name, long count, double value, boolean fallback) {
        String label() { return count == 0 ? name : name + " ×" + count; }
        String shown() { return value == 0 ? "?" : (fallback ? "~" : "") + Format.shortNumber(value); }
    }
    record Panel(String name, Period period, double coins, double rate, long seconds, List<Row> rows, int missing, boolean partial) {
        Element draw(boolean details) {
            var lines = new ArrayList<Element>();
            String amount = coins != 0 ? Format.shortNumber(coins) + " coins" : "No price";
            lines.add(Ui.hint((period == Period.SESSION ? "Before tax" : period.title) + Ui.perHour(rate, Format.shortNumber(rate))
                    + (missing > 0 ? " · " + missing + " without a price" : "")));
            if (details) {
                int top = 0;
                for (Row row : rows) {
                    if (row.value > 0 && ++top > 5) continue;
                    lines.add(Ui.row(row.label(), row.shown()));
                }
                if (seconds > 0) lines.add(Ui.row("Active", seconds / 60 + "m " + seconds % 60 + "s"));
            }
            return Ui.card(Ui.header(name, Ui.value((partial ? "at least " : "") + amount, coins < 0 ? Tone.DANGER : Tone.SUCCESS)), lines);
        }
    }

    ProfitBook book;
    private FeatureContext context;
    private InstantSource clock;
    private Values values;
    private Prices prices;
    private Recipes recipes;
    private SkyblockState state;
    private Triggers triggers;
    private Map<String, ProfitBasket> memory;
    private final List<Subscription> listeners = new ArrayList<>();
    private final Map<String, Account> accounts = new LinkedHashMap<>();
    private final Map<String, List<Account>> index = new HashMap<>();
    private final List<Move> inventory = new ArrayList<>();
    private ValuePublisher<Panel> card;
    private ValuePublisher<Boolean> recent;
    private long ready;
    private final MenuCoins menuCoins = new MenuCoins();
    private ShardDesk shards;
    private long craftedAt = Long.MIN_VALUE;
    /** What supercrafts made (above 0) and used up (below 0) that no sack report showed yet. */
    private final Map<String, Long> crafted = new HashMap<>();
    private Settings settings;
    private Account selected;

    @Override public void activate(FeatureContext ctx) {
        context = ctx;
        clock = ctx.service(InstantSource.class);
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        prices = ctx.service(Prices.class);
        recipes = ctx.service(Recipes.class);
        state = ctx.service(SkyblockState.class);
        triggers = ctx.service(Triggers.class);
        memory = MEMORY.open(ctx);
        ready = clock.millis() + PickupBook.WARMUP_MS;
        card = ctx.own(values.publish(CARD));
        recent = ctx.own(values.publish(RECENT));
        ctx.own(ctx.service(Hud.class).add(HudWidget.builder(ID).name("My profit").hiddenByDefault()
                .placement(Placement.below(Id.of("everyday.pickup_log"), 4))
                .show(Show.WHEN_ACTIVE).happening(v -> v.get(RECENT).orElse(false)).activity(CARD)
                .content(v -> v.get(CARD).map(p -> p.draw(v.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .preview(CARD, new Panel("My profit", Period.SESSION, 42000, 126000, 120, List.of(new Row("Coal", 300, 42000, false)), 0, false))
                .onClick(this::cycle).build()));
        ctx.own(() -> {
            flush();
            for (Account account : accounts.values()) {
                if (account.here) account.basket.lastMatch = clock.millis();
                account.close();
            }
            stop();
        });
        ctx.own(settings.onChange(TRACKERS, this::configure));
        ctx.own(settings.onChange(PERIOD, ignored -> reprice()));
        configure(settings.get(TRACKERS));
        ctx.own(ctx.service(ModCommands.class).add(ctx.featureId(), "profit", new ProfitCommands(ctx, this, ctx.service(ListEditor.class))));
    }

    private void stop() {
        listeners.forEach(Subscription::close);
        listeners.clear();
    }

    private void configure(String saved) {
        flush();
        book = new ProfitBook(saved);
        selected = null;
        index.clear();
        var previous = new HashMap<>(accounts);
        accounts.clear();
        for (var spec : book.entries) {
            var account = previous.remove(spec.id());
            if (account == null) account = new Account(spec);
            else {
                if (!account.spec.places().equals(spec.places())) account.basket.lastMatch = Long.MIN_VALUE;
                account.rememberRemoved(spec);
                account.spec = spec;
                account.here = false;
            }
            accounts.put(spec.id(), account);
            for (String key : spec.items().keySet()) index.computeIfAbsent(key, k -> new ArrayList<>()).add(account);
        }
        previous.values().forEach(Account::close);
        memory.keySet().retainAll(accounts.keySet());
        if (accounts.isEmpty()) stop();
        else if (listeners.isEmpty()) listen();
        locate();
        reprice();
    }

    private void listen() {
        shards = new ShardDesk(clock);
        shards.listen(context.service(ChatPatterns.class), context.featureId(), listeners::add);
        listeners.add(context.on(ItemGained.class, e -> {
            shards.inventory(e.priceKey(), e.count());
            queue(e.priceKey(), e.name(), e.count());
        }));
        listeners.add(context.on(ItemLost.class, e -> queue(e.priceKey(), e.name(), -e.count())));
        listeners.add(context.on(InventoryShifted.class, e -> {
            flush();
            e.net().forEach((key, count) -> {
                craftedPart(key, count); // a craft that went to the inventory is in no sack report
                move(new Move(key, key, count), PickupBook.Source.SHIFT, null, 0);
            });
        }));
        listeners.add(context.on(ChatReceived.class, this::sacks));
        listeners.add(context.service(ChatPatterns.class).on(context.featureId(), SackPatterns.SUPERCRAFTED, this::supercraft));
        listeners.add(context.on(PurseChanged.class, e -> purse(e.difference())));
        listeners.add(context.on(MenuChanged.class, e -> {
            menuCoins.menu(e.menu().isPresent(), clock.millis());
        }));
        listeners.add(context.on(PricesUpdated.class, e -> reprice()));
        listeners.add(values.observe(SkyblockValues.ISLAND, ignored -> travel()));
        listeners.add(values.observe(SkyblockValues.SERVER, ignored -> travel()));
        listeners.add(values.observe(SkyblockValues.AREA, ignored -> locate()));
        listeners.add(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        listeners.add(context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) {
                memory.clear();
                profile();
            }
        }));
        // Reuse one scheduled task. The scoped scheduler retains every one-shot handle until travel.
        listeners.add(context.scheduler().every(1, this::flush));
        listeners.add(context.scheduler().every(10, this::boxed));
        listeners.add(context.scheduler().every(20, this::refresh));
    }

    private void profile() {
        inventory.clear();
        crafted.clear();
        selected = null;
        memory = MEMORY.of(values);
        for (var a : accounts.values()) {
            a.basket = a.remembered();
            a.here = false;
            a.periods.reread();
        }
        locate();
        reprice();
    }

    private void travel() {
        ready = clock.millis() + PickupBook.WARMUP_MS;
        locate();
    }

    private void locate() {
        flush();
        String mode = values.get(SkyblockValues.ISLAND).orElse("");
        String area = values.get(SkyblockValues.AREA).orElse("");
        for (var a : accounts.values()) {
            boolean matches = a.spec.matches(mode, area);
            if (matches || a.here) a.basket.lastMatch = clock.millis();
            a.here = matches;
        }
        refresh();
    }

    private void queue(String key, String name, long count) {
        if (clock.millis() >= ready) inventory.add(new Move(key, name, count));
    }

    /** Shards that went into the Hunting Box. */
    private void boxed() {
        var found = shards.take();
        if (found.isEmpty()) return;
        flush();
        for (var shard : found) {
            var move = new Move(shard.key(), shard.name(), shard.count());
            if (shard.sent()) move(move, PickupBook.Source.SACK, null, 0, false);
            else move(move, PickupBook.Source.SACK, null, 0);
        }
        publishChanges();
    }

    private void flush() {
        if (inventory.isEmpty()) return;
        for (Move move : inventory) {
            if (index.containsKey(move.key())) move(move, PickupBook.Source.INVENTORY,
                    ProfitBasket.product(move, inventory, recipes), 0);
        }
        inventory.clear();
        publishChanges();
    }

    /** Coins from mobs, bounties and the like. What a menu paid out is a sale, not what the place gave. */
    private void purse(long difference) {
        long now = clock.millis();
        if (now < ready || !menuCoins.found(difference, now)) return;
        for (Account a : accounts.values()) if (a.here && a.spec.countsCoins()) a.count(COINS, difference);
        publishChanges();
    }

    private void supercraft(TextMatch match) {
        String product = prices.idForName(match.group("item")).orElse(null);
        if (product == null) return;
        long count = match.group("amount") == null ? 1 : Long.parseLong(match.group("amount").replace(",", ""));
        if (clock.millis() - craftedAt > CRAFT_MS) crafted.clear();
        craftedAt = clock.millis();
        crafted.merge(product, count, Long::sum);
        for (Recipe recipe : recipes.producing(product)) {
            if (recipe.kind() != RecipeKind.CRAFTING || recipe.outputs().size() != 1) continue;
            long crafts = Math.ceilDiv(count, recipe.outputs().getFirst().count());
            for (var part : recipe.inputs()) crafted.merge(part.key(), -crafts * part.count(), Long::sum);
            return;
        }
    }

    /** Takes out of a sack report what a supercraft put in or used up: made things are not found things. */
    private SackRows withoutCrafts(SackRows parsed) {
        if (crafted.isEmpty()) return parsed;
        if (clock.millis() - craftedAt > CRAFT_MS) {
            crafted.clear();
            return parsed;
        }
        var rows = new ArrayList<SackRows.Row>();
        for (var row : parsed.rows()) {
            long found = row.delta() - craftedPart(SackRows.id(row.name(), prices).orElse(""), row.delta());
            if (found != 0) rows.add(new SackRows.Row(row.name(), found));
        }
        return new SackRows(List.copyOf(rows), parsed.incomplete());
    }

    /** How much of a change is a supercraft's own, which is then accounted for. */
    private long craftedPart(String key, long delta) {
        long made = crafted.getOrDefault(key, 0L);
        if (made == 0 || made > 0 != delta > 0) return 0;
        long part = made > 0 ? Math.min(made, delta) : Math.max(made, delta);
        crafted.merge(key, -part, (a, b) -> a + b == 0 ? null : a + b);
        return part;
    }

    private void sacks(ChatReceived chat) {
        if (!chat.text().startsWith("[Sacks]")) return;
        var summary = state.compiled(SackPatterns.SUMMARY).matcher(chat.text());
        if (!summary.matches()) return;
        long seconds = Long.parseLong(summary.group("seconds"));
        flush();
        SackRows parsed = withoutCrafts(SackRows.parse(chat, state::compiled));
        boolean partial = parsed.incomplete();
        // Net ordinary transfers. For compacted materials keep the two sides separate:
        // a tracker of raw alone needs the positive row even when the net is zero.
        var compacted = new HashMap<String, String>();
        for (var row : parsed.rows()) {
            if (SackRows.compacted(row, parsed.rows()))
                compacted.put(row.name(), prices.idForName("Enchanted " + row.name()).orElse(""));
        }
        for (var row : parsed.netted()) {
            if (!compacted.containsKey(row.name()) && !sackRow(row, null, seconds)) partial = true;
        }
        if (!compacted.isEmpty()) {
            for (boolean positive : List.of(true, false)) {
                for (var row : parsed.rows()) {
                    if ((row.delta() > 0) != positive || !compacted.containsKey(row.name())) continue;
                    if (!sackRow(row, positive ? null : compacted.get(row.name()), seconds)) partial = true;
                }
            }
        }
        if (partial) {
            for (var a : accounts.values()) {
                if (a.here || a.basket.inWindow(clock.millis(), seconds)) a.basket.partial = true;
            }
        }
        publishChanges();
    }

    private boolean sackRow(SackRows.Row row, String product, long seconds) {
        String key = SackRows.id(row.name(), prices).orElse(null);
        if (key == null) return false;
        move(new Move(key, row.name(), row.delta()), PickupBook.Source.SACK, product, seconds);
        return true;
    }

    private void move(Move move, PickupBook.Source source, String product, long seconds) {
        move(move, source, product, seconds, true);
    }

    /** @param counts false for a move that can only undo a loss seen before it */
    private void move(Move move, PickupBook.Source source, String product, long seconds, boolean counts) {
        var targets = index.get(move.key());
        if (targets == null) return;
        long now = clock.millis();
        for (Account a : targets) {
            if (product != null && !a.spec.items().containsKey(product)) continue;
            a.roll();
            boolean credit = counts && (a.here || source == PickupBook.Source.SACK && a.basket.inWindow(now, seconds));
            long delta = a.basket.apply(a.tracker, now, move, source, credit, product != null);
            if (delta == 0) continue;
            a.active();
            if (delta > 0) {
                selected = null;
                double value = delta * a.spec.quote(prices, move.key()).coins();
                triggers.fire(GAIN, Map.of("tracker", a.spec.id(), "item", move.name(), "item_id", move.key(),
                        "count", delta, "value", value > 0 ? value : "?"));
            }
        }
    }

    private void reprice() {
        for (var a : accounts.values()) a.dirty = true;
        publishChanges();
    }

    private void publishChanges() {
        for (var a : accounts.values()) if (a.dirty) a.price();
        refresh();
    }

    void reset(String id, boolean delete) {
        flush();
        var a = accounts.get(id);
        if (delete) {
            for (String key : a.spec.items().keySet()) a.tracker.replace(key, 0);
            for (String key : a.removed()) a.tracker.replace(key, 0);
            for (String key : List.of(COINS, COSTS, ProfitPeriods.ACTIVE)) a.tracker.replace(key, 0);
            a.periods.forget();
            a.tracker.removeLabel("removed");
        }
        a.tracker.resetSession();
        a.basket = new ProfitBasket(0);
        memory.put(id, a.basket);
        a.price();
        locate();
    }

    void delete(ProfitBook.Spec spec) {
        reset(spec.id(), true);
        book.entries.remove(spec);
        book.retired.add(spec.id());
        settings.set(TRACKERS, book.save());
    }

    /** Corrects how many of an item, or how many coins of costs, this session has. */
    void correct(String id, String key, double amount) {
        flush();
        var a = accounts.get(id);
        a.count(key, amount - a.tracker.session(key));
        publishChanges();
    }

    long session(String id, String key) {
        var a = accounts.get(id);
        return a == null ? 0 : (long) a.tracker.session(key);
    }

    private void cycle() {
        var choices = accounts.values().stream().filter(a -> a.here && !a.rows.isEmpty()).toList();
        if (!choices.isEmpty()) selected = choices.get((choices.indexOf(current()) + 1) % choices.size());
        refresh();
    }

    private Account current() {
        if (selected != null && selected.here && !selected.rows.isEmpty()) return selected;
        Account newest = null;
        for (var a : accounts.values()) {
            if (a.here && !a.rows.isEmpty() && (newest == null || a.basket.lastGain > newest.basket.lastGain)) newest = a;
        }
        return newest;
    }

    private void refresh() {
        Account shown = current();
        Period period = Period.of(settings.get(PERIOD));
        LocalDate today = today();
        for (var a : accounts.values()) {
            if (a.roll(today)) a.price();
            if (a.rows.isEmpty()) continue;
            a.rate.set(hourly(a.session, a.tracker.activeTime().toSeconds()));
            if (a != shown) continue;
            // Lists older than the activity count would show far too much an hour for all time.
            long seconds = period == Period.SESSION ? a.tracker.activeTime().toSeconds()
                    : period == Period.ALL ? 0 : (long) a.periods.amount(period, ProfitPeriods.ACTIVE);
            card.set(new Panel(a.spec.name(), period, a.coins, hourly(a.coins, seconds), seconds,
                    a.rows, a.missing, a.basket.partial));
        }
        if (shown == null) card.clear();
        recent.set(shown != null && shown.basket.lastGain >= clock.millis() - RECENT_MS);
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneId.systemDefault());
    }

    private static double hourly(double coins, long seconds) {
        return seconds < 20 ? 0 : coins * 3600 / seconds;
    }

    private final class Account {
        ProfitBook.Spec spec;
        final Tracker tracker;
        ProfitBasket basket;
        final ProfitPeriods periods;
        final ValuePublisher<Double> amount, rate, total;
        final Map<Period, ValuePublisher<Double>> dated = new EnumMap<>(Period.class);
        final ValuePublisher<Long> items;
        final Subscription resets;
        List<Row> rows = List.of();
        /** Of the shown period, and of the session. */
        double coins, session;
        int missing;
        boolean dirty;
        boolean here;

        Account(ProfitBook.Spec spec) {
            this.spec = spec;
            String prefix = "profit." + spec.id() + ".";
            tracker = context.service(Trackers.class).tracker(Id.of("custom_profit." + spec.id()));
            periods = new ProfitPeriods(tracker);
            basket = remembered();
            for (Period p : ProfitPeriods.DATED) dated.put(p, values.publish(ValueKey.of(prefix + p.id(), Double.class)));
            amount = values.publish(ValueKey.of(prefix + "coins", Double.class));
            rate = values.publish(ValueKey.of(prefix + "per_hour", Double.class));
            total = values.publish(ValueKey.of(prefix + "total", Double.class));
            items = values.publish(ValueKey.of(prefix + "items", Long.class));
            resets = tracker.onReset(() -> {
                basket.partial = false;
                price();
                CustomProfit.this.refresh();
            });
        }

        ProfitBasket remembered() {
            return memory.computeIfAbsent(spec.id(), ignored -> new ProfitBasket(tracker.activeTime().toSeconds()));
        }

        // Dropping an item hides its history until re-added. Keep its key for a later delete.
        Set<String> removed() {
            var keys = new LinkedHashSet<String>();
            for (String key : tracker.label("removed").orElse("").split(",")) {
                if (!key.isEmpty()) keys.add(key);
            }
            return keys;
        }

        void rememberRemoved(ProfitBook.Spec next) {
            if (next.items().keySet().containsAll(spec.items().keySet())) return;
            var keys = removed();
            for (String key : spec.items().keySet()) {
                if (!next.items().containsKey(key) && tracker.total(key) > 0) keys.add(key);
            }
            if (!keys.isEmpty()) tracker.setLabel("removed", String.join(",", keys));
        }

        boolean roll() {
            return roll(today());
        }

        /** Nearly always the same day, so the items are only gathered when another one began. */
        boolean roll(LocalDate today) {
            if (periods.knows(today)) return false;
            var keys = new LinkedHashSet<>(spec.items().keySet());
            keys.addAll(removed());
            keys.addAll(List.of(COINS, COSTS, ProfitPeriods.ACTIVE));
            return periods.roll(today, keys);
        }

        void count(String key, double difference) {
            if (difference == 0) return;
            roll();
            tracker.add(key, difference);
            basket.lastGain = clock.millis();
            active();
        }

        /** The time between two gains belongs to every period, the session's own clock ends with the game. */
        void active() {
            dirty = true;
            long seconds = tracker.activeTime().toSeconds();
            if (seconds > basket.counted) {
                tracker.replace(ProfitPeriods.ACTIVE, tracker.total(ProfitPeriods.ACTIVE) + seconds - basket.counted);
            }
            basket.counted = seconds;
        }

        private double worth(Period period) {
            double sum = periods.amount(period, COINS) - periods.amount(period, COSTS);
            for (String key : spec.items().keySet()) {
                double n = periods.amount(period, key);
                if (n != 0) sum += n * spec.quote(prices, key).coins();
            }
            return sum;
        }

        void price() {
            dirty = false;
            roll();
            Period period = Period.of(settings.get(PERIOD));
            var next = new ArrayList<Row>();
            long count = 0;
            missing = 0;
            for (String key : spec.items().keySet()) {
                count += (long) tracker.session(key);
                long n = (long) periods.amount(period, key);
                if (n == 0) continue;
                var quote = spec.quote(prices, key);
                double value = n * quote.coins();
                if (value == 0) missing++;
                next.add(new Row(prices.nameForId(key).orElse(key), n, value, quote.fallback()));
            }
            double purse = periods.amount(period, COINS), costs = periods.amount(period, COSTS);
            if (purse != 0) next.add(new Row("Coins", 0, purse, false));
            next.sort(Comparator.comparingDouble(Row::value).reversed());
            if (costs != 0) next.add(new Row("Costs", 0, -costs, false));
            rows = List.copyOf(next);
            items.set(count);
            coins = worth(period);
            session = worth(Period.SESSION);
            amount.set(session);
            total.set(worth(Period.ALL));
            dated.forEach((p, value) -> value.set(worth(p)));
            if (rows.isEmpty()) rate.set(0.0);
        }

        void close() {
            dated.values().forEach(ValuePublisher::close);
            amount.close();
            rate.close();
            total.close();
            items.close();
            resets.close();
        }
    }
}
