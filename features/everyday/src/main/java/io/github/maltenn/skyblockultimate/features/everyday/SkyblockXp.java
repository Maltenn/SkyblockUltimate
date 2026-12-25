package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.StringJoiner;
import java.util.stream.Collectors;

@RegisterFeature(id = "everyday.skyblock_xp")
public final class SkyblockXp implements Feature {
    private static final String ID = "everyday.skyblock_xp";
    public static final Setting<String> CHAT = Setting.choice(ID + ".chat", "off", "grouped", "each", "level_up", "off");
    public static final Setting<Long> GROUP_SECONDS = Setting.wholeNumber(ID + ".group_seconds", 3, 1, 30);
    public static final Setting<Long> MIN_XP = Setting.wholeNumber(ID + ".min_xp", 0, 0, 1000);
    public static final Setting<Boolean> HOVER = Setting.toggle(ID + ".hover", true).more().onlyIfNot(CHAT, "off");
    public static final Setting<Boolean> LEVEL_TITLE = Setting.toggle(ID + ".level_title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> NEXT_UNLOCK = Setting.toggle(ID + ".next_unlock", true).more();

    static final ValueKey<Long> LAST = ValueKey.of("skyblock_xp.last", Long.class);
    static final ValueKey<String> LAST_REASON = ValueKey.of("skyblock_xp.last_reason", String.class);
    static final ValueKey<Long> SESSION = ValueKey.of("skyblock_xp.session", Long.class);
    static final ValueKey<Long> PER_HOUR = ValueKey.of("skyblock_xp.per_hour", Long.class);
    static final ValueKey<Long> PROGRESS = ValueKey.of("skyblock_xp.progress", Long.class);
    static final ValueKey<Long> TO_NEXT = ValueKey.of("skyblock_xp.to_next", Long.class);
    static final ValueKey<Long> LEVEL_UPS = ValueKey.of("skyblock_xp.level_ups", Long.class);
    static final ValueKey<String> UNLOCK = ValueKey.of("skyblock_xp.next_unlock", String.class);
    static final ValueKey<XpCard.Panel> PANEL = ValueKey.of("skyblock_xp.panel", XpCard.Panel.class);

    private final XpBurst burst = new XpBurst();
    private XpLevel level = new XpLevel();
    private ValuePublisher<Long> last, session, rate, progress, toNext, ups;
    private ValuePublisher<String> reason, unlock;
    private ValuePublisher<XpCard.Panel> panel;
    private InstantSource clock;
    private Alerts alerts;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private List<OptionalLong> pendingLevels = List.of();
    private String sources = "";
    private String profile;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        context.own(tracker.onReset(() -> {
            for (var publisher : List.of(session, rate, ups)) publisher.clear();
            updateSources();
            publish();
        }));
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        last = context.own(values.publish(LAST));
        reason = context.own(values.publish(LAST_REASON));
        session = context.own(values.publish(SESSION));
        rate = context.own(values.publish(PER_HOUR));
        progress = context.own(values.publish(PROGRESS));
        toNext = context.own(values.publish(TO_NEXT));
        ups = context.own(values.publish(LEVEL_UPS));
        unlock = context.own(values.publish(UNLOCK));
        panel = context.own(values.publish(PANEL));

        for (var setting : List.of(CHAT, HOVER, LEVEL_TITLE, SOUND, HUD, NEXT_UNLOCK)) settings.get(setting);
        configure();
        context.own(settings.onChange(GROUP_SECONDS, ignored -> configure()));
        context.own(settings.onChange(MIN_XP, ignored -> configure()));
        context.own(settings.onChange(CHAT, ignored -> burst.clear()));
        context.own(settings.onChange(HUD, ignored -> publish()));
        context.own(settings.onChange(NEXT_UNLOCK, ignored -> publish()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // Empty means the connection changed (every warp). The tracker clears its session on a switch.
            if (id.isPresent()) identify(id.get());
        }));
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) reset();
        });
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        context.on(SkyblockXpGained.class, this::gain);
        values.get(SkyblockValues.SKYBLOCK_LEVEL).ifPresent(level::onLevel);
        // The tab reader publishes the level before the profile. Wait for the widget from
        // that same update so a profile switch can discard any apparent level-ups first.
        context.own(values.observe(SkyblockValues.SKYBLOCK_LEVEL, value ->
                pendingLevels = value.map(level::onLevel).orElse(List.of())));
        context.service(SkyblockState.class).tabList().widgets().forEach(this::read);
        context.on(TabWidgetChanged.class, e -> {
            if (level.level().isEmpty()) values.get(SkyblockValues.SKYBLOCK_LEVEL).ifPresent(level::onLevel);
            e.widget().ifPresent(this::read);
            if (!pendingLevels.isEmpty()) reportTabLevels();
        });
        updateSources();
        publish();
        context.scheduler().every(10, () -> {
            if (burst.open()) burst.due(clock.millis()).ifPresent(this::chat);
        });
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("SkyBlock XP")
                .placement(Placement.below(Id.of("everyday.skill_tracker"), 4))
                .show(Show.WHEN_ACTIVE).activity(SESSION).content(XpCard::content)
                .preview(PANEL, XpCard.preview()).build()));
    }

    private void configure() {
        burst.configure(settings.get(GROUP_SECONDS), settings.get(MIN_XP));
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        if (profile != null) reset();
        else {
            for (var publisher : List.of(session, rate, ups, panel)) publisher.clear();
            updateSources();
            publish();
        }
        profile = id;
    }

    private void reset() {
        burst.clear();
        tracker.resetSession();
        level = new XpLevel();
        pendingLevels = List.of();
        sources = "";
        for (var publisher : List.of(last, reason, session, rate, progress, toNext, ups, unlock, panel)) {
            publisher.clear();
        }
    }

    private void read(TabWidget widget) {
        if (widget.name().equalsIgnoreCase("SB Level")) seed(widget.header());
        if (widget.name().equalsIgnoreCase("Profile")) {
            for (String line : widget.lines()) seed(line);
        }
    }

    private void seed(String text) {
        var match = XpPatterns.TAB_PROGRESS.compiled().matcher(text);
        if (!match.matches()) return;
        level.seed(Long.parseLong(match.group("level")), Long.parseLong(match.group("progress")),
                match.group("needed") == null ? 100 : Long.parseLong(match.group("needed")));
        publish();
    }

    private void reportTabLevels() {
        var crossed = pendingLevels;
        pendingLevels = List.of();
        long now = clock.millis();
        burst.due(now).ifPresent(this::chat);
        publish();
        for (var n : crossed) {
            levelUp(n);
            String mode = settings.get(CHAT);
            if (mode.equals("off")) continue;
            burst.markLevel(n, now);
            if (mode.equals("level_up")) burst.finish().ifPresent(this::chat);
        }
    }

    private void updateSources() {
        sources = tracker.sessionCounters().stream().filter(k -> k.startsWith("source."))
                .sorted(Comparator.comparingDouble(tracker::session).reversed().thenComparing(Comparator.naturalOrder()))
                .limit(2).map(k -> k.substring("source.".length()) + " +" + Math.round(tracker.session(k)))
                .collect(Collectors.joining(" · "));
    }

    private void gain(SkyblockXpGained event) {
        long now = clock.millis();
        burst.due(now).ifPresent(this::chat);
        String source = event.reason().isEmpty() ? "Other" : event.reason();
        tracker.add("total", event.gained());
        tracker.add("source." + source, event.gained());
        updateSources();
        last.set(event.gained());
        reason.set(event.reason());
        burst.add(event.gained(), source, event.progress(), event.needed(), now);
        var crossed = level.onGain(event.gained(), event.progress(), event.needed());
        publish();
        for (var n : crossed) {
            burst.markLevel(n, now);
            levelUp(n);
        }
        Map<String, Object> fields = new HashMap<>();
        fields.put("gained", event.gained());
        fields.put("reason", event.reason());
        fields.put("session", total());
        event.progress().ifPresent(p -> fields.put("progress", p));
        event.needed().ifPresent(p -> fields.put("needed", p));
        triggers.fire(Id.of("skyblock_xp.gained"), fields);
        switch (settings.get(CHAT)) {
            case "each" -> burst.finish().ifPresent(this::chat);
            case "level_up" -> burst.finish().filter(XpBurst.Burst::crossed).ifPresent(this::chat);
            case "off" -> burst.clear();
            default -> { /* grouped */ }
        }
    }

    private long levels() {
        return Math.round(tracker.session("levels"));
    }

    private long total() {
        return Math.round(tracker.session("total"));
    }

    private void publish() {
        level.progress().ifPresentOrElse(progress::set, progress::clear);
        level.toNext().ifPresentOrElse(toNext::set, toNext::clear);
        level.nextUnlock().ifPresentOrElse(unlock::set, unlock::clear);
        long gained = total();
        long hourly = Math.round(tracker.perHour("total"));
        if (gained > 0) {
            session.set(gained);
            rate.set(hourly);
            ups.set(levels());
        }
        if (settings.get(HUD) && gained > 0) {
            panel.set(new XpCard.Panel(level.level(), level.progress(), gained, sources, hourly,
                    settings.get(NEXT_UNLOCK) ? level.nextUnlock().orElse("") : ""));
        } else panel.clear();
    }

    private static String title(OptionalLong number) {
        return number.isPresent() ? "SkyBlock Level " + number.getAsLong() : "SkyBlock Level Up";
    }

    private void levelUp(OptionalLong number) {
        tracker.add("levels", 1);
        long levels = levels();
        ups.set(levels);
        if (settings.get(LEVEL_TITLE)) alerts.notice("minecraft:experience_bottle", title(number), 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
        triggers.fire(Id.of("skyblock_xp.level_up"), number.isPresent()
                ? Map.of("level", number.getAsLong(), "session_levels", levels)
                : Map.of("session_levels", levels));
    }

    private void chat(XpBurst.Burst result) {
        StringJoiner names = new StringJoiner(", ");
        result.sources().forEach((name, source) ->
                names.add(source.count() > 1 ? name + " ×" + source.count() : name));
        String text = result.gains().isEmpty() ? title(result.level()) + "!"
                : "+" + result.total() + " SkyBlock XP · " + names;
        if (result.lastProgress().isPresent() && result.needed().isPresent()) {
            text += " · " + result.lastProgress().getAsLong() + "/" + result.needed().getAsLong();
        }
        if (result.crossed() && !result.gains().isEmpty()) {
            text += result.level().isPresent() ? " · Level " + result.level().getAsLong() + "!" : " · Level up!";
        }
        if (!settings.get(HOVER)) {
            alerts.chat(text);
            return;
        }
        var hover = new StringJoiner("\n");
        for (var gain : result.gains()) hover.add("+" + gain.amount() + " XP · " + gain.reason());
        hover.add("Session +" + total() + " XP");
        level.toNext().ifPresent(xp -> hover.add(xp + " XP to next level"));
        alerts.chat(text, hover.toString());
    }
}
