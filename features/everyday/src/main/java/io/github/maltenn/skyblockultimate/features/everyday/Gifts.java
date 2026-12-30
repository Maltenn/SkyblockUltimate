package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

@RegisterFeature(id = "everyday.gifts")
public final class Gifts implements Feature {
    private static final String ID = "everyday.gifts";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> HELD_ONLY = Setting.toggle(ID + ".held_only", false).onlyIf(HUD);
    public static final Setting<Long> GOAL = Setting.wholeNumber(ID + ".unique_goal", 600, 1, 5000);
    public static final Setting<Boolean> RARE_LINE = Setting.toggle(ID + ".rare_line", true);
    /** On the name plates while a gift is held: a tick for players you gifted, a star for the others, or nothing. */
    public static final Setting<String> PLAYERS = Setting.choice(ID + ".players", "done", "done", "new", "off");
    public static final Setting<Boolean> GOAL_LINE = Setting.toggle(ID + ".goal_line", true);

    public static final ValueKey<Long> USED = ValueKey.of("gifts.used", Long.class);
    public static final ValueKey<Long> USED_WHITE = ValueKey.of("gifts.used_white", Long.class);
    public static final ValueKey<Long> USED_GREEN = ValueKey.of("gifts.used_green", Long.class);
    public static final ValueKey<Long> USED_RED = ValueKey.of("gifts.used_red", Long.class);
    public static final ValueKey<Long> USED_PARTY = ValueKey.of("gifts.used_party", Long.class);
    public static final ValueKey<Long> USED_TOTAL = ValueKey.of("gifts.used_total", Long.class);
    public static final ValueKey<Long> REWARDS = ValueKey.of("gifts.rewards", Long.class);
    public static final ValueKey<Long> REWARDS_RARE = ValueKey.of("gifts.rewards_rare", Long.class);
    public static final ValueKey<Long> REWARDS_SWEET = ValueKey.of("gifts.rewards_sweet", Long.class);
    public static final ValueKey<Long> REWARDS_SANTA = ValueKey.of("gifts.rewards_santa", Long.class);
    public static final ValueKey<Long> COINS = ValueKey.of("gifts.coins", Long.class);
    public static final ValueKey<Long> ITEM_VALUE = ValueKey.of("gifts.item_value", Long.class);
    public static final ValueKey<Long> COST = ValueKey.of("gifts.cost", Long.class);
    public static final ValueKey<Long> NET = ValueKey.of("gifts.net", Long.class);
    public static final ValueKey<Long> NET_TOTAL = ValueKey.of("gifts.net_total", Long.class);
    public static final ValueKey<Long> UNPRICED = ValueKey.of("gifts.unpriced", Long.class);
    public static final ValueKey<Long> NORTH_STARS = ValueKey.of("gifts.north_stars", Long.class);
    public static final ValueKey<Long> XP = ValueKey.of("gifts.xp", Long.class);
    public static final ValueKey<Long> UNIQUE = ValueKey.of("gifts.unique", Long.class);
    public static final ValueKey<Long> UNIQUE_GOAL = ValueKey.of("gifts.unique_goal", Long.class);
    public static final ValueKey<Long> UNIQUE_LEFT = ValueKey.of("gifts.unique_left", Long.class);
    public static final ValueKey<String> LAST_REWARD = ValueKey.of("gifts.last_reward", String.class);
    public static final ValueKey<String> LAST_RARITY = ValueKey.of("gifts.last_rarity", String.class);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("gifts.active", Boolean.class);

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T previous;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void update(T value) {
            if (Objects.equals(previous, value)) return;
            previous = value;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    private final Map<ValueKey<Long>, Output<Long>> numbers = new HashMap<>();
    private Output<String> lastReward;
    private Output<String> lastRarity;
    private Output<Boolean> active;
    private InstantSource clock;
    private Prices prices;
    private Tracker tracker;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private OneVoice voice;
    private Scheduler scheduler;
    private Triggers triggers;
    private GiftBook book;
    private GiftMarks marks;
    private record Session(String profile, GiftBook book, long savedUses, long savedNet, long events) {}

    // Players hop lobbies to find new people, and every hop restarts the feature.
    private static final AcrossWarps<AtomicReference<Session>> LAST = new AcrossWarps<>(AtomicReference::new);
    private String profile;
    private boolean identified;
    private long savedUses, savedNet, events;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        scheduler = context.scheduler();
        triggers = context.service(Triggers.class);
        for (var key : List.of(USED, USED_WHITE, USED_GREEN, USED_RED, USED_PARTY, USED_TOTAL, REWARDS,
                REWARDS_RARE, REWARDS_SWEET, REWARDS_SANTA, COINS, ITEM_VALUE, COST, NET, NET_TOTAL,
                UNPRICED, NORTH_STARS, XP, UNIQUE, UNIQUE_GOAL, UNIQUE_LEFT)) {
            numbers.put(key, new Output<>(context, key));
        }
        lastReward = new Output<>(context, LAST_REWARD);
        lastRarity = new Output<>(context, LAST_RARITY);
        active = new Output<>(context, ACTIVE);
        reset();
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) load(values.get(SkyblockValues.PROFILE_ID).get());
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::load)));
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> {
            book.held(item.map(SkyblockItem::id).orElse(""), clock.millis());
            visibility();
        }));
        marks = new GiftMarks(context, PLAYERS, tracker);
        context.on(ItemLost.class, this::lost);
        context.on(MenuChanged.class, event -> {
            if (event.contentsArrived()) event.menu().ifPresent(this::menu);
        });
        var chat = context.service(ChatPatterns.class);
        var owner = context.featureId();
        context.own(chat.on(owner, GiftPatterns.REWARD, this::reward));
        context.own(chat.on(owner, GiftPatterns.UNIQUE, match -> unique(match.group("player"))));
        context.own(chat.on(owner, GiftPatterns.STARS, match -> {
            checkReset();
            book.northStars(match.number("amount"), clock.millis());
            changed();
        }));
        context.own(chat.on(owner, GiftPatterns.REFUNDED, ignored -> refund()));
        context.own(chat.on(owner, GiftPatterns.WRONG, ignored -> refund()));
        context.own(settings.onChange(GOAL, ignored -> refresh()));
        context.own(settings.onChange(HUD, ignored -> visibility()));
        context.own(settings.onChange(HELD_ONLY, ignored -> visibility()));
        context.scheduler().every(20, this::tick);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Gifts")
                .placement(Placement.below(Id.of("everyday.spooky"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(ACTIVE).happening(v -> v.get(ACTIVE).orElse(false))
                .content(GiftCard::content).preview(ACTIVE, true).preview(UNIQUE, 123L).preview(UNIQUE_GOAL, 600L)
                .preview(USED, 40L).preview(USED_WHITE, 40L).preview(COST, 1200000L)
                .preview(REWARDS, 52L).preview(ITEM_VALUE, 2300000L).preview(REWARDS_SANTA, 3L)
                .preview(NET, 1100000L).preview(NORTH_STARS, 18L).build()));
    }

    private void reset() {
        identified = false;
        profile = null;
        savedUses = savedNet = events = 0;
        book = new GiftBook();
        sampleHand();
        refresh();
    }

    private void sampleHand() {
        book.held(values.get(SkyblockValues.HELD_ITEM).map(SkyblockItem::id).orElse(""), clock.millis());
    }

    private void load(String id) {
        if (identified) return;
        identified = true;
        profile = id;
        Session before = LAST.of(values).get();
        if (events == 0 && before != null && before.profile().equals(id) && tracker.session("events") > 0) {
            book = before.book();
            savedUses = before.savedUses();
            savedNet = before.savedNet();
            events = before.events();
            sampleHand();
            refresh();
            return;
        }
        if (!book.synced) book.unique += (long) tracker.total("unique");
        if (events > 0) tracker.add("events", events);
        refresh();
    }

    // Tracker resets have no callback. Check before accepting a new line as well as on expiry.
    private void checkReset() {
        if (identified && events > 0 && tracker.session("events") == 0) {
            String id = profile;
            reset();
            load(id);
        }
    }

    private void tick() {
        checkReset();
        if (book.holding()) sampleHand();
        if (events > 0 && book.active(clock.millis())) refresh();
        else visibility();
    }

    private void changed() {
        events++;
        if (identified) tracker.add("events", 1);
        refresh();
    }

    private void lost(ItemLost loss) {
        if (!GiftBook.IDS.contains(loss.id())) return;
        checkReset();
        sampleHand();
        if (!book.lost(loss.id(), loss.count(), clock.millis())) return;
        changed();
        String type = loss.id().substring(0, loss.id().indexOf('_')).toLowerCase(Locale.ROOT);
        triggers.fire(Id.of("gifts.used"), Map.of("type", type, "session", book.uses,
                "total", identified ? (long) tracker.total("used") : book.uses));
    }

    private void refund() {
        checkReset();
        if (book.refund(clock.millis())) changed();
        else visibility();
    }

    private void reward(TextMatch match) {
        checkReset();
        var r = GiftPatterns.reward(match, prices::idForName);
        if (!book.reward(r, clock.millis())) return;
        changed();
        long coins = switch (r.kind()) {
            case "coins" -> r.amount();
            case "xp" -> 0;
            default -> Math.round(r.amount() * prices.worthOf(r.item()).orElse(0));
        };
        triggers.fire(Id.of("gifts.reward"), Map.of("rarity", r.rarity(), "kind", r.kind(), "item", r.item(),
                "amount", r.amount(), "coins", coins, "partner", r.partner(), "session", book.rewards));
        if (r.festive() && settings.get(RARE_LINE)) {
            // The collection log shows a new slot with a banner of its own.
            voice.unlessPromised(scheduler, OneVoice.drop(r.text()), () ->
                    alerts.line((r.rarity().equals("party") ? "Party" : "Santa") + " gift · " + r.text(), 2));
        }
    }

    private void menu(Menu menu) {
        if (!GiftPatterns.GENEROW.compiled().matcher(menu.title()).matches()) return;
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                var match = GiftPatterns.PLAYERS.compiled().matcher(line);
                if (match.matches()) {
                    checkReset();
                    book.synced(GiftPatterns.number(match.group("amount")), clock.millis());
                    changed();
                    return;
                }
            }
        }
    }

    private void unique(String player) {
        checkReset();
        book.unique(player, clock.millis());
        marks.gave(player);
        changed();
        long goal = settings.get(GOAL);
        triggers.fire(Id.of("gifts.unique"), Map.of("player", player, "count", book.unique,
                "left", Math.max(0, goal - book.unique)));
        if (book.unique == goal) {
            triggers.fire(Id.of("gifts.goal"), Map.of("count", goal, "goal", goal));
            if (settings.get(GOAL_LINE)) alerts.line("Goal reached · gifts for " + goal + " players", 2);
        }
    }

    private void visibility() {
        active.update(settings.get(HUD) && (book.holding() || !settings.get(HELD_ONLY))
                && book.active(clock.millis()) && (book.uses > 0 || book.rewards > 0 || book.unique > 0));
    }

    private void refresh() {
        double worth = 0;
        long missing = 0;
        for (var entry : book.items.entrySet()) {
            var price = prices.worthOf(entry.getKey());
            if (price.isPresent()) worth += entry.getValue() * price.getAsDouble();
            else missing += book.itemLines.get(entry.getKey());
        }
        double spent = 0;
        for (var entry : book.used.entrySet()) {
            spent += entry.getValue() * prices.worthOf(entry.getKey()).orElse(0);
        }
        long net = book.coins + Math.round(worth) - Math.round(spent);
        if (identified) {
            // Only commit the difference, including late prices and refunds.
            if (book.uses != savedUses) tracker.add("used", book.uses - savedUses);
            if (net != savedNet) tracker.add("net", net - savedNet);
            if (book.unique != tracker.total("unique")) tracker.replace("unique", book.unique);
            savedUses = book.uses;
            savedNet = net;
            LAST.of(values).set(new Session(profile, book, savedUses, savedNet, events));
        }
        numbers.get(USED_TOTAL).update(identified ? (long) tracker.total("used") : null);
        numbers.get(NET_TOTAL).update(identified ? (long) tracker.total("net") : null);
        numbers.get(USED).update(book.uses);
        numbers.get(USED_WHITE).update(book.used.getOrDefault("WHITE_GIFT", 0L));
        numbers.get(USED_GREEN).update(book.used.getOrDefault("GREEN_GIFT", 0L));
        numbers.get(USED_RED).update(book.used.getOrDefault("RED_GIFT", 0L));
        numbers.get(USED_PARTY).update(book.used.getOrDefault("PARTY_GIFT", 0L));
        numbers.get(REWARDS).update(book.rewards);
        numbers.get(REWARDS_RARE).update(book.rarities.getOrDefault("rare", 0L));
        numbers.get(REWARDS_SWEET).update(book.rarities.getOrDefault("sweet", 0L));
        numbers.get(REWARDS_SANTA).update(book.rarities.getOrDefault("santa", 0L) + book.rarities.getOrDefault("party", 0L));
        numbers.get(COINS).update(book.coins);
        numbers.get(ITEM_VALUE).update(Math.round(worth));
        numbers.get(COST).update(Math.round(spent));
        numbers.get(NET).update(net);
        numbers.get(UNPRICED).update(missing);
        numbers.get(NORTH_STARS).update(book.stars);
        numbers.get(XP).update(book.xp);
        numbers.get(UNIQUE).update(book.unique);
        numbers.get(UNIQUE_GOAL).update(settings.get(GOAL));
        numbers.get(UNIQUE_LEFT).update(Math.max(0, settings.get(GOAL) - book.unique));
        lastReward.update(book.last == null ? null : book.last.text());
        lastRarity.update(book.last == null ? null : book.last.rarity());
        visibility();
    }
}
