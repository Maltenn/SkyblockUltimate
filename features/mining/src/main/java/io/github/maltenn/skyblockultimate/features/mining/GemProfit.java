package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.CorpsePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.features.mining.Gem.Tier;
import io.github.maltenn.skyblockultimate.features.mining.Gem.Type;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RegisterFeature(id = "mining.gem_profit", islands = {
        MiningTab.CRYSTAL_HOLLOWS, MiningTab.DWARVEN_MINES, MiningTab.MINESHAFT})
public final class GemProfit implements Feature {
    private static final String PREFIX = "mining.gem_profit.";
    public static final Setting<String> PRICE_SOURCE = Setting.choice(PREFIX + "price_source", "auto", "auto", "insta_sell", "sell_order", "npc", "best");
    public static final Setting<String> SELL_TIER = Setting.choice(PREFIX + "sell_tier", "auto", "auto", "rough", "flawed", "fine", "flawless");
    public static final Setting<Boolean> COUNT_SACKS = Setting.toggle(PREFIX + "count_sacks", true).more();
    public static final Setting<Boolean> COUNT_INVENTORY = Setting.toggle(PREFIX + "count_inventory", true).more();
    public static final Setting<Boolean> LOOT_GEMS = Setting.toggle(PREFIX + "loot_gems", false).more();
    /** Rewards follow their headline at once. */
    private static final long LOOT_BLOCK = 3_000;
    public static final Setting<Boolean> TOOL_GUARD = Setting.toggle(PREFIX + "tool_guard", true).more();
    public static final Setting<Long> GUARD_SECONDS = Setting.wholeNumber(PREFIX + "guard_seconds", 15, 0, 120).onlyIf(TOOL_GUARD);
    public static final Setting<Long> LIVE_SECONDS = Setting.wholeNumber(PREFIX + "live_seconds", 60, 15, 300);
    public static final Setting<Long> PAUSE_SECONDS = Setting.wholeNumber(PREFIX + "pause_seconds", 30, 5, 180);
    public static final Setting<Double> POWDER_COINS = Setting.number(PREFIX + "powder_coins", 0, 0, 1000);
    public static final Setting<Long> MILESTONE_EVERY = Setting.wholeNumber(PREFIX + "milestone_every", 0, 0, 1_000_000_000);
    public static final Setting<Boolean> MILESTONE_CHAT = Setting.toggle(PREFIX + "milestone_chat", false).more();
    public static final Setting<Boolean> PRISTINE_ALERT = Setting.toggle(PREFIX + "pristine_alert", false);
    public static final Setting<Long> PRISTINE_MIN = Setting.wholeNumber(PREFIX + "pristine_min", 1, 1, 1000);
    public static final Setting<String> PRISTINE_SIZES = Setting.text(PREFIX + "pristine_sizes", "");
    /** Hits this close together make one sound. */
    static final long BURST_MILLIS = 2_000;
    public static final Setting<Long> HUD_ROWS = Setting.wholeNumber(PREFIX + "hud_rows", 3, 0, 8);

    /** Source: SkyHanni GemstoneMoneyPerHour.kt; OBSERVED */
    static final TextPattern PROC = TextPattern.anchored("chat.mining.gem_pristine", "PRISTINE!",
            "^PRISTINE! You found " + Gem.GLYPH + "Flawed " + Gem.NAME + " x(?<count>\\d[\\d,]{0,12})!",
            "PRISTINE! You found ☘ Flawed Jade Gemstone x20!", "PRISTINE! You found ❈ Flawed Amethyst Gemstone x16!",
            "PRISTINE! You found ❈ Flawed Amethyst Gemstone x12!",
            "PRISTINE! You found \uE053 Flawed Jade Gemstone x20!", "PRISTINE! You found \uE01C Flawed Topaz Gemstone x3!", "PRISTINE! You found Flawed Topaz Gemstone x3!");

    public static final ValueKey<Long> PROFIT = ValueKey.of("mining.gem_profit", Long.class);
    public static final ValueKey<Long> PROFIT_PER_HOUR = ValueKey.of("mining.gem_profit_per_hour", Long.class);
    public static final ValueKey<Long> PROFIT_LIVE = ValueKey.of("mining.gem_profit_live", Long.class);
    public static final ValueKey<Long> PROFIT_TOTAL = ValueKey.of("mining.gem_profit_total", Long.class);
    public static final ValueKey<Long> ROUGH = ValueKey.of("mining.gem_rough", Long.class);
    public static final ValueKey<Long> PRISTINE = ValueKey.of("mining.gem_pristine", Long.class);
    public static final ValueKey<Long> PRISTINE_PER_HOUR = ValueKey.of("mining.gem_pristine_per_hour", Long.class);
    public static final ValueKey<Long> MISSED = ValueKey.of("mining.gem_missed", Long.class);
    public static final ValueKey<Boolean> PAUSED = ValueKey.of("mining.gem_paused", Boolean.class);
    public static final ValueKey<Boolean> PARTIAL = ValueKey.of("mining.gem_partial", Boolean.class);
    public static final ValueKey<String> TOP = ValueKey.of("mining.gem_top", String.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("mining.gem_price_source", String.class);
    public static final ValueKey<String> SELL_ADVICE = ValueKey.of("mining.gem_sell_advice", String.class);
    public static final ValueKey<String> UNPRICED = ValueKey.of("mining.gem_unpriced", String.class);
    public static final ValueKey<Double> PRISTINE_SHARE = ValueKey.of("mining.gem_pristine_share", Double.class);
    public static final ValueKey<Double> PER_BLOCK = ValueKey.of("mining.gem_per_block", Double.class);

    private record Card(long rows, long powder, boolean showPowder) {}
    private static final ValueKey<Card> CARD = ValueKey.of("mining.gem_card", Card.class);
    private record Output(ValuePublisher<Long> units, ValuePublisher<Long> coins) {}
    private record Row(Type type, long coins) {}

    private static ValueKey<Long> key(Type type, String suffix) {
        return ValueKey.of("mining.gem_" + type.id() + suffix, Long.class);
    }

    private static final Comparator<Row> MOST = Comparator.comparingLong(Row::coins).reversed();
    private static final Type[] TYPES = Type.values();
    /** Made once, as the card asks for each of them whenever it is drawn anew. */
    private static final Map<Type, ValueKey<Long>> COINS = new EnumMap<>(Type.class);

    static {
        for (Type type : TYPES) COINS.put(type, key(type, "_coins"));
    }

    private final Map<Type, Output> outputs = new EnumMap<>(Type.class);
    private ValuePublisher<Card> card;
    private ValuePublisher<Long> profit;
    private ValuePublisher<Long> profitPerHour;
    private ValuePublisher<Long> profitLive;
    private ValuePublisher<Long> profitTotal;
    private ValuePublisher<Long> rough;
    private ValuePublisher<Long> pristine;
    private ValuePublisher<Long> pristinePerHour;
    private ValuePublisher<Long> missed;
    private ValuePublisher<Boolean> paused;
    private ValuePublisher<Boolean> partial;
    private ValuePublisher<String> top;
    private ValuePublisher<String> priceSource;
    private ValuePublisher<String> sellAdvice;
    private ValuePublisher<String> unpriced;
    private ValuePublisher<Double> pristineShare;
    private ValuePublisher<Double> perBlock;
    private Values values;
    private Settings settings;
    private SkyblockState state;
    private Tracker tracker;
    private Tracker powder;
    private GemPrices prices;
    private final LineMatcher names = new LineMatcher(Gem.GEM_NAME);
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private PristineSizes sizes;
    private long pingedAt;
    private GemLedger ledger;
    private long lootUntil;
    private boolean running;
    private long lastProfit;
    private boolean powderSeen;
    /** A menu was open since the last inventory reading, which waits until menus are closed. */
    private boolean menuSeen;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        settings.get(COUNT_SACKS);
        settings.get(LOOT_GEMS);
        lootUntil = 0;
        settings.get(PRISTINE_MIN);
        settings.get(PRISTINE_ALERT);
        sizes = PristineSizes.parse(settings.get(PRISTINE_SIZES));
        context.own(settings.onChange(PRISTINE_SIZES, text -> sizes = PristineSizes.parse(text)));
        pingedAt = Long.MIN_VALUE;
        settings.get(MILESTONE_CHAT);
        state = context.service(SkyblockState.class);
        tracker = context.service(Trackers.class).tracker(Id.of("mining_gem"));
        context.own(tracker.onReset(() -> {
            tracker.add("powder_start", powderSession()); // powder from before belongs to the old session
            travel();
        }));
        powder = context.service(Trackers.class).tracker(Powder.TRACKER);
        prices = new GemPrices(context.service(Prices.class));
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        card = context.own(values.publish(CARD));
        profit = context.own(values.publish(PROFIT));
        profitPerHour = context.own(values.publish(PROFIT_PER_HOUR));
        profitLive = context.own(values.publish(PROFIT_LIVE));
        profitTotal = context.own(values.publish(PROFIT_TOTAL));
        rough = context.own(values.publish(ROUGH));
        pristine = context.own(values.publish(PRISTINE));
        pristinePerHour = context.own(values.publish(PRISTINE_PER_HOUR));
        missed = context.own(values.publish(MISSED));
        paused = context.own(values.publish(PAUSED));
        partial = context.own(values.publish(PARTIAL));
        top = context.own(values.publish(TOP));
        priceSource = context.own(values.publish(SOURCE));
        sellAdvice = context.own(values.publish(SELL_ADVICE));
        unpriced = context.own(values.publish(UNPRICED));
        pristineShare = context.own(values.publish(PRISTINE_SHARE));
        perBlock = context.own(values.publish(PER_BLOCK));
        for (Type type : TYPES) {
            outputs.put(type, new Output(context.own(values.publish(key(type, ""))),
                    context.own(values.publish(COINS.get(type)))));
        }
        travel();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> travel()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> travel()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> tool()));
        powderSeen = values.get(Powder.Type.GEMSTONE.session()).isPresent();
        context.own(values.observe(Powder.Type.GEMSTONE.session(), session -> {
            // After a warp the powder of this session comes back in one piece: nothing was mined for it now.
            publish(powderSeen);
            powderSeen = session.isPresent();
        }));
        context.own(values.observe(Powder.Type.GEMSTONE.perHour(), ignored -> publish(false)));
        context.own(settings.onChange(COUNT_INVENTORY, ignored -> ledger.forgetInventory()));
        for (var setting : List.of(TOOL_GUARD, GUARD_SECONDS, LIVE_SECONDS, PAUSE_SECONDS,
                PRICE_SOURCE, SELL_TIER, POWDER_COINS, HUD_ROWS)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        context.own(triggers.listen(Id.of("mining.gem_reset"), ignored -> tracker.resetSession()));
        context.on(PricesUpdated.class, ignored -> {
            prices.forget();
            publish(false);
        });
        context.on(MenuChanged.class, event -> menuSeen |= event.menu().isPresent());
        context.on(InventorySnapshot.class, this::inventory);
        context.on(ChatReceived.class, this::sacks);
        context.on(BlockMined.class, event -> {
            if (event.block().contains("stained_glass")) {
                ledger.mining(clock.millis());
                tracker.count("blocks", 1);
                publish(false);
            }
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), PROC, this::proc));
        for (var pattern : List.of(ChestPatterns.OPENED, ChestPatterns.LOOT, NucleusProfitPatterns.LOOT,
                CorpsePatterns.HEADER, FossilPatterns.DONE)) {
            context.own(chat.on(context.featureId(), pattern, ignored -> lootUntil = clock.millis() + LOOT_BLOCK));
        }
        context.own(chat.on(context.featureId(), ChestPatterns.END, ignored -> lootUntil = 0));
        context.own(chat.on(context.featureId(), ChestPatterns.REWARD, this::given));
        context.scheduler().every(20, () -> {
            prices.forget(); // the item list sends no event when it changes
            if (running || tracker.session("pristine") > 0 || lastProfit > 0) publish(false);
        });
        context.own(context.service(Hud.class).add(widget()));
    }

    private void travel() {
        ledger = new GemLedger();
        running = false;
        tool();
        configure();
    }

    private void tool() {
        String type = values.get(SkyblockValues.HELD_ITEM).map(item -> item.type()).orElse("");
        ledger.tool(type.equals("PICKAXE") || type.equals("DRILL") || type.equals("GAUNTLET"), clock.millis());
    }

    private void configure() {
        ledger.configure(settings.get(TOOL_GUARD) ? settings.get(GUARD_SECONDS) : 0,
                settings.get(LIVE_SECONDS), settings.get(PAUSE_SECONDS));
        publish(false);
    }

    private void proc(TextMatch line) {
        Type type = Type.valueOf(line.group("gem").toUpperCase(Locale.ROOT));
        long count = line.number("count");
        long units = count * Tier.FLAWED.rough().orElseThrow();
        ledger.pristine(type, count, clock.millis());
        tracker.count("pristine", 1);
        tracker.count("pristine_flawed", count);
        tracker.count("pristine_rough", units);
        publish(false);
        var fields = new HashMap<String, Object>();
        fields.put("gem", type.label());
        fields.put("count", count);
        prices.current(type, prices.source(settings.get(PRICE_SOURCE)), settings.get(SELL_TIER))
                .ifPresent(choice -> fields.put("value", Math.round(units * choice.perRough())));
        triggers.fire(Id.of("mining.gem_pristine"), fields);
        if (settings.get(PRISTINE_ALERT)) ping(count);
    }

    /** A gem listed in a reward block is loot. It must not raise what an hour of mining brings. */
    private void given(TextMatch line) {
        long now = clock.millis();
        if (now >= lootUntil || settings.get(LOOT_GEMS)) return;
        var hit = Gem.parse(line.group("item").strip(), names).filter(gem -> gem.tier() != Tier.PERFECT);
        if (hit.isEmpty()) return;
        long count = line.group("amount") == null ? 1 : MiningTab.number(line.group("amount")).orElse(0);
        if (count <= 0 || count > Integer.MAX_VALUE) return;
        Type type = hit.get().type();
        long counted = ledger.gift(type, hit.get().rough(count), now);
        if (counted > 0) apply(Map.of(type, -counted), false, false);
    }

    private void ping(long count) {
        long now = clock.millis();
        boolean burst = now >= pingedAt && now < pingedAt + BURST_MILLIS;
        if (burst || !sizes.wants(count, settings.get(PRISTINE_MIN))) return;
        pingedAt = now;
        alerts.sound(Alerts.Sound.PING);
    }

    private static final class Reading {
        final Map<Type, Long> units = new EnumMap<>(Type.class);
        final Map<Type, Long> flawed = new EnumMap<>(Type.class);
        boolean perfect;

        void add(Gem.Hit hit, long count) {
            if (hit.tier() == Tier.PERFECT) {
                perfect = true;
                return;
            }
            units.merge(hit.type(), hit.rough(count), Math::addExact);
            if (hit.tier() == Tier.FLAWED) flawed.merge(hit.type(), count, Long::sum);
        }
    }

    private void inventory(InventorySnapshot snapshot) {
        boolean menu = menuSeen;
        menuSeen = false;
        if (!settings.get(COUNT_INVENTORY)) return;
        var reading = new Reading();
        for (int slot = 0; slot < 36; slot++) {
            var item = snapshot.slots().get(slot);
            if (item == null) continue;
            var hit = Gem.byId(item.id());
            if (hit.isEmpty()) hit = Gem.parse(item.name(), names);
            if (hit.isPresent()) reading.add(hit.get(), item.count());
        }
        apply(ledger.inventory(reading.units, reading.flawed, menu, clock.millis()), reading.perfect, false);
    }

    private void sacks(ChatReceived chat) {
        long now = clock.millis();
        if (!settings.get(COUNT_SACKS) || !ledger.gate(now)
                || !state.compiled(SackPatterns.SUMMARY).matcher(chat.text()).matches()) return;
        var reading = new Reading();
        boolean readable = false;
        boolean incomplete = false;
        for (String part : chat.hover()) {
            for (String line : part.split("\n")) {
                var row = state.compiled(SackPatterns.ROW).matcher(line);
                if (row.matches()) {
                    readable = true;
                    try {
                        long delta = Long.parseLong(row.group("delta").replace(",", ""));
                        Gem.parse(row.group("item").strip())
                                .ifPresent(hit -> reading.add(hit, delta));
                    } catch (ArithmeticException | NumberFormatException invalid) {
                        incomplete = true;
                    }
                } else if (state.compiled(SackPatterns.MORE).matcher(line).matches()
                        || !line.isBlank() && !state.compiled(SackPatterns.HEADER).matcher(line).matches()) {
                    incomplete = true;
                }
            }
        }
        apply(ledger.sack(reading.units, reading.flawed, now), reading.perfect, incomplete || !readable);
    }

    private void apply(Map<Type, Long> gains, boolean perfect, boolean incomplete) {
        if (perfect && tracker.session("perfect") == 0) tracker.add("perfect", 1);
        else if (!incomplete && gains.isEmpty()) return;
        if (incomplete && tracker.session("partial") == 0) tracker.add("partial", 1);
        long matched = ledger.takeMatched();
        if (matched > 0) tracker.count("matched_rough", matched * Tier.FLAWED.rough().orElseThrow());
        String source = prices.source(settings.get(PRICE_SOURCE));
        String tier = settings.get(SELL_TIER);
        gains.forEach((type, amount) -> {
            double units = Math.max(-tracker.session(type.counter()), amount);
            tracker.count(type.counter(), units);
            // Coins at the price of this moment: the Earnings card adds up days and weeks over all gems.
            prices.current(type, source, tier).ifPresent(choice -> tracker.count("coins", units * choice.perRough()));
        });
        publish(true);
    }

    private long powderSession() {
        return values.get(Powder.Type.GEMSTONE.session()).orElse(0L);
    }

    private void publish(boolean checkMilestones) {
        long now = clock.millis();
        long expired = ledger.missed(now);
        if (expired > 0) tracker.count("missed", expired);
        long unseen = (long) tracker.session("missed");
        missed.set(unseen);
        String source = prices.source(settings.get(PRICE_SOURCE));
        priceSource.set(source);
        var rates = ledger.live(now);
        double powderRate = settings.get(POWDER_COINS);
        double extra = Math.max(0, powderSession() - tracker.session("powder_start")) * powderRate;
        double coins = extra;
        double total = powder.total(Powder.Type.GEMSTONE.counter()) * powderRate;
        double hourly = values.get(Powder.Type.GEMSTONE.perHour()).orElse(0L) * powderRate;
        double live = 0;
        long units = 0;
        var unknown = new ArrayList<String>();
        var hints = new ArrayList<String>();
        var ranked = new ArrayList<Row>();
        String tier = settings.get(SELL_TIER);
        for (Type type : TYPES) {
            var out = outputs.get(type);
            long count = (long) tracker.session(type.counter());
            long all = (long) tracker.total(type.counter());
            units += count;
            out.units().set(count);
            if (all == 0 && count == 0) {
                out.coins().clear();
                continue;
            }
            var choice = prices.current(type, source, tier);
            if (choice.isEmpty()) {
                out.coins().clear();
                unknown.add(type.label());
                continue;
            }
            double price = choice.get().perRough();
            total += all * price;
            coins += count * price;
            hourly += tracker.perHour(type.counter()) * price;
            live += rates.getOrDefault(type, 0.0) * price;
            long value = Math.round(count * price);
            out.coins().set(value);
            if (count > 0) {
                ranked.add(new Row(type, value));
                hints.add(prices.advice(type, choice.get()));
            }
        }
        ranked.sort(MOST);
        var best = new StringBuilder();
        for (Row row : ranked.subList(0, Math.min(3, ranked.size()))) {
            if (!best.isEmpty()) best.append(" · ");
            best.append(row.type().label()).append(' ').append(compact(row.coins()));
        }
        top.set(best.toString());
        sellAdvice.set(String.join("\n", hints));
        if (tracker.session("perfect") > 0) unknown.add("Perfect skipped");
        unpriced.set(unknown.isEmpty() ? "?" : String.join(", ", unknown));
        partial.set(!unknown.isEmpty() || unseen > 0 || tracker.session("partial") > 0);
        rough.set(units);
        pristine.set((long) tracker.session("pristine"));
        pristinePerHour.set(Math.round(tracker.perHour("pristine")));
        if (units > 0) pristineShare.set(Math.min(100, tracker.session("matched_rough") * 100 / units));
        else pristineShare.clear();
        double blocks = tracker.session("blocks");
        if (blocks > 0) perBlock.set(units / blocks);
        else perBlock.clear();
        boolean idle = ledger.paused(now);
        paused.set(idle);
        if (idle) profitLive.clear();
        else profitLive.set(Math.round(live));
        long before = lastProfit;
        lastProfit = Math.round(coins);
        profit.set(lastProfit);
        profitTotal.set(Math.round(total));
        profitPerHour.set(Math.round(hourly));
        card.set(new Card(settings.get(HUD_ROWS), Math.round(extra), powderRate > 0));
        boolean stopped = running && idle;
        running = !idle;
        if (stopped && tracker.activeTime().toSeconds() >= 60) {
            triggers.fire(Id.of("mining.gem_paused"), Map.of("coins_per_hour", Math.round(hourly), "session", lastProfit));
        }
        long every = settings.get(MILESTONE_EVERY);
        if (checkMilestones && every > 0) {
            for (long i = before / every; i < lastProfit / every; i++) {
                long mark = (i + 1) * every;
                triggers.fire(Id.of("mining.gem_milestone"), Map.of("coins", mark));
                if (settings.get(MILESTONE_CHAT)) alerts.chat("Gemstone profit: " + compact(mark) + " coins");
            }
        }
    }

    private static HudWidget widget() {
        return HudWidget.builder("mining.gem_profit").hiddenByDefault().name("hud.mining.gem_profit").show(Show.WHEN_ACTIVE)
                .placement(Placement.below(Id.of("mining.hud"), 4)).activity(PROFIT, ROUGH)
                .happening(reader -> reader.get(PROFIT).orElse(0L) > 0 && !reader.get(PAUSED).orElse(false))
                .content(GemProfit::content)
                .preview(PROFIT, 2_480_000L).preview(PROFIT_PER_HOUR, 6_900_000L).preview(PROFIT_LIVE, 7_200_000L)
                .preview(key(Type.RUBY, "_coins"), 1_600_000L).preview(key(Type.AMBER, "_coins"), 640_000L)
                .preview(key(Type.JADE, "_coins"), 240_000L).preview(PRISTINE, 14L).preview(PRISTINE_SHARE, 21.4)
                .build();
    }

    static Element content(ValueReader values) {
        var config = values.get(CARD).orElse(new Card(3, 0, false));
        var rows = new ArrayList<Element>();
        boolean idle = values.get(PAUSED).orElse(false);
        Tone tone = idle ? Tone.NEUTRAL : Tone.SUCCESS;
        long hourly = values.get(PROFIT_PER_HOUR).orElse(0L);
        long total = values.get(PROFIT).orElse(0L);
        // Gems without any price are worth an unknown amount, not nothing.
        boolean unknown = total == 0 && values.get(ROUGH).orElse(0L) > 0;
        rows.add(Ui.row("Profit", Span.of(unknown ? CorpseLedger.UNKNOWN : CorpseLedger.signed(total), tone.text()),
                Span.of(Ui.perHour(hourly, compact(hourly)), ThemeTokens.HUD_LABEL)));
        if (idle) rows.add(Ui.chip("Paused", Tone.NEUTRAL));
        var gems = new ArrayList<Row>();
        for (Type type : TYPES) {
            long coins = values.get(COINS.get(type)).orElse(0L);
            if (coins > 0) gems.add(new Row(type, coins));
        }
        gems.sort(MOST);
        for (Row row : gems.subList(0, (int) Math.min(gems.size(), config.rows()))) {
            rows.add(Ui.row(row.type().label(), compact(row.coins())));
        }
        rows.add(Ui.row("Pristine drops", compact(values.get(PRISTINE).orElse(0L))
                + values.get(PRISTINE_SHARE).map(n -> " · " + Math.round(n) + "% of gems").orElse("")));
        if (values.get(PARTIAL).orElse(false)) rows.add(Ui.chip("Some gems not counted", Tone.WARNING));
        if (values.get(HudWidget.EXPANDED).orElse(false)) {
            values.get(PROFIT_LIVE).ifPresent(rate -> rows.add(Ui.row("Profit per hour now", compact(rate))));
            rows.add(Ui.row("Rough gems", compact(values.get(ROUGH).orElse(0L))));
            if (config.showPowder()) rows.add(Ui.row("Powder value", compact(config.powder())));
            values.get(SELL_ADVICE).ifPresent(text -> text.lines().forEach(line -> rows.add(Ui.hint(line))));
        }
        return Ui.card(Ui.header("Gemstones"), rows);
    }
}
