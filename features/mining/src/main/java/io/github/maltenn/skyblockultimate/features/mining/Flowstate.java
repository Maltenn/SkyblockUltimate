package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@RegisterFeature(id = "mining.flowstate", islands = {"mining_3", "crystal_hollows", "mineshaft", "combat_3", "crimson_isle"})
public final class Flowstate implements Feature {
    private static final String ID = "mining.flowstate";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> COUNT_SPREAD = Setting.toggle(ID + ".count_spread", true);
    public static final Setting<Boolean> WARN = Setting.toggle(ID + ".warn", true);
    public static final Setting<Long> WARN_SECONDS = Setting.wholeNumber(ID + ".warn_seconds", 3, 1, 8);
    public static final Setting<Long> WARN_FROM = Setting.wholeNumber(ID + ".warn_from", 50, 1, 200);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false).onlyIf(WARN);
    public static final Setting<Boolean> BEST_ALERT = Setting.toggle(ID + ".best_alert", true);
    public static final Setting<Long> BEST_FROM = Setting.wholeNumber(ID + ".best_from", 200, 1, 100000).onlyIf(BEST_ALERT);

    public static final ValueKey<Long> STREAK = ValueKey.of(ID + "_streak", Long.class);
    public static final ValueKey<Long> BONUS = ValueKey.of(ID + "_bonus", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of(ID + "_left_tenths", Long.class);
    public static final ValueKey<Boolean> MAXED = ValueKey.of(ID + "_maxed", Boolean.class);
    public static final ValueKey<Long> LEVEL = ValueKey.of(ID + "_level", Long.class);
    public static final ValueKey<Long> BEST = ValueKey.of(ID + "_best", Long.class);
    static final ValueKey<FlowCard> CARD = ValueKey.of(ID + "_card", FlowCard.class);

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T current;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void update(T next) {
            if (Objects.equals(current, next)) return;
            current = next;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    private final FlowStreak run = new FlowStreak();
    private Output<Long> streak, bonus, left, level, best;
    private Output<Boolean> maxed;
    private Output<FlowCard> card;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private BlockChanges changes;
    private Scheduler scheduler;
    private InstantSource clock;
    private Subscription watch, timer;
    private String island, profile;
    private boolean spread, warned, waitingForProfile;
    private long suppressUntil, previous, saved, nextSave, lastLevel;
    private final Map<String, Long> deferred = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        changes = context.service(BlockChanges.class);
        scheduler = context.scheduler();
        clock = context.service(InstantSource.class);
        streak = new Output<>(context, STREAK);
        bonus = new Output<>(context, BONUS);
        left = new Output<>(context, LEFT);
        level = new Output<>(context, LEVEL);
        best = new Output<>(context, BEST);
        maxed = new Output<>(context, MAXED);
        card = new Output<>(context, CARD);
        island = values.get(SkyblockValues.ISLAND).orElse("");
        profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        spread = settings.get(COUNT_SPREAD);
        load();
        held();
        context.own(() -> {
            reset();
            closeWatch();
        });
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> held()));
        context.own(values.observe(SkyblockValues.ISLAND, next -> {
            reset();
            closeWatch();
            island = next.orElse("");
            syncWatch();
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, next -> profileChanged(next.orElse(""))));
        context.own(settings.onChange(COUNT_SPREAD, enabled -> {
            reset();
            spread = enabled;
            load();
            syncWatch();
        }));
        context.own(settings.onChange(HUD, ignored -> refresh()));
        context.own(settings.onChange(WARN_SECONDS, ignored -> refresh()));
        context.own(settings.onChange(WARN_FROM, ignored -> refresh()));
        context.on(BlockBroken.class, this::own);
        context.on(BlockChanged.class, this::changed);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), PickaxeAbility.USED, match -> {
            if (spread && level.current != null && "Pickobulus".equals(match.group("ability"))) {
                suppressUntil = clock.millis() + 5000;
            }
        }));
        context.own(chat.on(context.featureId(), FlowstatePatterns.RESULT, match -> result(match.group("count"))));
        context.own(context.service(Hud.class).add(widget()));
    }

    private void held() {
        int enchant = values.get(SkyblockValues.HELD_ITEM).filter(item -> switch (item.type()) {
            case "PICKAXE", "DRILL", "GAUNTLET" -> true;
            default -> false;
        }).map(item -> item.enchantments().getOrDefault("ultimate_flowstate", 0)).orElse(0);
        level.update(enchant >= 1 && enchant <= 10 ? (long) enchant : null);
        if (level.current != null) lastLevel = level.current;
        syncWatch();
        refresh();
    }

    private void closeWatch() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void syncWatch() {
        if (!spread || (level.current == null && timer == null) || island.isEmpty() || !changes.available()) {
            closeWatch();
        } else if (watch == null) {
            watch = changes.watch(BlockTable.ROWS.stream().filter(row -> row.islands().contains(island))
                    .map(BlockTable.Row::vanillaId).collect(Collectors.toUnmodifiableSet()));
        }
    }

    private void own(BlockBroken event) {
        if (level.current == null) return;
        BlockTable.lookup(event.block(), island, values.get(SkyblockValues.AREA).orElse("")).ifPresent(row -> {
            long now = clock.millis();
            run.expire(now).ifPresent(this::finish);
            if (run.own(event.position(), row.name(), now)) hit(now, true);
        });
    }

    private void changed(BlockChanged event) {
        if (watch == null || timer == null || level.current == null || !changes.available()
                || !(event.to().equals("minecraft:air") || event.to().equals("minecraft:bedrock"))) return;
        long now = clock.millis();
        if (now < suppressUntil) return;
        run.expire(now).ifPresent(this::finish);
        if (timer == null) return;
        BlockTable.lookup(event.from(), island, values.get(SkyblockValues.AREA).orElse("")).ifPresent(row -> {
            if (run.spread(event.position(), row.name(), now)) hit(now, false);
        });
    }

    private void result(String text) {
        suppressUntil = 0;
        if (!spread || level.current == null) return;
        String digits = text.replace(",", "").replace(".", "");
        if (digits.length() > 4) return;
        long now = clock.millis();
        run.expire(now).ifPresent(this::finish);
        if (run.bulk(Long.parseLong(digits), now)) hit(now, true);
    }

    private void hit(long now, boolean direct) {
        if (timer == null) {
            previous = best.current;
            nextSave = now + 10000;
            timer = scheduler.every(2, this::tick);
            left.update(100L);
        }
        if (direct) warned = false;
        long blocks = run.blocks(now);
        streak.update(blocks);
        best.update(Math.max(blocks, best.current));
        boolean capped = blocks >= 200;
        boolean reached = capped && !Boolean.TRUE.equals(maxed.current);
        maxed.update(capped);
        display();
        if (reached) triggers.fire(Id.of(ID + "_maxed"), Map.of("seconds", run.maxSeconds(now), "level", lastLevel));
    }

    private void display() {
        long speed = Math.min(200, streak.current) * lastLevel;
        bonus.update(speed);
        card.update(settings.get(HUD) ? new FlowCard(streak.current, speed, left.current, best.current,
                settings.get(WARN_SECONDS), !spread || !changes.available(), best.current > previous) : null);
    }

    private void refresh() {
        if (timer == null) return;
        long now = clock.millis();
        run.expire(now).ifPresent(this::finish);
        if (timer != null) {
            display();
            warn(run.tenths(now));
        }
    }

    private void tick() {
        long now = clock.millis();
        run.expire(now).ifPresent(this::finish);
        if (timer == null) return;
        if (now >= nextSave) {
            save();
            nextSave = now + 10000;
        }
        left.update(run.tenths(now));
        display();
        warn(left.current);
    }

    private void warn(long remaining) {
        if (warned || streak.current < settings.get(WARN_FROM) || remaining > settings.get(WARN_SECONDS) * 10) return;
        warned = true;
        long seconds = (remaining + 9) / 10;
        triggers.fire(Id.of(ID + "_ending"), Map.of("blocks", streak.current, "seconds_left", seconds));
        if (settings.get(WARN)) {
            alerts.line("Flowstate ends in " + seconds + "s", 1.5);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        }
    }

    private void reset() {
        suppressUntil = 0;
        run.end(clock.millis()).ifPresent(this::finish);
    }

    private void finish(FlowStreak.Ended ended) {
        timer.close();
        timer = null;
        save();
        boolean record = ended.blocks() > previous;
        if (record && previous > 0 && settings.get(BEST_ALERT) && ended.blocks() >= settings.get(BEST_FROM)) {
            alerts.line("Best Flowstate streak · " + ended.blocks() + " blocks", 3);
        }
        streak.update(null);
        left.update(null);
        maxed.update(null);
        bonus.update(null);
        card.update(null);
        syncWatch();
        triggers.fire(Id.of(ID + "_ended"), Map.of("blocks", ended.blocks(), "seconds", ended.seconds(),
                "maxed", ended.maxed(), "best", record));
    }

    private String label() {
        return spread ? "best_spread" : "best_direct";
    }

    private void profileChanged(String next) {
        // A name change clears the ID while the tracker still belongs to the departing profile.
        // For a bare ID replacement the tracker has already moved. Restore pending data on return.
        if (!next.isEmpty() && !waitingForProfile && best.current > saved) {
            deferred.put(profile + label(), best.current);
            saved = best.current;
        }
        reset();
        profile = next;
        waitingForProfile = next.isEmpty();
        load();
    }

    private void load() {
        // Between the name and ID lines the tracker still targets the old profile.
        if (waitingForProfile) {
            saved = 0;
            best.update(0L);
            return;
        }
        saved = 0;
        try {
            long value = Long.parseLong(tracker.label(label()).orElse("0"));
            if (value > 0 && value <= 10000000) saved = value;
        } catch (NumberFormatException ignored) {
            // Treat a damaged record as absent.
        }
        Long pending = deferred.remove(profile + label());
        best.update(pending == null ? saved : Math.max(saved, pending));
        save();
    }

    private void save() {
        if (!waitingForProfile && best.current > saved) {
            tracker.setLabel(label(), best.current.toString());
            saved = best.current;
        }
    }

    static HudWidget widget() {
        return HudWidget.builder(ID).hiddenByDefault().name("Flowstate").settings(ID).show(Show.WHEN_ACTIVE)
                .placement(Placement.below(Id.of("mining.breakpoints"), 4))
                .happening(v -> v.get(CARD).isPresent()).activity(CARD)
                .content(v -> v.get(CARD).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, new FlowCard(142, 426, 74, 812, 3, false, false)).build();
    }
}
