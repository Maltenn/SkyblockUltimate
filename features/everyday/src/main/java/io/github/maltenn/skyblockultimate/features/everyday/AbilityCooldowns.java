package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.COOLDOWNS;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.Entry;
import io.github.maltenn.skyblockultimate.api.item.AbilityTimers;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "everyday.cooldowns")
public final class AbilityCooldowns implements Feature {
    private static final String PREFIX = "everyday.cooldowns.";
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Long> ALERT_MIN_SECONDS = Setting.wholeNumber(PREFIX + "alert_min_seconds", 10, 0, 600);
    public static final Setting<Long> MIN_SECONDS = Setting.wholeNumber(PREFIX + "min_seconds", 1, 0, 60);
    public static final Setting<Long> MAX_ROWS = Setting.wholeNumber(PREFIX + "max_rows", 5, 1, 10);
    public static final Setting<Boolean> INCLUDE_PICKAXE = Setting.toggle(PREFIX + "include_pickaxe", true);
    public static final Setting<Boolean> CLICK_DETECTION = AbilityTimers.CLICK_DETECTION;
    public static final Setting<Boolean> HIDE_EGG_CHAT = Setting.toggle(PREFIX + "hide_egg_chat", false);
    static final Setting<String> LEARNED = AbilityTimers.LEARNED;

    public static final ValueKey<Long> ACTIVE = AbilityTimers.ACTIVE;
    public static final ValueKey<String> NEXT_NAME = AbilityTimers.NEXT_NAME;
    public static final ValueKey<Double> NEXT_SECONDS = AbilityTimers.NEXT_SECONDS;
    private static final ValueKey<String> PICK = ValueKey.of("mining.ability", String.class);
    private static final ValueKey<Long> PICK_LEFT = ValueKey.of("mining.ability_left", Long.class);
    private static final ValueKey<Card> CARD = ValueKey.of("cooldowns.card", Card.class);

    /** The running timers by ability, for how long one took once it is ready. */
    private final Map<String, Entry> running = new HashMap<>();
    private final List<Entry> ready = new ArrayList<>();
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription ticking;
    private Alerts alerts;
    private ValuePublisher<Card> card;
    private Entry pickaxe;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        alerts = context.service(Alerts.class);
        card = context.own(values.publish(CARD));
        AbilityTimers.READING.join(context);
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) {
                running.clear();
                ready.clear();
                pickaxe = null;
                refresh();
            }
        });
        context.own(context.service(Triggers.class).listen(Id.of("cooldowns.ready"), fields -> ready(String.valueOf(fields.get("ability")))));
        context.own(values.observe(COOLDOWNS, state -> {
            for (var entry : entries()) running.put(entry.ability(), entry);
            refresh();
        }));
        // Hidden lines still reach the timers, so the timer runs either way.
        context.own(context.service(ChatFilter.class).add(context.featureId(), ChatFilter.Filter.named(
                ChatFilter.Kind.of("Chicken Head egg", settings, HIDE_EGG_CHAT), line ->
                settings.get(HIDE_EGG_CHAT) && AbilityTimers.EGG.compiled().matcher(line).matches()
                        && AbilityTimers.wearsChickenHead(values) ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP)));
        context.own(values.observe(PICK, ignored -> updatePickaxe()));
        context.own(values.observe(PICK_LEFT, ignored -> updatePickaxe()));
        context.own(settings.onChange(INCLUDE_PICKAXE, ignored -> updatePickaxe()));
        context.own(settings.onChange(MIN_SECONDS, ignored -> refresh()));
        context.own(settings.onChange(MAX_ROWS, ignored -> refresh()));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.cooldowns")
                .name("hud.everyday.cooldowns").placement(Placement.below(Id.of("everyday.effects"), 4))
                .hiddenByDefault().content(AbilityCooldowns::content)
                .preview(CARD, new Card(List.of(new Row("Ice Spray", 2000, 5000),
                        new Row("Fire Veil", 6000, 10000)), 0)).build()));
        updatePickaxe();
    }

    // Mining publishes whole seconds, so use the first observed reading as the meter's span.
    private void updatePickaxe() {
        String name = values.get(PICK).orElse("");
        long left = values.get(PICK_LEFT).orElse(-1L);
        long now = clock.millis();
        if (!settings.get(INCLUDE_PICKAXE) || name.isEmpty() || left < 0) pickaxe = null;
        else if (left > 0) {
            long end = now + left * 1000;
            long start = pickaxe == null || !name.equals(pickaxe.ability()) || pickaxe.readyMillis() <= now
                    ? now : pickaxe.startedMillis();
            pickaxe = new Entry(name, "", start, end);
        } else if (pickaxe != null && pickaxe.readyMillis() > now) {
            pickaxe = new Entry(name, "", pickaxe.startedMillis(), now);
        }
        refresh();
    }

    /** A timer ran out, or the ability was used again a little early. */
    private void ready(String ability) {
        Entry entry = running.remove(ability);
        if (entry == null) return;
        long now = clock.millis();
        var done = new Entry(ability, entry.itemId(), entry.startedMillis(), Math.min(entry.readyMillis(), now));
        ready.add(done);
        refresh();
        if (duration(done) < settings.get(ALERT_MIN_SECONDS) * 1000) return;
        if (settings.get(TITLE)) alerts.title(ability + " ready", 1.0);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private static long duration(Entry entry) {
        return entry.readyMillis() - entry.startedMillis();
    }

    private List<Entry> entries() {
        return values.get(COOLDOWNS).map(state -> state.entries()).orElse(List.of());
    }

    private void refresh() {
        long now = clock.millis();
        List<Entry> shown = new ArrayList<>();
        for (Entry entry : entries()) if (entry.readyMillis() > now) shown.add(entry);
        // Used again, it is not ready any more.
        ready.removeIf(e -> now >= e.readyMillis() + 1000
                || shown.stream().anyMatch(again -> again.ability().equals(e.ability())));
        if (pickaxe != null && now >= pickaxe.readyMillis() + 1000) pickaxe = null;
        shown.addAll(ready);
        if (pickaxe != null) shown.add(pickaxe);
        if (shown.isEmpty() && ticking != null) {
            ticking.close();
            ticking = null;
        } else if (!shown.isEmpty() && ticking == null) {
            ticking = scheduler.every(2, this::refresh);
        }
        long minimum = settings.get(MIN_SECONDS) * 1000;
        shown.removeIf(e -> duration(e) < minimum);
        shown.sort(Comparator.comparingLong(Entry::readyMillis));
        if (shown.isEmpty()) card.clear();
        else {
            var rows = shown.stream().limit(settings.get(MAX_ROWS))
                    .map(e -> new Row(e.ability(), e.readyMillis() - now, duration(e))).toList();
            card.set(new Card(rows, shown.size() - rows.size()));
        }
    }

    private record Row(String name, long left, long total) {
        void append(List<Element> body) {
            Tone tone = left <= 0 ? Tone.SUCCESS : Tone.NEUTRAL;
            String time = left <= 0 ? "Ready" : "in " + ActiveEffects.shortTime((left + 999) / 1000);
            body.add(Ui.row(name, time, tone));
            body.add(Ui.meter(left <= 0 ? 1f : 1f - (float) left / total, left <= 0 ? Tone.SUCCESS : Tone.ACCENT));
        }
    }

    private record Card(List<Row> rows, int more) {
        Element draw() {
            List<Element> body = new ArrayList<>();
            rows.forEach(row -> row.append(body));
            if (more > 0) body.add(Ui.hint("+" + more + " more"));
            return Ui.card(Element.EMPTY, body);
        }
    }

    static Element content(ValueReader values) {
        return values.get(CARD).map(Card::draw).orElse(Element.EMPTY);
    }
}
