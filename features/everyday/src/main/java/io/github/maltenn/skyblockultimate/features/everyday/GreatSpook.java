package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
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
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

@RegisterFeature(id = "everyday.great_spook")
public final class GreatSpook implements Feature {
    private static final String ID = "everyday.great_spook";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> MATH = Setting.toggle(ID + ".math", true);
    public static final Setting<Boolean> SPEAKING_HINT = Setting.toggle(ID + ".speaking_hint", true);
    public static final Setting<Boolean> READY_NOTICE = Setting.toggle(ID + ".ready_notice", true);
    public static final Setting<String> SOUND = Setting.choice(ID + ".sound", "off", "off", "ping", "bell");
    public static final Setting<Long> BASE_SECONDS = Setting.wholeNumber(ID + ".base_seconds", GreatSpookTimer.BASE, 60, 900);
    public static final Setting<Long> SECONDS_PER_FEAR = Setting.wholeNumber(ID + ".seconds_per_fear",
            GreatSpookTimer.REDUCTION, 0, 10);

    public static final ValueKey<Element> CARD = ValueKey.of("everyday.great_spook_card", Element.class);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("great_spook.active", Boolean.class);
    public static final ValueKey<Long> FEAR = ValueKey.of("great_spook.fear", Long.class);
    public static final ValueKey<Long> NEXT_FEAR_SECONDS = ValueKey.of("great_spook.next_fear_seconds", Long.class);
    public static final ValueKey<Boolean> FEAR_READY = ValueKey.of("great_spook.fear_ready", Boolean.class);
    public static final ValueKey<Long> FEARS = ValueKey.of("great_spook.fears", Long.class);
    public static final ValueKey<Long> FEARS_TOTAL = ValueKey.of("great_spook.fears_total", Long.class);
    public static final ValueKey<Long> MATH_ANSWERED = ValueKey.of("great_spook.math_answered", Long.class);
    public static final ValueKey<String> MATH_ANSWER = ValueKey.of("great_spook.math_answer", String.class);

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

    private Output<Element> card;
    private Output<Boolean> active;
    private Output<Long> fear;
    private Output<Long> nextFearSeconds;
    private Output<Boolean> fearReady;
    private Output<Long> fears;
    private Output<Long> fearsTotal;
    private Output<Long> mathAnswered;
    private Output<String> mathAnswer;
    private InstantSource clock;
    private Scheduler scheduler;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private Subscription ticking;
    private Subscription expiry;
    private GreatSpookTimer timer;
    private GreatSpookCard previous;
    // The last Fear counted as activity. A warp shows the same number again.
    private static final AcrossWarps<long[]> LAST_FEAR = new AcrossWarps<>(() -> new long[1]);
    private long[] lastFear;
    private OptionalLong stat = OptionalLong.empty();
    private boolean identified;
    private long count;
    private long answered;
    private String lastAnswer;
    private Instant lastSpawn;
    private Instant activity;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        card = new Output<>(context, CARD);
        active = new Output<>(context, ACTIVE);
        fear = new Output<>(context, FEAR);
        nextFearSeconds = new Output<>(context, NEXT_FEAR_SECONDS);
        fearReady = new Output<>(context, FEAR_READY);
        fears = new Output<>(context, FEARS);
        fearsTotal = new Output<>(context, FEARS_TOTAL);
        mathAnswered = new Output<>(context, MATH_ANSWERED);
        mathAnswer = new Output<>(context, MATH_ANSWER);
        var values = context.service(Values.class);
        var sky = context.service(SkyblockState.class);
        lastFear = LAST_FEAR.of(values);
        reset();
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) load();
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) {
                lastFear[0] = 0;
                reset();
            }
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, profile -> profile.ifPresent(ignore -> load())));
        context.own(values.observe(SkyblockValues.ISLAND, island -> {
            timer.baseline(clock.instant());
            stats(island.isPresent() ? sky.tabList().widget("Stats") : Optional.empty(), true);
        }));
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Stats")) stats(event.widget(), false);
        });
        stats(sky.tabList().widget("Stats"), true);
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(context.service(ChatFilter.class).add(id, this::decorate));
        context.own(chat.on(id, GreatSpookPatterns.SPAWN, match -> spawn()));
        context.own(chat.on(id, GreatSpookPatterns.MATH, match -> question(match.group("math"))));
        context.own(chat.on(id, GreatSpookPatterns.SPEAKING, match -> participate()));
        context.own(settings.onChange(HUD, ignored -> refresh()));
        context.own(settings.onChange(BASE_SECONDS, ignored -> configure()));
        context.own(settings.onChange(SECONDS_PER_FEAR, ignored -> configure()));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Great Spook")
                .placement(Placement.below(Id.of("everyday.spooky"), 4)).show(Show.WHEN_ACTIVE).rows(2)
                .activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).orElse(Element.EMPTY)).preview(CARD, GreatSpookCard.preview()).build()));
    }

    private Decision decorate(String line) {
        if (line.contains("QUICK MATHS!") && settings.get(MATH)) {
            var match = GreatSpookPatterns.MATH.compiled().matcher(line);
            if (match.matches()) {
                return GreatSpookPatterns.answer(match.group("math")).map(answer -> Decision.insert(List.of(
                        new Insert(line.length(), List.of(new Span(" = ", 0xAAAAAA, false),
                                new Span(answer, 0x65B5FF, true)),
                                Optional.of("Type this in chat. Nothing was sent."))))).orElse(Decision.KEEP);
            }
        } else if (line.startsWith("[FEAR]", line.indexOf('[')) && settings.get(SPEAKING_HINT)
                && GreatSpookPatterns.SPEAKING.compiled().matcher(line).matches()) {
            return Decision.insert(List.of(new Insert(line.length(),
                    List.of(new Span(" Say anything in chat", 0xAAAAAA, false)), Optional.empty())));
        }
        return Decision.KEEP;
    }

    private void reset() {
        identified = false;
        count = answered = 0;
        lastAnswer = null;
        lastSpawn = activity = null;
        stat = OptionalLong.empty();
        previous = null;
        timer = new GreatSpookTimer();
        if (expiry != null) expiry.close();
        configure();
    }

    private void configure() {
        timer.configure(settings.get(BASE_SECONDS), settings.get(SECONDS_PER_FEAR));
        refresh();
    }

    private void load() {
        if (identified) return;
        identified = true;
        tracker.add("fears", count);
        tracker.add("math", answered);
        count = (long) tracker.session("fears");
        answered = (long) tracker.session("math");
        if (answered > 0) {
            if (lastAnswer != null) tracker.setLabel("answer", lastAnswer);
            else lastAnswer = tracker.label("answer").orElse(null);
        }
        if (lastSpawn != null) stamp("spawn", lastSpawn);
        else if (count > 0) {
            lastSpawn = Instant.ofEpochMilli((long) tracker.session("spawn"));
            timer.restore(lastSpawn, clock.instant(), tracker.session("completed") == count);
        }
        if (activity != null) stamp("activity", activity);
        else if (tracker.session("activity") != 0) {
            activity = Instant.ofEpochMilli((long) tracker.session("activity"));
            scheduleExpiry();
        }
        refresh();
    }

    // Only the session delta is read. A new session starts with no timestamp.
    private void stamp(String key, Instant time) {
        tracker.add(key, time.toEpochMilli() - tracker.session(key));
    }

    private void participate() {
        activity = clock.instant();
        if (identified) stamp("activity", activity);
        scheduleExpiry();
        refresh();
    }

    private void scheduleExpiry() {
        if (expiry != null) expiry.close();
        long remaining = activity.plusSeconds(900).toEpochMilli() - clock.millis();
        if (remaining > 0) expiry = scheduler.after((int) Math.ceil(remaining / 50.0), this::refresh);
    }

    private void spawn() {
        lastSpawn = clock.instant();
        timer.spawned(lastSpawn);
        count++;
        if (identified) {
            tracker.add("fears", 1);
            stamp("spawn", lastSpawn);
        }
        triggers.fire(Id.of(ID + "_fear"), stat.isPresent() ? Map.of("fear", stat.getAsLong()) : Map.of());
        participate();
    }

    private void question(String expression) {
        var answer = settings.get(MATH) ? GreatSpookPatterns.answer(expression) : Optional.<String>empty();
        if (answer.isPresent()) {
            lastAnswer = answer.get();
            answered++;
            if (identified) {
                tracker.add("math", 1);
                tracker.setLabel("answer", lastAnswer);
            }
        }
        participate();
        if (answer.isPresent()) triggers.fire(Id.of(ID + "_math"), Map.of("expression", expression, "answer", lastAnswer));
    }

    private void stats(Optional<TabWidget> widget, boolean baseline) {
        OptionalLong next = read(widget);
        boolean changed = next.isPresent() && next.getAsLong() != lastFear[0];
        if (changed) lastFear[0] = next.getAsLong();
        stat = next;
        timer.fear(stat);
        if (baseline) timer.baseline(clock.instant());
        if (changed && stat.orElse(0) > 0) participate();
        else refresh();
    }

    private static OptionalLong read(Optional<TabWidget> widget) {
        if (widget.isEmpty()) return OptionalLong.empty();
        for (String line : widget.get().lines()) {
            if (!line.contains("Fear:")) continue;
            var match = GreatSpookPatterns.FEAR.compiled().matcher(line);
            if (match.matches()) {
                try {
                    return OptionalLong.of(Long.parseLong(match.group("value").replace(",", "")));
                } catch (NumberFormatException ignored) {
                    return OptionalLong.empty();
                }
            }
        }
        return OptionalLong.empty();
    }

    private void refresh() {
        Instant now = clock.instant();
        long left = timer.secondsLeft(now);
        if (left > 0 && ticking == null) ticking = scheduler.every(20, this::refresh);
        if (left <= 0 && ticking != null) {
            ticking.close();
            ticking = null;
        }
        active.update(activity == null ? null : true);
        fear.update(stat.orElse(0) > 0 ? stat.getAsLong() : null);
        nextFearSeconds.update(left > 0 ? left : null);
        fearReady.update(left == 0 ? true : null);
        fears.update(count > 0 ? count : null);
        long total = identified && activity != null ? (long) tracker.total("fears") : 0;
        fearsTotal.update(total > 0 ? total : null);
        mathAnswered.update(answered > 0 ? answered : null);
        mathAnswer.update(lastAnswer);
        boolean visible = activity != null && now.isBefore(activity.plusSeconds(900)) && settings.get(HUD);
        var view = new GreatSpookCard(visible, left, stat, count, answered);
        if (!view.equals(previous)) {
            previous = view;
            Element content = view.content();
            card.update(content == Element.EMPTY ? null : content);
        }
        if (left == 0 && identified) tracker.add("completed", count - tracker.session("completed"));
        if (timer.readyOnce(now)) {
            triggers.fire(Id.of(ID + "_ready"), Map.of());
            if (settings.get(READY_NOTICE)) alerts.notice("GREAT_SPOOK_ARTIFACT|minecraft:carved_pumpkin", "Primal Fear ready", 2);
            switch (settings.get(SOUND)) {
                case "ping" -> alerts.sound(Alerts.Sound.PING);
                case "bell" -> alerts.sound(Alerts.Sound.BELL);
            }
        }
    }
}
