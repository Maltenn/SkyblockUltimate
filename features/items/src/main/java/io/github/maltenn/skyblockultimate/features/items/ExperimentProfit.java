package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import static io.github.maltenn.skyblockultimate.features.items.ExperimentCard.*;
import static io.github.maltenn.skyblockultimate.features.items.ExperimentPatterns.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Duration;
import java.time.InstantSource;
import java.util.*;
import java.util.function.Supplier;

@RegisterFeature(id = "items.experiment_profit")
public final class ExperimentProfit implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("items.experiment_profit.panel", false);
    public static final Setting<Boolean> HOVER = Setting.toggle("items.experiment_profit.hover", true);
    public static final Setting<Boolean> CLAIM_SUMMARY = Setting.toggle("items.experiment_profit.claim_summary", true);
    public static final Setting<Boolean> ADDON_SUMMARY = Setting.toggle("items.experiment_profit.addon_summary", false).more();
    public static final Setting<Boolean> RARE_ALERT = Setting.toggle("items.experiment_profit.rare_alert", true);
    public static final Setting<Boolean> COUNT_BOTTLES_BOUGHT = Setting.toggle("items.experiment_profit.count_bottles_bought", true).more();
    public static final Setting<Boolean> COUNT_BOTTLES_USED = Setting.toggle("items.experiment_profit.count_bottles_used", true).more();
    public static final Setting<Boolean> COUNT_SERUM = Setting.toggle("items.experiment_profit.count_serum", true).more();
    public static final Setting<String> PRICE = Setting.choice("items.experiment_profit.price", "sell", "sell", "buy");
    public static final Setting<Long> BITS_AS_COINS = Setting.wholeNumber("items.experiment_profit.bits_as_coins", 0, 0, 10000);
    public static final Setting<Long> ALERT_VALUE = Setting.wholeNumber("items.experiment_profit.alert_value", 0, 0, 10_000_000_000L);

    public static final ValueKey<Boolean> SESSION_OPEN = ValueKey.of("items.experiment_session_open", Boolean.class);
    public static final ValueKey<Long> PENDING_VALUE = ValueKey.of("items.experiment_pending_value", Long.class);
    public static final ValueKey<Boolean> PENDING_UNPRICED = ValueKey.of("items.experiment_pending_unpriced", Boolean.class);
    public static final ValueKey<Long> PROFIT_SESSION = ValueKey.of("items.experiment_profit_session", Long.class);
    public static final ValueKey<Long> PROFIT_TOTAL = ValueKey.of("items.experiment_profit_total", Long.class);
    public static final ValueKey<Long> PER_ATTEMPT = ValueKey.of("items.experiment_per_attempt", Long.class);
    public static final ValueKey<Long> LOOT_TOTAL = ValueKey.of("items.experiment_loot_total", Long.class);
    public static final ValueKey<Long> COSTS_TOTAL = ValueKey.of("items.experiment_costs_total", Long.class);
    public static final ValueKey<Long> BITS_TOTAL = ValueKey.of("items.experiment_bits_total", Long.class);
    public static final ValueKey<Long> XP_SESSION = ValueKey.of("items.experiment_xp_session", Long.class);
    public static final ValueKey<Long> XP_TOTAL = ValueKey.of("items.experiment_xp_total", Long.class);
    public static final ValueKey<Long> ATTEMPTS_SESSION = ValueKey.of("items.experiment_attempts_session", Long.class);
    public static final ValueKey<Long> ATTEMPTS_TOTAL = ValueKey.of("items.experiment_attempts_total", Long.class);
    public static final ValueKey<Boolean> UNPRICED = ValueKey.of("items.experiment_unpriced", Boolean.class);
    public static final ValueKey<Long> DRY_ATTEMPTS = ValueKey.of("items.experiment_dry_attempts", Long.class);
    public static final ValueKey<Long> DRY_XP = ValueKey.of("items.experiment_dry_xp", Long.class);
    public static final ValueKey<Long> DRY_BEST = ValueKey.of("items.experiment_dry_best", Long.class);
    public static final ValueKey<Long> RARE_MISSED = ValueKey.of("items.experiment_rare_missed", Long.class);
    public static final ValueKey<String> LAST_RARE = ValueKey.of("items.experiment_last_rare", String.class);
    public static final ValueKey<Long> LAST_RARE_DAYS = ValueKey.of("items.experiment_last_rare_days", Long.class);
    public static final ValueKey<String> STAKE = ValueKey.of("items.experiment_stake", String.class);
    public static final ValueKey<Long> SECONDS_TOTAL = ValueKey.of("items.experiment_seconds_total", Long.class);
    public static final ValueKey<Long> PROFIT_PER_HOUR = ValueKey.of("items.experiment_profit_per_hour", Long.class);
    static final ValueKey<Boolean> NPC = ValueKey.of("items.experiment_npc", Boolean.class);
    static final ValueKey<Boolean> VISIBLE = ValueKey.of("items.experiment_visible", Boolean.class);
    private static final ValueKey<String> PET = ValueKey.of("pet.name", String.class);

    private final List<Runnable> publishers = new ArrayList<>();
    private final Set<String> seen = new LinkedHashSet<>();
    private Id owner;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private MenuPanels panels;
    private Subscription panel;
    private Subscription hover;
    private ExperimentBook book;
    private DryStreak dry;
    private RewardPricer pricer;
    private Menu menu;
    private SuperpairsTier tier = SuperpairsTier.UNKNOWN;
    private SuperpairsTier boardTier = SuperpairsTier.UNKNOWN;
    private boolean active;
    private long sessionEnd;
    private long recentUntil;
    private long nextDayCheck;
    private long pendingEnd;
    private final Deque<Long> superseded = new ArrayDeque<>();
    private boolean consumed;
    private RewardScreen.Reading pending;
    private RewardPricer.Quote preview;
    private Claim claim;
    private static final long LONGEST_MILLIS = 600_000;
    private ExperimentTask playing;
    private long playingSince;
    /** How long the last game of each kind took. */
    private final Map<ExperimentTask, Long> took = new EnumMap<>(ExperimentTask.class);

    @Override
    public void activate(FeatureContext context) {
        owner = context.featureId();
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        panels = context.service(MenuPanels.class);
        pricer = new RewardPricer(context.service(Prices.class));
        var tracker = context.service(Trackers.class).tracker(Id.of("experiments"));
        context.own(tracker.onReset(this::sync));
        var store = new ExperimentBook.Store() {
            public void add(String key, long n) { tracker.add(key, n); }
            public void replace(String key, long n) { tracker.replace(key, n); }
            public long total(String key) { return (long) tracker.total(key); }
            public long session(String key) { return (long) tracker.session(key); }
            public Optional<String> label(String key) { return tracker.label(key); }
            public void setLabel(String key, String value) { tracker.setLabel(key, value); }
        };
        book = new ExperimentBook(store, () -> settings.get(BITS_AS_COINS));
        dry = new DryStreak(store);
        bind(context, SESSION_OPEN, this::session);
        bind(context, NPC, () -> pricer.npc(mode()));
        bind(context, VISIBLE, () -> active);
        bind(context, PENDING_VALUE, () -> preview == null ? 0L : preview.loot());
        bind(context, PENDING_UNPRICED, () -> preview != null && preview.unpriced());
        bind(context, PROFIT_SESSION, () -> book.sessionProfit());
        bind(context, PROFIT_TOTAL, () -> book.profit());
        bind(context, PER_ATTEMPT, () -> book.perAttempt());
        bind(context, LOOT_TOTAL, () -> store.total("loot"));
        bind(context, COSTS_TOTAL, () -> book.costs());
        bind(context, BITS_TOTAL, () -> book.bits());
        bind(context, XP_SESSION, () -> store.session("xp"));
        bind(context, XP_TOTAL, () -> store.total("xp"));
        bind(context, ATTEMPTS_SESSION, () -> store.session("attempts.superpairs"));
        bind(context, ATTEMPTS_TOTAL, () -> store.total("attempts.superpairs"));
        bind(context, UNPRICED, () -> store.session("unpriced") > 0);
        bind(context, DRY_ATTEMPTS, () -> dry.attempts());
        bind(context, DRY_XP, () -> dry.xp());
        bind(context, DRY_BEST, () -> dry.best());
        bind(context, RARE_MISSED, () -> dry.missed());
        bind(context, LAST_RARE, () -> dry.last());
        bind(context, LAST_RARE_DAYS, () -> days());
        bind(context, STAKE, () -> stake());
        bind(context, SECONDS_TOTAL, () -> book.seconds());
        bind(context, PROFIT_PER_HOUR, () -> book.perHour());
        context.own(context.service(Hud.class).add(HudWidget.builder("items.experiment_profit").hiddenByDefault()
                .name("hud.items.experiment_profit").placement(Placement.screen(Anchor.TOP_RIGHT, -8, 80))
                .activity(VISIBLE).content(v -> ExperimentCard.panel(v, null))
                .preview(VISIBLE, true).preview(PROFIT_SESSION, 3200000L).preview(PROFIT_TOTAL, 8000000L)
                .preview(PER_ATTEMPT, 666667L).preview(LOOT_TOTAL, 10100000L).preview(COSTS_TOTAL, 2100000L)
                .preview(BITS_TOTAL, 950L).preview(XP_TOTAL, 8400000L).preview(ATTEMPTS_TOTAL, 12L)
                .preview(STAKE, " · 4 Metaphysical").preview(DRY_ATTEMPTS, 8L).preview(DRY_XP, 4600000L)
                .preview(SECONDS_TOTAL, 2520L).preview(PROFIT_PER_HOUR, 11400000L).build()));
        context.own((Subscription) this::removePanels);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(PET, ignored -> refreshPanels()));
        for (var option : List.of(PANEL, HOVER, PRICE, BITS_AS_COINS)) {
            context.own(settings.onChange(option, ignored -> sync()));
        }
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, CLAIMED, m -> claimed(ExperimentTask.of(m.group("task")))));
        context.own(chat.on(owner, DROP, m -> {
            if (claim != null && clock.millis() < claim.start + 3000) claim.drops.add(m.group("reward"));
        }));
        context.own(chat.on(owner, BONUS_CHARGE, m -> {
            if (!session()) return;
            long charge = m.number("charge");
            long bits = ExperimentBook.charge((int) charge);
            book.startDay(clock.instant());
            book.bits(bits);
            sync();
            triggers.fire(Id.of("items.experiment_bonus_charge"), Map.of("charge", charge, "bits", bits));
        }));
        context.on(MenuChanged.class, this::changed);
        context.on(PricesUpdated.class, e -> { if (menu != null || e.source() == PricesUpdated.Source.VALUATION) sync(); });
        context.on(PurseChanged.class, e -> {
            if (menu != null && BOTTLES.compiled().matcher(menu.title()).matches()
                    && settings.get(COUNT_BOTTLES_BOUGHT) && e.difference() < 0) {
                cost("bottles_bought", -e.difference());
            }
        });
        context.on(ItemLost.class, e -> {
            if (!session()) return;
            if (RewardPricer.BOTTLES.containsKey(e.id()) && settings.get(COUNT_BOTTLES_USED)) {
                cost("bottles_used", pricer.marketPrice(e.id(), mode()) * e.count());
            } else if ("METAPHYSICAL_SERUM".equals(e.id()) && settings.get(COUNT_SERUM)) {
                cost("serum_used", pricer.marketPrice(e.id(), mode()) * e.count());
            }
        });
        // SlotNetting pauses in menus. Its first unobstructed diff is InventoryShifted,
        // then normal ItemGained resumes. Accept only positive matching stack/pet keys.
        context.on(InventoryShifted.class, e -> {
            if (claim != null && claim.inside) e.net().forEach(this::gain);
        });
        context.on(ItemGained.class, e -> {
            gain(e.priceKey().startsWith("GUARDIAN;") ? e.priceKey() : e.id(), e.count());
            if (claim != null && claim.closed) claim.firstGain = false;
        });
        context.scheduler().every(5, this::expire);
        changed(new MenuChanged(context.service(SkyblockState.class).menu(), Optional.empty()));
        sync();
    }

    private <T> void bind(FeatureContext context, ValueKey<T> key, Supplier<T> read) {
        var publisher = context.own(values.publish(key));
        publishers.add(() -> publisher.set(read.get()));
    }

    private void cost(String kind, long coins) {
        book.startDay(clock.instant());
        book.cost(kind, coins);
        sync();
    }

    private RewardPricer.PriceMode mode() {
        return settings.get(PRICE).equals("buy") ? RewardPricer.PriceMode.BUY : RewardPricer.PriceMode.SELL;
    }

    private long days() {
        return dry.last().isEmpty() ? 0 : Math.max(0, (clock.instant().getEpochSecond() - dry.lastAt()) / 86400);
    }

    private String stake() {
        return tier == SuperpairsTier.UNKNOWN ? "" : " · " + book.store.total("attempts." + tier.id()) + " " + tier.label();
    }

    private void reset() {
        playing = null;
        menu = null;
        pending = null;
        claim = null;
        superseded.clear();
        seen.clear();
        tier = SuperpairsTier.UNKNOWN;
        boardTier = SuperpairsTier.UNKNOWN;
        consumed = false;
        sessionEnd = pendingEnd = recentUntil = 0;
        sync();
    }

    private boolean session() { return menu != null || clock.millis() < sessionEnd; }

    private static final Set<String> HOME = Set.of("dynamic", "private_island");
    private static final TitleMatch BOARD_TITLE = new TitleMatch(SuperpairsPatterns.TITLE);
    private static final TitleMatch ADDON_TITLE = new TitleMatch(ADDON);
    private static final TitleMatch OVER_TITLE = new TitleMatch(SuperpairsPatterns.OVER);
    private static final TitleMatch TABLE_TITLE = new TitleMatch(TABLE);
    private static final TitleMatch BOTTLES_TITLE = new TitleMatch(BOTTLES);

    private void changed(MenuChanged event) {
        if (!HOME.contains(values.get(SkyblockValues.ISLAND).orElse(""))) return;
        expire();
        var next = event.menu().orElse(null);
        if (menu == null && next == null) return;
        String title = next == null ? "" : next.title();
        boolean onBoard = BOARD_TITLE.test(title);
        boolean onAddon = ADDON_TITLE.test(title);
        boolean over = OVER_TITLE.test(title);
        if (!over && !onBoard && !onAddon && !TABLE_TITLE.test(title) && !BOTTLES_TITLE.test(title)) next = null;
        if (menu == null && next == null) return;
        var game = onBoard ? ExperimentTask.SUPERPAIRS : onAddon ? addonTask(title) : null;
        if (game != playing || event.opened()) {
            played();
            playing = game;
            playingSince = clock.millis();
        }
        if (menu != null && (event.opened() || next == null)) {
            sessionEnd = clock.millis() + 600000;
            if (pending != null && pendingEnd == 0) pendingEnd = clock.millis() + 60000;
            if (claim != null && claim.inside && !claim.closed) {
                claim.closed = true;
                claim.end = Math.max(claim.end, clock.millis() + 1000);
            }
            consumed = false;
        }
        menu = next;
        var board = SuperpairsPatterns.TITLE.compiled().matcher(title);
        var addon = ADDON.compiled().matcher(title);
        if (onBoard && board.matches()) {
            if (event.opened()) {
                if (pending != null && pending.task() == ExperimentTask.SUPERPAIRS) supersede();
                seen.clear();
            }
            tier = SuperpairsTier.of(board.group("tier"));
            boardTier = tier;
            for (var item : menu.items()) {
                // The other ultra-rares have no ULTRA-RARE line, only their name.
                if (RewardPricer.RARE_ITEMS.contains(pricer.id(item.name()))) rare(item.name());
                var lore = item.lore();
                if (lore.isEmpty() || !ULTRA_RARE.compiled().matcher(lore.getFirst()).matches()) continue;
                lore.stream().skip(1).filter(s -> SuperpairsPatterns.BOOK.compiled().matcher(s).matches())
                        .findFirst().ifPresent(this::rare);
            }
        } else if (onAddon && addon.matches()) {
            tier = SuperpairsTier.of(addon.group("tier"));
        } else if (over && !consumed) {
            var read = RewardScreen.read(menu).orElse(null);
            if (read != null) {
                if (read.equals(pending) && pendingEnd == 0) return;
                if (pendingEnd != 0 && !pending.equals(read)) supersede();
                pending = read;
                pendingEnd = 0;
                tier = read.tier();
            }
        }
        sync();
    }

    private static ExperimentTask addonTask(String title) {
        var addon = ADDON.compiled().matcher(title);
        return addon.matches() ? ExperimentTask.of(addon.group("task")) : null;
    }

    private void played() {
        if (playing == null) return;
        // A board left open is a break, not play.
        long millis = Math.min(LONGEST_MILLIS, Math.max(0, clock.millis() - playingSince));
        if (millis >= 1000) {
            book.played(playing, millis);
            took.put(playing, millis);
        }
        playing = null;
    }

    private void rare(String name) {
        if (!seen.add(name)) return;
        triggers.fire(Id.of("items.experiment_rare_seen"), Map.of("name", name, "tier", tier.id(),
                "dry_attempts", dry.attempts()));
        if (settings.get(RARE_ALERT)) alerts.chat("Ultra-rare reward on the board: " + name + " · " + dry.attempts() + " " + Plural.of(dry.attempts(), "attempt") + " since the last");
    }

    private static final class Claim {
        final ExperimentTask task;
        final RewardScreen.Reading reading;
        final Set<String> seen;
        final List<String> drops = new ArrayList<>();
        final Map<String, Integer> gained = new HashMap<>();
        final long start;
        final boolean inside;
        long end;
        boolean closed;
        boolean firstGain = true;
        boolean committed;

        Claim(ExperimentTask task, RewardScreen.Reading reading, Set<String> seen, long start, boolean inside) {
            this.task = task;
            this.reading = reading;
            this.seen = Set.copyOf(seen);
            this.start = start;
            this.inside = inside;
            end = start + 5000;
        }

        RewardScreen.Reading rewards() {
            return reading == null ? RewardScreen.fromChat(task, drops) : reading;
        }

        boolean needsInventory() {
            return rewards().rewards().stream().anyMatch(r ->
                    r instanceof RewardLine.Bottle || r instanceof RewardLine.Pet);
        }
    }

    private void claimed(ExperimentTask task) {
        expire();
        if (!session() || consumed || pending != null && pending.task() != task) return;
        if (claim != null) finish();
        recentUntil = clock.millis() + 60000;
        boolean sameBoard = pending == null || pending.tier() == SuperpairsTier.UNKNOWN || pending.tier() == boardTier;
        claim = new Claim(task, pending, sameBoard ? seen : Set.of(), clock.millis(), menu != null);
        if (task == ExperimentTask.SUPERPAIRS) seen.clear();
        consumed = menu != null && SuperpairsPatterns.OVER.compiled().matcher(menu.title()).matches();
        pending = null;
        pendingEnd = 0;
        if (claim.reading != null && !claim.needsInventory()) commit(claim);
        else sync();
    }

    private void gain(String key, int count) {
        if (claim == null || claim.committed || count <= 0 || key == null) return;
        if (clock.millis() >= claim.start + 5000 && !(claim.inside && claim.firstGain
                && (!claim.closed || clock.millis() < claim.end))) return;
        if (RewardPricer.BOTTLES.containsKey(key) || key.startsWith("GUARDIAN;")) {
            claim.gained.merge(key, count, Integer::sum);
        }
    }

    private void supersede() {
        superseded.addLast(pendingEnd);
        if (pending.task() == ExperimentTask.SUPERPAIRS) seen.clear();
        pendingEnd = 0;
        pending = null;
    }

    private void expire() {
        long now = clock.millis();
        if (claim != null && now >= claim.start + 3000 && (claim.committed || !claim.needsInventory()
                || now >= claim.end && (!claim.inside || claim.closed || now >= claim.start + 60000))) finish();
        if (pendingEnd != 0 && now >= pendingEnd) supersede();
        if (!superseded.isEmpty() && now >= superseded.getFirst()) {
            while (!superseded.isEmpty() && now >= superseded.getFirst()) {
                superseded.removeFirst();
                book.unclaimed();
            }
            sync();
        }
        if (active && !session() && now >= recentUntil) reset();
        else if (sessionEnd != 0 && now >= sessionEnd) {
            sessionEnd = 0;
            sync();
        }
        else if (now >= nextDayCheck) sync();
    }

    private void finish() {
        var done = claim;
        claim = null;
        if (done.reading != null && !done.drops.isEmpty()) {
            var chat = RewardScreen.fromChat(done.task, done.drops);
            if (!normalized(chat).equals(normalized(done.reading))) {
                System.getLogger(ExperimentProfit.class.getName()).log(System.Logger.Level.DEBUG,
                        "Experiment drops differ from the reward preview");
            }
        }
        if (!done.committed) commit(done);
    }

    private static List<RewardLine> normalized(RewardScreen.Reading reading) {
        return reading.rewards().stream().map(r -> r instanceof RewardLine.Xp xp
                ? new RewardLine.Xp(xp.amount(), "") : r).toList();
    }

    private void commit(Claim done) {
        done.committed = true;
        var reading = done.rewards();
        var quote = pricer.quote(reading, mode(), done.gained);
        var now = clock.instant();
        book.startDay(now);
        book.claim(reading, quote, now);
        var won = new ArrayList<String>();
        for (var reward : reading.rewards()) {
            if (reward instanceof RewardLine.Book b && done.seen.contains(b.name())) won.add(b.name());
            if (reward instanceof RewardLine.Item i && RewardPricer.RARE_ITEMS.contains(pricer.id(i.name()))) {
                won.add(i.name());
            }
        }
        var ended = dry.claimed(done.task, reading.tier(), quote.xp(), won, now);
        if (done.task == ExperimentTask.SUPERPAIRS) {
            for (String name : done.seen) {
                if (won.contains(name)) continue;
                dry.seen(name);
                if (settings.get(RARE_ALERT)) alerts.chat("Ultra-rare reward not matched: " + name);
            }
        }
        sync();
        triggers.fire(Id.of("items.experiment_claimed"), Map.of("task", done.task.id(), "tier", reading.tier().id(),
                "value", quote.loot(), "xp", quote.xp(), "rewards", (long) quote.lines().size()));
        ended.ifPresent(end -> {
            triggers.fire(Id.of("items.experiment_dry_ended"), Map.of("name", end.name(), "tier", end.tier().id(),
                    "attempts", end.attempts(), "xp", end.xp()));
            if (settings.get(RARE_ALERT)) alerts.chat("Ultra-rare reward: " + end.name() + " · after "
                    + end.attempts() + " " + Plural.of(end.attempts(), "attempt") + " · " + number(end.xp()) + " XP");
        });
        long threshold = settings.get(ALERT_VALUE);
        if (threshold > 0) for (var line : quote.lines()) {
            if (line.value() >= threshold) triggers.fire(Id.of("items.experiment_valuable"),
                    Map.of("name", line.label(), "value", line.value()));
        }
        if (settings.get(CLAIM_SUMMARY) && (done.task == ExperimentTask.SUPERPAIRS || settings.get(ADDON_SUMMARY))) {
            summary(reading, quote, ended.isPresent());
        }
    }

    private void summary(RewardScreen.Reading reading, RewardPricer.Quote quote, boolean ended) {
        String title = reading.task().label()
                + (reading.tier() == SuperpairsTier.UNKNOWN ? "" : " " + reading.tier().label());
        var text = new StringJoiner(" · ").add(title);
        // Nothing won had a price: "+0" would call it worthless.
        if (quote.loot() != 0) text.add(quote.npc() ? total(quote) : "+" + total(quote));
        else if (quote.unpriced()) text.add("no price");
        var hoverText = new StringJoiner("\n");
        var lines = quote.lines().stream().sorted(Comparator.comparingLong(RewardPricer.Priced::value).reversed()).toList();
        for (int i = 0; i < lines.size(); i++) {
            String row = (label(lines.get(i)) + " " + value(lines.get(i))).strip();
            if (i < 2) text.add(row);
            hoverText.add(row);
        }
        text.add(number(quote.xp()) + " XP");
        Long millis = took.remove(reading.task());
        if (millis != null) hoverText.add("Took " + SkyblockCalendar.countdown(Duration.ofMillis(millis)));
        hoverText.add(number(quote.xp()) + " XP").add("Profit today " + number(book.today()))
                .add(ended ? "Rare drop: yes" : "Attempts since rare drop: " + dry.attempts());
        alerts.chat(text.toString(), hoverText.toString());
    }

    private void sync() {
        active = session() || clock.millis() < recentUntil;
        preview = pending == null || pendingEnd != 0 ? null : pricer.quote(pending, mode(), Map.of());
        nextDayCheck = dry.last().isEmpty() ? Long.MAX_VALUE : (dry.lastAt() + (days() + 1) * 86400) * 1000;
        publishers.forEach(Runnable::run);
        refreshPanels();
    }

    private void removePanels() {
        if (panel != null) panel.close();
        if (hover != null) hover.close();
        panel = hover = null;
    }

    // MenuPanels caches unchanged contents and hovered slots, including empty answers.
    private void refreshPanels() {
        removePanels();
        if (menu == null) return;
        if (settings.get(PANEL)) panel = panels.add(owner, contents -> contents.menu().filter(menu::equals).isPresent()
                ? ExperimentCard.panel(values, preview) : Element.EMPTY);
        if (settings.get(HOVER) && preview != null) {
            hover = panels.addHover(owner, (current, item, shift) -> current.equals(menu)
                    && RewardScreen.item(current).filter(item::equals).isPresent()
                    ? ExperimentCard.hover(preview, dry, tier, book.store.total("unclaimed"), values.get(PET)) : Element.EMPTY);
        }
    }
}
