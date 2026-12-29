package io.github.maltenn.skyblockultimate.features.combat;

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
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "combat.cells_alignment")
public final class CellsAlignment implements Feature {
    private static final String PREFIX = "combat.cells_alignment.";
    public static final Setting<Double> DURATION = Setting.number(PREFIX + "duration_seconds", 6, 1, 15);
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber(PREFIX + "cooldown_seconds", 10, 1, 60);
    public static final Setting<Double> WARN_SECONDS = Setting.number(PREFIX + "warn_seconds", 1.5, .5, 5);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> CASTERS = Setting.toggle(PREFIX + "casters", true);
    public static final Setting<Boolean> WARN = Setting.toggle(PREFIX + "warn", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false).onlyIf(WARN);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true).onlyIf(WARN);
    public static final Setting<Boolean> ONLY_KUUDRA = Setting.toggle(PREFIX + "only_kuudra", false);

    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("combat.alignment_active", Boolean.class);
    public static final ValueKey<Long> TENTHS = ValueKey.of("combat.alignment_tenths", Long.class);
    public static final ValueKey<String> BY = ValueKey.of("combat.alignment_by", String.class);
    public static final ValueKey<Long> COUNT = ValueKey.of("combat.alignment_casters", Long.class);
    public static final ValueKey<Long> ALIGNED_OTHERS = ValueKey.of("combat.alignment_aligned_others", Long.class);
    static final ValueKey<CellsAlignmentCard> CARD = ValueKey.of("combat.alignment_card", CellsAlignmentCard.class);

    private final CellsAlignmentBook book = new CellsAlignmentBook();
    private Settings settings;
    private Values values;
    private FeatureContext context;
    private Subscription connection;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Subscription ticking;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Long> tenths, count, others;
    private ValuePublisher<String> by;
    private ValuePublisher<CellsAlignmentCard> card;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        this.context = context;
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        active = context.own(values.publish(ACTIVE));
        tenths = context.own(values.publish(TENTHS));
        count = context.own(values.publish(COUNT));
        others = context.own(values.publish(ALIGNED_OTHERS));
        by = context.own(values.publish(BY));
        card = context.own(values.publish(CARD));
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(chat.on(id, CellsAlignmentPatterns.RECEIVED, m -> cast(m.group("name"), -1)));
        context.own(chat.on(id, CellsAlignmentPatterns.SELF, m -> cast(null, -1)));
        for (var pattern : List.of(CellsAlignmentPatterns.OTHERS, CellsAlignmentPatterns.SINGULAR)) {
            context.own(chat.on(id, pattern, m -> cast(null, m.number("count"))));
        }
        context.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, v -> reset()));
        context.own(values.observe(AbilityCooldowns.COOLDOWNS, v -> refresh()));
        for (var setting : List.of(DURATION, COOLDOWN, HUD, CASTERS, WARN, WARN_SECONDS, TITLE, SOUND, ONLY_KUUDRA)) {
            context.own(settings.onChange(setting, v -> refresh()));
        }
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.cells_alignment").hiddenByDefault()
                .name("hud.combat.cells_alignment").placement(Placement.below(Id.of("combat.ragnarock"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(CellsAlignmentCard::content).preview(CARD, CellsAlignmentCard.preview()).build()));
    }

    private boolean allowed() {
        return !settings.get(ONLY_KUUDRA) || values.get(SkyblockValues.ISLAND)
                .map(Islands::id).filter("kuudras_hollow"::equals).isPresent();
    }

    private void cast(String name, long aligned) {
        if (!allowed()) return;
        long now = clock.millis();
        if (name == null) book.own(aligned, now);
        else book.received(name, now);
        refresh();
        if (aligned < 0) triggers.fire(Id.of("combat.alignment_started"),
                Map.of("self", name == null, "seconds", settings.get(DURATION)));
    }

    private void refresh() {
        if (book.empty()) return;
        if (!allowed()) {
            reset();
            return;
        }
        values.get(AbilityCooldowns.COOLDOWNS).flatMap(c -> c.forItem("GYROKINETIC_WAND"))
                .filter(e -> "Cells Alignment".equals(e.ability())).ifPresent(e -> book.cooldown(e.readyMillis()));
        long duration = Math.round(settings.get(DURATION) * 1000);
        long limit = Math.round(settings.get(WARN_SECONDS) * 1000);
        var state = book.read(clock.millis(), duration, settings.get(COOLDOWN) * 1000, limit);
        boolean ended = state.left() == 0 && values.get(ACTIVE).orElse(false);
        if (book.empty()) {
            reset();
        } else {
            if (ticking == null) {
                ticking = context.scheduler().every(2, this::refresh);
                // The first network sample after a server hop can precede the new sidebar.
                connection = context.on(ConnectionSample.class, sample -> {
                    if (sample.fresh()) reset();
                });
            }
            update(ACTIVE, active, state.left() > 0);
            update(TENTHS, tenths, state.tenths());
            update(BY, by, state.by());
            update(COUNT, count, (long) state.rows().size());
            update(ALIGNED_OTHERS, others, Math.max(0, state.others()));
            update(CARD, card, settings.get(HUD)
                    ? CellsAlignmentCard.from(state, duration, limit, settings.get(CASTERS)) : null);
        }
        if (ended) triggers.fire(Id.of("combat.alignment_ended"), Map.of());
        if (state.warning()) {
            triggers.fire(Id.of("combat.alignment_ending"), Map.of("seconds", state.left() / 1000.0));
            if (!settings.get(WARN)) return;
            if (settings.get(TITLE)) alerts.title("Alignment ending", 1.5);
            else alerts.urgent("Alignment ending", 1.5);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        }
    }

    private <T> void update(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (java.util.Objects.equals(values.get(key).orElse(null), value)) return;
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void reset() {
        if (connection != null) connection.close();
        connection = null;
        if (ticking != null) ticking.close();
        ticking = null;
        book.clear();
        active.clear();
        tenths.clear();
        by.clear();
        count.clear();
        others.clear();
        card.clear();
    }
}
