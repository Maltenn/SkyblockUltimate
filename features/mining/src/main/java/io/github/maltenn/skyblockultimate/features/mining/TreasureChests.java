package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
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
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.mining.ChestBook.Chest;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Discovery chat owns the timer. The placed scan only supplies evidence about its block. */
@RegisterFeature(id = "mining.treasure_chests", islands = {MiningTab.CRYSTAL_HOLLOWS, MiningTab.DWARVEN_MINES, "dwarven_mines"})
public final class TreasureChests implements Feature {
    private static final String ID = "mining.treasure_chests";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(ID + ".outline", true);
    public static final Setting<Boolean> LABEL = Setting.toggle(ID + ".label", true);
    public static final Setting<Boolean> THROUGH_WALLS = Setting.toggle(ID + ".through_walls", false).more();
    public static final Setting<Long> MAX_MARKED = Setting.wholeNumber(ID + ".max_marked", 6, 1, 20);
    public static final Setting<Long> LIFETIME_SECONDS = Setting.wholeNumber(ID + ".lifetime", 60, 20, 180);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Long> ENDING_SECONDS = Setting.wholeNumber(ID + ".ending", 10, 0, 30);
    public static final Setting<Long> ALERT_RANGE = Setting.wholeNumber(ID + ".alert_range", 24, 4, 64);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final Setting<Boolean> QUIET_DISCOVERY = Setting.toggle(ID + ".quiet_discovery", false);
    public static final Setting<Boolean> QUIET_OPENING = Setting.toggle(ID + ".quiet_opening", false);
    public static final Setting<Boolean> FOUND_ALERT = Setting.toggle(ID + ".found_alert", false);
    public static final Setting<Boolean> COUNT_LOOT = Setting.toggle(ID + ".count_loot", true).more();

    public static final ValueKey<Long> OPEN = ValueKey.of("mining.chests_open", Long.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("mining.chests_next", Long.class);
    public static final ValueKey<Double> NEAREST = ValueKey.of("mining.chests_nearest", Double.class);
    public static final ValueKey<Boolean> ENDING = ValueKey.of("mining.chests_ending", Boolean.class);
    public static final ValueKey<Boolean> SHOW = ValueKey.of("mining.chests_show", Boolean.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("mining.chests_session", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("mining.chests_per_hour", Long.class);
    public static final ValueKey<Long> EXPIRED_SESSION = ValueKey.of("mining.chests_expired_session", Long.class);
    public static final ValueKey<Long> FOUND_SESSION = ValueKey.of("mining.chests_found_session", Long.class);
    public static final ValueKey<Long> POWDER_SESSION = ValueKey.of("mining.chests_powder_session", Long.class);
    public static final ValueKey<Long> POWDER_PER_CHEST = ValueKey.of("mining.chests_powder_per_chest", Long.class);
    public static final ValueKey<Long> LIFETIME = ValueKey.of("mining.chests_lifetime", Long.class);
    public static final ValueKey<Boolean> LIFETIME_LEARNED = ValueKey.of("mining.chests_lifetime_learned", Boolean.class);
    public static final ValueKey<Long> LOOT_SESSION = ValueKey.of("mining.chests_loot_session", Long.class);

    public static final ValueKey<Long> COINS = ValueKey.of("mining.chests_coins", Long.class);
    public static final ValueKey<Long> COINS_PER_HOUR = ValueKey.of("mining.chests_coins_per_hour", Long.class);
    public static final ValueKey<Long> COINS_PER_CHEST = ValueKey.of("mining.chests_coins_per_chest", Long.class);
    public static final ValueKey<Long> COINS_TOTAL = ValueKey.of("mining.chests_coins_total", Long.class);
    public static final ValueKey<String> TOP = ValueKey.of("mining.chests_top", String.class);
    public static final ValueKey<Boolean> COINS_PARTIAL = ValueKey.of("mining.chests_coins_partial", Boolean.class);

    private ValuePublisher<Long> open;
    private ValuePublisher<Long> next;
    private ValuePublisher<Double> nearest;
    private ValuePublisher<Boolean> ending;
    private ValuePublisher<Boolean> show;
    private ValuePublisher<Long> session;
    private ValuePublisher<Long> perHour;
    private ValuePublisher<Long> expiredSession;
    private ValuePublisher<Long> foundSession;
    private ValuePublisher<Long> powderSession;
    private ValuePublisher<Long> powderPerChest;
    private ValuePublisher<Long> lifetime;
    private ValuePublisher<Boolean> lifetimeLearned;
    private ValuePublisher<Long> lootSession;

    private ValuePublisher<Long> coins, coinsPerHour, coinsPerChest, coinsTotal;
    private ValuePublisher<String> top;
    private ValuePublisher<Boolean> coinsPartial;

    private final ChestBook book = new ChestBook();
    private ChestSounds sounds;
    private final Set<Integer> warned = new HashSet<>();
    private ChestReward rewards = new ChestReward();
    private InstantSource clock;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private Subscription need;
    private Subscription watch;
    private Tracker tracker;
    private LootLog log;
    private Prices prices;
    private Triggers triggers;
    private Alerts alerts;
    private Settings settings;
    private Vec3 player = new Vec3(0, 0, 0);
    private long seconds;
    private long threshold;
    private long openedLeft;
    private boolean reading;

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        open = context.own(values.publish(OPEN));
        next = context.own(values.publish(NEXT));
        nearest = context.own(values.publish(NEAREST));
        ending = context.own(values.publish(ENDING));
        show = context.own(values.publish(SHOW));
        session = context.own(values.publish(SESSION));
        perHour = context.own(values.publish(PER_HOUR));
        expiredSession = context.own(values.publish(EXPIRED_SESSION));
        foundSession = context.own(values.publish(FOUND_SESSION));
        powderSession = context.own(values.publish(POWDER_SESSION));
        powderPerChest = context.own(values.publish(POWDER_PER_CHEST));
        lifetime = context.own(values.publish(LIFETIME));
        lifetimeLearned = context.own(values.publish(LIFETIME_LEARNED));
        lootSession = context.own(values.publish(LOOT_SESSION));
        coins = context.own(values.publish(COINS));
        coinsPerHour = context.own(values.publish(COINS_PER_HOUR));
        coinsPerChest = context.own(values.publish(COINS_PER_CHEST));
        coinsTotal = context.own(values.publish(COINS_TOTAL));
        top = context.own(values.publish(TOP));
        coinsPartial = context.own(values.publish(COINS_PARTIAL));
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        sounds = new ChestSounds(context, book);
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(this::disarm);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        log = new LootLog(tracker, "log");
        context.own(context.service(ModCommands.class).add(context.featureId(), "chests",
                new LootCommand("chests", "treasure chest", log, Map.of())));
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        settings = context.service(Settings.class);
        for (var setting : List.of(HUD, OUTLINE, LABEL, THROUGH_WALLS, MAX_MARKED, LIFETIME_SECONDS,
                LEARN, ENDING_SECONDS, ALERT_RANGE, SOUND, FOUND_ALERT, COUNT_LOOT)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        reload();
        context.on(ProfileChanged.class, ignored -> reload());
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reload()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> clear()));
        context.on(GameContextChanged.class, ignored -> clear());
        context.on(BlockBroken.class, event -> book.broke(event.position(), event.atMillis()));
        context.on(MobsUpdated.class, ignored -> scan());
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), ChestPatterns.FOUND, ignored -> found()));
        for (var pattern : List.of(ChestPatterns.OPENED, ChestPatterns.LOOT, ChestPatterns.REWARD, ChestPatterns.END)) {
            context.own(chat.on(context.featureId(), pattern, this::rewardLine));
        }
        context.own(triggers.listen(Id.of("mining.chests_reset"), ignored -> {
            tracker.resetSession();
            rewards = new ChestReward();
            reading = false;
            publish(clock.millis());
        }));
        context.scheduler().every(20, this::tick);
        context.own(context.service(Hud.class).add(widget()));
    }

    private void reload() {
        book.restore(tracker.label("lifetimes").orElse(""));
        clear();
    }

    private void clear() {
        book.clear();
        sounds.clear();
        warned.clear();
        rewards = new ChestReward();
        reading = false;
        disarm();
        configure();
    }

    private void configure() {
        threshold = settings.get(ENDING_SECONDS);
        long fallback = settings.get(LIFETIME_SECONDS);
        seconds = settings.get(LEARN) ? book.lifetime(fallback) : fallback;
        long now = clock.millis();
        publish(now);
        draw(now);
    }

    private void found() {
        long now = clock.millis();
        sounds.found(false);
        book.found(now);
        tracker.add("found", 1);
        if (need == null) {
            need = mobs.need();
            watch = mobs.watchBlocks(Set.of("minecraft:chest"));
        }
        if (settings.get(FOUND_ALERT)) alerts.line("Treasure chest · " + seconds + "s", 2);
        publish(now);
    }

    private void disarm() {
        if (watch != null) watch.close();
        if (need != null) need.close();
        watch = need = null;
    }

    private void scan() {
        if (need == null || mobs.player().isEmpty()) return;
        player = mobs.player().orElseThrow();
        long now = clock.millis();
        if (!mobs.blocksAvailable()) book.unavailable();
        book.scan(mobs.blocksAvailable() ? mobs.blocks() : List.of(), player, now);
        update(now, true);
    }

    private void tick() {
        if (!reading && need == null) return;
        long now = clock.millis();
        if (reading) rewards.expire(now).ifPresent(this::finish);
        if (need == null) return;
        book.tick(now, seconds);
        update(now, false);
    }

    private void rewardLine(TextMatch line) {
        var key = line.pattern().key();
        boolean treasure = key.equals(ChestPatterns.OPENED.key());
        boolean header = treasure || key.equals(ChestPatterns.LOOT.key());
        if (!reading && !header) return;
        long now = clock.millis();
        rewards.accept(line, now).ifPresent(this::finish);
        if (!header) return;
        reading = true;
        if (treasure) {
            sounds.opened(false);
            var chest = book.opened(player, now);
            openedLeft = chest.map(c -> ChestBook.left(c, c.endedAt(), seconds)).orElse(0L);
            if (chest.isEmpty()) tracker.add("opened", 1);
            update(now, true);
        }
    }

    private void finish(ChestReward.Reward reward) {
        reading = false;
        var worth = ChestWorth.of(reward.items(), prices);
        long total = reward.powder().values().stream().mapToLong(Long::longValue).sum();
        if (reward.loot()) {
            if (settings.get(COUNT_LOOT)) {
                tracker.add("loot", 1);
                worth.recordTo(tracker);
            }
            publish(clock.millis());
            triggers.fire(Id.of("mining.chest_loot"), Map.of("powder", total, "coins", worth.coins()));
        } else {
            tracker.add("rewarded", 1);
            worth.recordTo(tracker);
            tracker.add("chest_coins", worth.coins());
            log.add("Chest", reward.items(), worth.coins(), worth.known(), worth.best());
            reward.powder().forEach((kind, amount) -> tracker.add("powder." + kind, amount));
            publish(clock.millis());
            triggers.fire(Id.of("mining.chest_opened"), Map.of("seconds_left", openedLeft,
                    "powder", total, "coins", worth.coins(), "kinds", String.join(",", reward.powder().keySet())));
        }
    }

    private void update(long now, boolean refreshShapes) {
        for (var change : book.drain()) {
            Chest chest = change.chest();
            switch (chest.state()) {
                case LOCKED -> {
                    Map<String, Object> fields = new HashMap<>();
                    fields.put("guessed", chest.guessed());
                    fields.put("lifetime", seconds);
                    chest.block().ifPresent(p -> {
                        fields.put("x", (long) p.x());
                        fields.put("y", (long) p.y());
                        fields.put("z", (long) p.z());
                    });
                    triggers.fire(Id.of("mining.chest_found"), fields);
                }
                case LOST -> triggers.fire(Id.of("mining.chest_lost"),
                        Map.of("seconds_left", ChestBook.left(chest, now, seconds)));
                case OPENED -> {
                    tracker.add("opened", 1);
                    warned.remove(chest.id());
                }
                case EXPIRED -> {
                    tracker.add("expired", 1);
                    warned.remove(chest.id());
                    if (change.measured()) {
                        tracker.setLabel("lifetimes", book.samples());
                        if (settings.get(LEARN)) seconds = book.lifetime(settings.get(LIFETIME_SECONDS));
                    }
                    triggers.fire(Id.of("mining.chest_expired"), Map.of(
                            "age", (chest.endedAt() - chest.foundAt()) / 1000, "learned", change.measured()));
                }
            }
        }
        if (book.locked().isEmpty()) {
            disarm();
            shapes.set(List.of());
        } else if (refreshShapes) {
            draw(now);
        }
        publish(now);
        if (threshold > 0) {
            for (Chest chest : book.locked()) {
                long left = ChestBook.left(chest, now, seconds);
                if (left > threshold || warned.contains(chest.id())) continue;
                double distance = chest.distance(player);
                if (chest.state() != ChestBook.State.LOST && distance > settings.get(ALERT_RANGE)) continue;
                warned.add(chest.id());
                alerts.line("Treasure chest: " + left + "s left", 3);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                triggers.fire(Id.of("mining.chest_ending"), Map.of("seconds", left, "distance", distance));
            }
        }
    }

    private void draw(long now) {
        boolean outline = settings.get(OUTLINE);
        boolean label = settings.get(LABEL);
        if (!outline && !label) {
            shapes.set(List.of());
            return;
        }
        boolean throughWalls = settings.get(THROUGH_WALLS);
        List<Shape> output = new ArrayList<>();
        for (var chest : book.locked().stream().filter(book::visible)
                .sorted(Comparator.comparingDouble(c -> c.distance(player))).limit(settings.get(MAX_MARKED)).toList()) {
            var p = chest.block().orElseThrow();
            var box = Box.block((int) p.x(), (int) p.y(), (int) p.z());
            boolean walls = !chest.guessed() && throughWalls;
            long left = ChestBook.left(chest, now, seconds);
            int color = left <= threshold ? 0x90FF514E : left * 2 <= seconds ? 0x90FFBC45 : 0x90449AFF;
            if (outline) output.add(new Shape.Outline(box.grow(0.02), color, false, walls));
            if (label) {
                output.add(new Shape.Label(box.center().add(0, 1.2, 0), left + "s", color, walls, false));
            }
        }
        shapes.set(output);
    }

    private void publish(long now) {
        long count = book.locked().size();
        open.set(count);
        show.set(settings.get(HUD) && count > 0);
        var remaining = book.soonest(now).map(c -> ChestBook.left(c, now, seconds));
        remaining.ifPresentOrElse(next::set, next::clear);
        ending.set(remaining.isPresent() && remaining.get() <= threshold);
        book.nearest(player).ifPresentOrElse(c -> nearest.set(Math.round(c.distance(player) * 10) / 10.0),
                nearest::clear);
        lifetime.set(seconds);
        lifetimeLearned.set(settings.get(LEARN) && book.learned());
        session.set((long) tracker.session("opened"));
        perHour.set(Math.round(tracker.perHour("opened")));
        expiredSession.set((long) tracker.session("expired"));
        foundSession.set((long) tracker.session("found"));
        lootSession.set((long) tracker.session("loot"));
        long total = tracker.sessionCounters().stream().filter(k -> k.startsWith("powder."))
                .mapToLong(k -> (long) tracker.session(k)).sum();
        powderSession.set(total);
        long rewarded = (long) tracker.session("rewarded");
        if (rewarded > 0) {
            powderPerChest.set(total / rewarded);
            coinsPerChest.set(Math.round(tracker.session("chest_coins") / rewarded));
        } else {
            powderPerChest.clear();
            coinsPerChest.clear();
        }
        coins.set(Math.round(tracker.session("coins")));
        coinsPerHour.set(Math.round(tracker.perHour("coins")));
        coinsTotal.set(Math.round(tracker.total("coins")));
        coinsPartial.set(tracker.session(ChestWorth.PARTIAL) > 0);
        top.set(tracker.sessionCounters().stream().filter(k -> k.startsWith(ChestWorth.ITEM))
                .sorted(Comparator.comparingDouble(tracker::session).reversed().thenComparing(String::compareTo))
                .limit(3).map(k -> k.substring(ChestWorth.ITEM.length()) + " " + compact(Math.round(tracker.session(k))))
                .collect(Collectors.joining(" · ")));
    }

    private static HudWidget widget() {
        return HudWidget.builder("mining.chest_loot").hiddenByDefault().name("Treasure chest loot")
                .show(Show.WHEN_ACTIVE).placement(Placement.below(Id.of("mining.gem_profit"), 4))
                .activity(COINS, POWDER_SESSION).content(TreasureChests::content)
                .preview(COINS, 1_840_000L).preview(COINS_PER_HOUR, 3_200_000L).preview(SESSION, 46L)
                .preview(COINS_PER_CHEST, 40_000L).preview(POWDER_SESSION, 88_400L)
                .preview(TOP, "Flawed Jade Gemstone 610k · Robotron Reflector 420k").build();
    }

    static Element content(ValueReader values) {
        long powder = values.get(POWDER_SESSION).orElse(0L);
        var each = values.get(COINS_PER_CHEST);
        long earned = values.get(COINS).orElse(0L);
        if (each.isEmpty() && earned == 0) return Element.EMPTY;
        boolean partial = values.get(COINS_PARTIAL).orElse(false);
        long hourly = values.get(COINS_PER_HOUR).orElse(0L);
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Loot", Span.of(CorpseLedger.amount(earned, partial), Tone.SUCCESS.text()),
                Span.of(Ui.perHour(hourly, compact(hourly)), ThemeTokens.HUD_LABEL)));
        each.ifPresent(one -> rows.add(Ui.row("Chests", values.get(SESSION).orElse(0L) + " · avg "
                + CorpseLedger.amount(one, partial))));
        if (powder > 0) rows.add(Ui.row("Powder", compact(powder)));
        values.get(TOP).filter(s -> !s.isBlank()).ifPresent(s -> rows.add(Ui.hint(s)));
        return Ui.card(Ui.header("Treasure chests"), rows);
    }
}
