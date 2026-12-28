package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.*;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.*;

@RegisterFeature(id = "items.hoppity_rabbits")
public final class HoppityRabbits implements Feature {
    private static final TitleMatch TITLE = new TitleMatch(RabbitPatterns.HITMAN_TITLE);
    private static final String ID = "items.hoppity_rabbits";
    public static final Setting<String> STRAY_ALERT = Setting.choice(ID + ".stray_alert", "all", "off", "golden", "all");
    public static final Setting<String> STRAY_SOUND = Setting.text(ID + ".stray_sound", "ping");
    public static final Setting<String> GOLDEN_SOUND = Setting.text(ID + ".golden_sound", "rare");
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle(ID + ".highlight", true);
    public static final Setting<Boolean> SLOT_TEXT = Setting.toggle(ID + ".slot_text", true);
    public static final Setting<Boolean> STRAY_WAIT = Setting.toggle(ID + ".stray_wait", true);
    public static final ValueKey<Long> WAIT = ValueKey.of("items.stray_wait_seconds", Long.class);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", false);
    public static final Setting<Boolean> HITMAN_LINE = Setting.toggle(ID + ".hitman_line", true);
    public static final Setting<Boolean> MILESTONE_LINE = Setting.toggle(ID + ".milestone_line", true);

    public static final ValueKey<Long> STRAYS = ValueKey.of("items.strays_session", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("items.strays_total", Long.class);
    public static final ValueKey<Long> GOLDEN = ValueKey.of("items.strays_golden_session", Long.class);
    public static final ValueKey<Long> ESCAPED = ValueKey.of("items.strays_escaped_session", Long.class);
    public static final ValueKey<Long> CHOCOLATE = ValueKey.of("items.stray_chocolate_session", Long.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("items.stray_seconds_session", Long.class);
    public static final ValueKey<String> LAST = ValueKey.of("items.stray_last", String.class);
    public static final ValueKey<Long> EGGS = ValueKey.of("items.hitman_eggs", Long.class);
    public static final ValueKey<Long> SLOTS = ValueKey.of("items.hitman_slots", Long.class);
    public static final ValueKey<Long> MAX = ValueKey.of("items.hitman_slots_max", Long.class);
    public static final ValueKey<Long> OPEN = ValueKey.of("items.hitman_open_slots", Long.class);
    /** Eggs he took since the last look, present while the numbers are worked out and not read. */
    public static final ValueKey<Long> TAKEN = ValueKey.of("items.hitman_taken_since", Long.class);
    /** Epoch seconds. */
    public static final ValueKey<Long> FULL = ValueKey.of("items.hitman_full_since", Long.class);
    public static final ValueKey<Boolean> ABOUT = ValueKey.of("items.hitman_about", Boolean.class);
    static final ValueKey<AttributeLevels> ATTR = ValueKey.of("foraging.attr_table", AttributeLevels.class);
    /** News of a full Hitman is worth a line this long: across a warp, not at the next login. */
    private static final Duration FULL_NEWS = Duration.ofMinutes(5);
    public static final ValueKey<Long> NEXT_SLOT = ValueKey.of("items.hitman_next_slot_seconds", Long.class);
    public static final ValueKey<Long> ALL_SLOTS = ValueKey.of("items.hitman_all_slots_seconds", Long.class);
    public static final ValueKey<Double> COST = ValueKey.of("items.hitman_cost_left", Double.class);
    public static final ValueKey<Double> NEXT_COST = ValueKey.of("items.hitman_next_cost", Double.class);
    public static final ValueKey<Long> ALL_TIME = ValueKey.of("items.chocolate_all_time", Long.class);
    public static final ValueKey<Long> CLAIMABLE = ValueKey.of("items.chocolate_milestones_claimable", Long.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("items.chocolate_next_milestone", Long.class);
    public static final ValueKey<Long> ETA = ValueKey.of("items.chocolate_next_milestone_seconds", Long.class);
    public static final ValueKey<Long> SHOP_LEFT = ValueKey.of("items.shop_next_milestone_left", Long.class);

    private final Map<ValueKey<Long>, ValuePublisher<Long>> numbers = new LinkedHashMap<>();
    private ValuePublisher<Double> cost, nextCost;
    private ValuePublisher<String> last;
    private ValuePublisher<Boolean> about;
    private Settings settings;
    private Subscription marks;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private String profile;
    private final StrayWatch watch = new StrayWatch();
    private HitmanState hitman;
    private HitmanState.Fill fill = HitmanState.Fill.NONE;
    private HitmanState filled;
    private MissedEggs filledFrom;
    private long filledRest;
    private ChocolateWallet wallet;
    private MilestoneBook book = new MilestoneBook();
    private final Set<String> announced = new HashSet<>();
    private MilestoneBook.Goal target;
    private boolean waiting;
    private Instant waitUntil;
    private Instant readyAt, lastClaim;
    private long burst;
    private boolean insideHitman, factory, readMilestones;

    @Override
    public void activate(FeatureContext context) {
        var owner = context.featureId();
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(owner);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        for (var key : List.of(WAIT, STRAYS, TOTAL, GOLDEN, ESCAPED, CHOCOLATE, SECONDS, EGGS, SLOTS, MAX,
                OPEN, TAKEN, FULL, NEXT_SLOT, ALL_SLOTS, ALL_TIME, CLAIMABLE, NEXT, ETA, SHOP_LEFT)) {
            numbers.put(key, context.own(values.publish(key)));
        }
        cost = context.own(values.publish(COST));
        nextCost = context.own(values.publish(NEXT_COST));
        last = context.own(values.publish(LAST));
        about = context.own(values.publish(ABOUT));
        for (var setting : List.of(STRAY_ALERT, STRAY_SOUND, GOLDEN_SOUND, HIGHLIGHT, SLOT_TEXT,
                PANEL, HITMAN_LINE, MILESTONE_LINE)) settings.get(setting);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Strays and Hitman")
                .placement(Placement.below(Id.of("items.chocolate_shop"), 4)).hiddenByDefault()
                .show(Show.WHEN_ACTIVE).happening(r -> hunt(clock.instant())
                        && (r.get(EGGS).orElse(0L) > 0 || r.get(ETA).orElse(Long.MAX_VALUE) < 3600))
                .content(RabbitCards::hud).preview(EGGS, 5L).preview(OPEN, 3L)
                .preview(ALL_SLOTS, 1280L).preview(ETA, 320L).build()));
        context.own(context.service(MenuPanels.class).add(owner, contents -> {
            var menu = contents.menu().orElse(null);
            if (menu == null) return Element.EMPTY;
            if (!settings.get(PANEL)) return menu.type().equals("chocolate_factory")
                    ? RabbitCards.waitOnly(values) : Element.EMPTY;
            if (menu.type().equals("chocolate_factory")) return RabbitCards.factory(values, tracker);
            return isHitman(menu) ? RabbitCards.hitman(hitman) : Element.EMPTY;
        }));
        var overlays = context.service(SlotOverlays.class);
        Runnable refresh = () -> {
            if (marks != null) marks.close();
            marks = overlays.addMenuSlots(owner, (item, menu) ->
                    RabbitCards.mark(item, menu, hitman, settings.get(HIGHLIGHT), settings.get(SLOT_TEXT)));
        };
        refresh.run();
        context.own(() -> marks.close());
        context.own(settings.onChange(HIGHLIGHT, ignored -> refresh.run()));
        context.own(settings.onChange(SLOT_TEXT, ignored -> refresh.run()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, RabbitPatterns.HITMAN_EGG, m -> {
            claim();
            startWait();
        }));
        context.own(chat.on(owner, HoppityEggPatterns.FOUND, m -> startWait()));
        context.own(chat.on(owner, HoppityEggPatterns.VISITOR, m -> startWait()));
        context.own(settings.onChange(STRAY_WAIT, enabled -> { if (!enabled) endWait(); }));
        context.on(ServerChanged.class, ignored -> endWait());
        context.on(MenuChanged.class, event -> {
            if (event.opened() || event.menu().isEmpty()) close();
            event.menu().ifPresent(m -> read(m, true));
        });
        context.on(GameContextChanged.class, event -> {
            close();
            endWait();
            baseline();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.own(values.observe(ChocolateShop.SPENT, ignored -> shop()));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.service(SkyblockState.class).menu().ifPresent(m -> read(m, false));
        baseline();
        context.scheduler().every(20, this::tick);
    }

    private static boolean hunt(Instant now) {
        return SkyblockEvent.HOPPITYS_HUNT.current(now).isActive(now);
    }

    private static boolean isHitman(Menu menu) {
        return TITLE.test(menu.title());
    }

    private void startWait() {
        if (!settings.get(STRAY_WAIT)) return;
        waiting = true;
        waitUntil = null;
        if (factory) updateWait(clock.instant());
    }

    private void updateWait(Instant now) {
        if (waitUntil == null) waitUntil = now.plusSeconds(30);
        long millis = Duration.between(now, waitUntil).toMillis();
        if (millis <= 0) endWait();
        else numbers.get(WAIT).set((millis + 999) / 1000);
    }

    private void endWait() {
        waiting = false;
        waitUntil = null;
        numbers.get(WAIT).clear();
    }

    private void close() {
        if (waitUntil != null && !clock.instant().isBefore(waitUntil)) waiting = false;
        waitUntil = null;
        numbers.get(WAIT).clear();
        watch.reset();
        insideHitman = factory = false;
    }

    private void identify(String id) {
        if (Objects.equals(profile, id)) return;
        if (profile != null) {
            close();
            endWait();
            burst = 0;
            wallet = null;
            hitman = null;
            book = new MilestoneBook();
            readMilestones = false;
            announced.clear();
            numbers.values().forEach(ValuePublisher::clear);
            last.clear();
            about.clear();
            cost.clear();
            nextCost.clear();
        }
        profile = id;
        if (id != null) {
            if (wallet == null) wallet = tracker.label("all_time").flatMap(ChocolateWallet::decode).orElse(null);
            var saved = tracker.label("hitman").flatMap(HitmanState::decode).orElse(null);
            hitman = hitman == null ? saved : hitman.withCosts(saved);
            if (book.empty()) book = MilestoneBook.decode(tracker.label("goals").orElse(""));
            tracker.label("announced").ifPresent(s -> announced.addAll(List.of(s.split(","))));
            save();
        }
        baseline();
    }

    private void save() {
        if (profile == null) return;
        if (hitman != null) tracker.setLabel("hitman", hitman.encode());
        if (wallet != null) tracker.setLabel("all_time", wallet.encode());
        if (!book.empty()) tracker.setLabel("goals", book.encode());
        if (!announced.isEmpty()) tracker.setLabel("announced", String.join(",", announced));
    }

    private void baseline() {
        readyAt = null;
        target = null;
        publish(clock.instant(), false);
    }

    private void read(Menu menu, boolean live) {
        factory = menu.type().equals("chocolate_factory");
        insideHitman = isHitman(menu);
        if (factory && waiting && waitUntil == null) updateWait(clock.instant());
        if (menu.items().isEmpty()) return;
        Instant now = clock.instant();
        if (factory) {
            var rate = ChocolateRead.factory(menu).map(ChocolateRead.Factory::perSecond).orElse(OptionalDouble.empty());
            wallet = MilestoneBook.factory(menu, rate, now).orElse(wallet);
            for (var event : watch.update(menu.items(), rate, now.toEpochMilli())) handle(event, rate.orElse(0));
        } else if (ItemMatches.matches(RabbitPatterns.MILESTONE_TITLE, menu.title(), "Milestones")) {
            var page = book.read(menu);
            if (!page.isEmpty()) readMilestones = true;
            for (var goal : page) if (goal.claimable()) announce(goal, live);
        } else if (!insideHitman) return;
        if (factory || insideHitman) {
            hitman = HitmanState.read(menu, factory, now, hitman);
            alerts.settled("hitman_full");
        }
        save();
        publish(now, live);
    }

    private void handle(StrayWatch.Event event, double rate) {
        if (waiting && (event instanceof StrayWatch.Seen || event instanceof StrayWatch.Caught)) endWait();
        switch (event) {
            case StrayWatch.Seen seen -> {
                String mode = settings.get(STRAY_ALERT);
                if (mode.equals("all") || mode.equals("golden") && seen.golden()) {
                    var sound = seen.golden() ? GOLDEN_SOUND : STRAY_SOUND;
                    String spec = settings.get(sound);
                    SoundChoice.parse(spec.isBlank() ? sound.defaultValue() : spec)
                            .filter(s -> s.kind() != SoundChoice.Kind.NONE).ifPresent(alerts::play);
                }
                triggers.fire(Id.of("items.stray_seen"), Map.of("golden", seen.golden(),
                        "kind", seen.kind(), "slot", (long) seen.slot()));
            }
            case StrayWatch.Caught caught -> {
                tracker.add("strays", 1);
                boolean golden = !caught.goldenKind().isEmpty();
                if (golden) {
                    tracker.add("strays_golden", 1);
                    tracker.add("golden_" + caught.goldenKind(), 1);
                }
                long seconds = rate > 0 ? Math.round(caught.chocolate() / rate) : 0;
                tracker.add("stray_chocolate", caught.chocolate());
                tracker.add("stray_seconds", seconds);
                last.set(golden ? caught.goldenKind() : caught.rabbit());
                counters();
                triggers.fire(Id.of("items.stray_caught"), Map.of("rabbit", caught.rabbit(), "kind", caught.kind(),
                        "chocolate", caught.chocolate(), "seconds", seconds, "count", (long) tracker.session("strays")));
            }
            case StrayWatch.Escaped escaped -> {
                tracker.add("strays_escaped", 1);
                counters();
                triggers.fire(Id.of("items.stray_escaped"), Map.of("golden", escaped.golden(),
                        "count", (long) tracker.session("strays_escaped")));
            }
        }
    }

    private void counters() {
        long count = (long) tracker.session("strays");
        if (count == 0) last.clear();
        numbers.get(STRAYS).set(count);
        numbers.get(TOTAL).set((long) tracker.total("strays"));
        numbers.get(GOLDEN).set((long) tracker.session("strays_golden"));
        numbers.get(ESCAPED).set((long) tracker.session("strays_escaped"));
        numbers.get(CHOCOLATE).set((long) tracker.session("stray_chocolate"));
        numbers.get(SECONDS).set((long) tracker.session("stray_seconds"));
    }

    private void claim() {
        var now = clock.instant();
        flush(now);
        lastClaim = now;
        burst++;
        tracker.add("hitman_claims", 1);
        if (hitman != null) {
            hitman = hitman.claim(now, slotSeconds());
            save();
            publish(now, true);
        }
    }

    private void flush(Instant now) {
        if (burst > 0 && !now.isBefore(lastClaim.plusSeconds(2))) {
            triggers.fire(Id.of("items.hitman_claimed"), Map.of("count", burst));
            burst = 0;
        }
    }

    private void tick() {
        var now = clock.instant();
        flush(now);
        if (waiting && factory) updateWait(now);
        if (factory) for (var event : watch.expire(now.toEpochMilli())) handle(event, 0);
        publish(now, true);
    }

    private void positive(ValueKey<Long> key, long value) {
        if (value > 0) numbers.get(key).set(value);
        else numbers.get(key).clear();
    }

    private void publish(Instant now, boolean live) {
        counters();
        if (hitman != null) publishHitman(now, live);
        if (readMilestones) numbers.get(CLAIMABLE).set(book.claimable());
        shop();
        if (wallet == null) return;
        long cap = settings.get(ChocolateShop.ESTIMATE_MINUTES);
        var source = wallet;
        var production = values.get(ChocolateShop.PRODUCTION);
        if (!factory && production.isPresent() && production.get() != wallet.reading().perSecond().orElse(-1)) {
            var rate = OptionalDouble.of(production.get());
            source = new ChocolateWallet(new ChocolateRead.Factory(wallet.reading().balance(), rate), wallet.at(), 0);
        }
        var estimate = source.estimate(now, cap);
        numbers.get(ALL_TIME).set(estimate.balance());
        boolean fresh = estimate.age().compareTo(Duration.ofMinutes(cap)) <= 0;
        if (live && target != null && fresh && estimate.balance() >= target.requirement()) announce(target, true);
        target = book.nextFactory(estimate.balance()).orElse(null);
        positive(NEXT, target == null ? 0 : target.requirement());
        positive(ETA, !fresh || target == null ? 0 : MilestoneBook.secondsTo(target, estimate).orElse(0));
    }

    private void shop() {
        long spent = values.get(ChocolateShop.SPENT).orElse(-1L);
        positive(SHOP_LEFT, spent < 0 ? 0 : book.nextShop(spent).map(g -> g.requirement() - spent).orElse(0L));
    }

    /** Shorter with the Hitman Cooldown attribute, as far as its level was seen. */
    private long slotSeconds() {
        return HitmanState.slotSeconds(values.get(ATTR).map(table -> table.byShard().get("SHARD_RABBIT_MAFIOSO"))
                .filter(AttributeLevels.Level::enabled).map(AttributeLevels.Level::level).orElse(0));
    }

    private void publishHitman(Instant now, boolean live) {
        var missed = values.get(MissedEggs.KEY).filter(m -> m.profile().equals(profile)).orElse(null);
        long rest = slotSeconds();
        if (filled != hitman || filledFrom != missed || filledRest != rest) {
            fill = missed == null ? HitmanState.Fill.NONE : hitman.fill(missed.eggs(), rest);
            filled = hitman;
            filledFrom = missed;
            filledRest = rest;
        }
        // The Hunt before this one, or the last one while none runs.
        var hunt = SkyblockEvent.HOPPITYS_HUNT.current(now);
        boolean old = hitman.before(hunt.end().minusSeconds(SkyblockCalendar.YEAR_SECONDS))
                // The eggs are followed by world.hoppity_eggs, which may be off.
                || missed == null && profile != null && hunt.isActive(now) && hitman.unfollowed(hunt.start(), now);
        long eggs = hitman.eggsNow() + fill.taken();
        // After a Hunt nobody followed, the eggs last read are the least he can hold, and none read says nothing.
        if (old && eggs == 0) numbers.get(EGGS).clear();
        else if (hitman.eggs() >= 0) numbers.get(EGGS).set(eggs);
        if (hitman.purchased() >= 0) {
            numbers.get(SLOTS).set(hitman.purchased());
            numbers.get(MAX).set(hitman.max());
            if (old) numbers.get(OPEN).clear();
            else if (hitman.eggs() >= 0) numbers.get(OPEN).set(Math.max(0, hitman.openSlots(now, rest) - fill.taken()));
        }
        if (old || fill.taken() > 0) numbers.get(TAKEN).set(fill.taken());
        else numbers.get(TAKEN).clear();
        if (fill.about()) about.set(true);
        else about.clear();
        positive(FULL, fill.full().map(Instant::getEpochSecond).orElse(0L));
        boolean told = full(now, live, eggs);
        positive(NEXT_SLOT, hitman.secondsToNextSlot(now, rest));
        positive(ALL_SLOTS, hitman.secondsToAllSlots(now));
        if (hitman.slotCosts().isEmpty()) {
            cost.clear();
            nextCost.clear();
        } else {
            cost.set(hitman.costLeft());
            nextCost.set(hitman.nextCost());
        }
        if (live && readyAt != null && !now.isBefore(readyAt) && hitman.secondsToAllSlots(now) == 0
                && eggs > 0 && !insideHitman && hunt(now)) {
            if (settings.get(HITMAN_LINE) && !told) alerts.line("Hitman · " + (old ? "at least " : fill.about() ? "about " : "") + eggs + (eggs == 1 ? " egg" : " eggs") + " to claim · /cf", 3);
            triggers.fire(Id.of("items.hitman_ready"), old ? Map.of("eggs", eggs)
                    : Map.of("eggs", eggs, "open_slots", Math.max(0, hitman.openSlots(now, rest) - fill.taken())));
        }
        readyAt = hitman.allSlotsAt().filter(at -> at.isAfter(now)).orElse(null);
    }

    /** Says once that the last slot went, while more eggs come. Returns whether it did. */
    private boolean full(Instant now, boolean live, long eggs) {
        if (fill.full().isEmpty() || !live || profile == null || factory || insideHitman || !hunt(now)) return false;
        var since = fill.full().get();
        String word = Long.toString(since.getEpochSecond());
        if (word.equals(tracker.label("hitman_full").orElse(""))) return false;
        tracker.setLabel("hitman_full", word);
        if (since.plus(FULL_NEWS).isBefore(now)) return false;
        triggers.fire(Id.of("items.hitman_full"), Map.of("eggs", eggs, "sure", !fill.about()));
        if (!settings.get(HITMAN_LINE)) return false;
        String state = fill.about() ? "Hitman should be full" : "Hitman is full";
        if (!alerts.hold("hitman_full", state + " · /cf", false)) {
            alerts.line(state + " · eggs from now on are lost · /cf", 4);
        }
        return true;
    }

    private void announce(MilestoneBook.Goal goal, boolean live) {
        if (!announced.add(goal.key()) || !live) return;
        save();
        if (settings.get(MILESTONE_LINE)) alerts.line("Chocolate milestone ready · /cf", 3);
        var fields = new HashMap<String, Object>();
        fields.put("kind", goal.kind());
        if (goal.number() > 0) fields.put("number", (long) goal.number());
        triggers.fire(Id.of("items.chocolate_milestone_ready"), fields);
    }
}
