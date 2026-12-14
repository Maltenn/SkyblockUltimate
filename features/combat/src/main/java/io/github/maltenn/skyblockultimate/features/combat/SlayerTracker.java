package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Slayer HUD and tracker (roadmap area 9, features 1 and 2): the current quest from the sidebar's
 * {@code Slayer Quest} lines (boss, tier, progress to spawn), an alert when the boss spawns, and per
 * profile: bosses slain, bosses per hour and the average time from quest start to kill.
 *
 * <p>Publishes {@code slayer.boss}, {@code slayer.progress} (the sidebar text, such as
 * {@code 1,234/2,400 Combat XP} or {@code Slay the boss!}), {@code slayer.bosses_session},
 * {@code slayer.bosses_per_hour}, {@code slayer.average_seconds}; fires the triggers
 * {@code slayer.boss_spawned} and {@code slayer.boss_slain} (fields {@code boss}, {@code seconds}).
 *
 * <p>Unverified wording, from the wiki and the reference mods: the sidebar lines and the chat
 * lines below.
 */
@RegisterFeature(id = "combat.slayer")
public final class SlayerTracker implements Feature {
    public static final ValueKey<String> BOSS = ValueKey.of("slayer.boss", String.class);
    public static final ValueKey<String> PROGRESS = ValueKey.of("slayer.progress", String.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("slayer.bosses_session", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("slayer.bosses_per_hour", Long.class);
    public static final ValueKey<Long> AVERAGE = ValueKey.of("slayer.average_seconds", Long.class);
    public static final Id TRACKER = Id.of("slayer");
    public static final Setting<Boolean> SPAWN_ALERT = Setting.toggle("combat.slayer.spawn_alert", true);

    public static final TextPattern STARTED = TextPattern.anchored("chat.combat.slayer_started",
            "SLAYER QUEST STARTED!", "\\s*SLAYER QUEST STARTED!\\s*", "  SLAYER QUEST STARTED!");
    public static final TextPattern SLAIN = TextPattern.anchored("chat.combat.slayer_boss_slain",
            "SLAYER BOSS SLAIN!", "\\s*NICE! SLAYER BOSS SLAIN!\\s*", "  NICE! SLAYER BOSS SLAIN!");
    public static final TextPattern FAILED = TextPattern.anchored("chat.combat.slayer_failed",
            "SLAYER QUEST FAILED!", "\\s*SLAYER QUEST FAILED!\\s*", "  SLAYER QUEST FAILED!");

    static final String QUEST_LINE = "Slayer Quest";
    private static final Pattern BOSS_LINE = Pattern.compile("^(?<boss>[A-Za-z' ]+?) (?<tier>[IVX]+)$");
    static final String SLAY = "Slay the boss!";
    static final String KILLS = "kills";
    static final String SECONDS = "seconds";
    /** Kills with a known quest start, the ones the average time counts. */
    static final String TIMED = "timed_kills";

    private Instant questStart;
    private boolean bossUp;

    /** The quest as the sidebar shows it: boss with tier, and the line under it. */
    record Quest(String boss, String progress) {
    }

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        InstantSource clock = context.service(InstantSource.class);
        Alerts alerts = context.service(Alerts.class);
        Settings settings = context.service(Settings.class);
        Triggers triggers = context.service(Triggers.class);
        ChatPatterns chat = context.service(ChatPatterns.class);
        ValuePublisher<String> boss = context.own(values.publish(BOSS));
        ValuePublisher<String> progress = context.own(values.publish(PROGRESS));
        ValuePublisher<Long> session = context.own(values.publish(SESSION));
        ValuePublisher<Long> perHour = context.own(values.publish(PER_HOUR));
        ValuePublisher<Long> average = context.own(values.publish(AVERAGE));
        questStart = null;
        bossUp = false;

        Runnable publishRates = () -> {
            double kills = tracker.session(KILLS);
            session.set(Math.round(kills));
            perHour.set(Math.round(tracker.perHour(KILLS)));
            double timed = tracker.total(TIMED);
            if (timed > 0) {
                average.set(Math.round(tracker.total(SECONDS) / timed));
            } else {
                average.clear();
            }
        };
        context.on(SidebarChanged.class, e -> {
            Optional<Quest> quest = quest(e.sidebar());
            if (quest.isEmpty()) {
                boss.clear();
                progress.clear();
                bossUp = false;
                return;
            }
            boss.set(quest.get().boss());
            progress.set(quest.get().progress());
            if (questStart == null) {
                questStart = clock.instant();
            }
            boolean up = quest.get().progress().equals(SLAY);
            if (up && !bossUp) {
                triggers.fire(Id.of("slayer.boss_spawned"), Map.of("boss", quest.get().boss()));
                if (settings.get(SPAWN_ALERT)) {
                    alerts.title("Boss spawned!", 2);
                    alerts.sound(Alerts.Sound.WARNING);
                }
            }
            bossUp = up;
        });
        context.own(chat.on(context.featureId(), STARTED, m -> questStart = clock.instant()));
        context.own(chat.on(context.featureId(), FAILED, m -> questStart = null));
        context.own(chat.on(context.featureId(), SLAIN, m -> {
            long seconds = questStart == null ? 0 : Duration.between(questStart, clock.instant()).toSeconds();
            tracker.add(KILLS, 1);
            if (seconds > 0) {
                tracker.add(SECONDS, seconds);
                tracker.add(TIMED, 1);
            }
            triggers.fire(Id.of("slayer.boss_slain"), Map.of("boss", values.get(BOSS).orElse(""), "seconds", seconds));
            questStart = null;
            bossUp = false;
            publishRates.run();
        }));
        context.scheduler().every(100, publishRates);
        publishRates.run();

        context.own(context.service(Hud.class).add(HudWidget.builder("combat.slayer")
                .name("hud.combat.slayer")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 60))
                .content(SlayerTracker::content)
                .preview(BOSS, "Revenant Horror IV")
                .preview(PROGRESS, "1,234/2,400 Combat XP")
                .preview(SESSION, 12L)
                .preview(PER_HOUR, 18L)
                .preview(AVERAGE, 145L)
                .preview(BossHighlight.HEALTH, 2_400_000L)
                .preview(BossHighlight.TIMER, "02:41")
                .preview(BossHighlight.PHASE, "12 hits")
                .preview(BossHighlight.TIME_TO_KILL, 8L)
                .preview(SlayerProfit.PROFIT_SESSION, 41_200_000L)
                .preview(SlayerProfit.PROFIT_PER_HOUR, 18_600_000L)
                .preview(SlayerProfit.LAST_DROP, "Scythe Blade 18.2M")
                .build()));
    }

    /** The Slayer Quest lines: the line after {@code Slayer Quest} is the boss, the next the progress. */
    static Optional<Quest> quest(Sidebar sidebar) {
        List<String> lines = sidebar.lines();
        for (int i = 0; i + 1 < lines.size(); i++) {
            if (!lines.get(i).strip().equals(QUEST_LINE)) {
                continue;
            }
            Matcher boss = BOSS_LINE.matcher(lines.get(i + 1).strip());
            if (!boss.matches()) {
                return Optional.empty();
            }
            String progress = i + 2 < lines.size() ? lines.get(i + 2).strip() : "";
            if (progress.startsWith("(") && progress.contains(")")) {
                // "(1,234/2,400) Combat XP" reads better without the brackets.
                progress = progress.substring(1).replaceFirst("\\)", "");
            }
            return Optional.of(new Quest(boss.group("boss") + " " + boss.group("tier"), progress));
        }
        return Optional.empty();
    }

    static Element content(ValueReader values) {
        Optional<String> boss = values.get(BOSS);
        long session = values.get(SESSION).orElse(0L);
        long rate = values.get(PER_HOUR).orElse(0L);
        Optional<Long> average = values.get(AVERAGE);
        Element head = Element.text(Span.of("Slayer ", ThemeTokens.TEXT_MUTED),
                Span.of(boss.orElse("no quest"), ThemeTokens.TEXT),
                Span.of(values.get(PROGRESS).map(p -> "  " + p).orElse(""), ThemeTokens.ACCENT));
        Optional<Long> health = values.get(BossHighlight.HEALTH);
        if (health.isPresent()) {
            head = Element.text(Span.of("Slayer ", ThemeTokens.TEXT_MUTED),
                    Span.of(boss.orElse("Boss"), ThemeTokens.TEXT),
                    Span.of("  " + shortNumber(health.get()) + "❤", ThemeTokens.ACCENT),
                    Span.of(values.get(BossHighlight.PHASE).map(p -> "  " + p).orElse(""), ThemeTokens.TEXT),
                    Span.of(values.get(BossHighlight.TIME_TO_KILL).map(t -> "  ~" + t + "s").orElse(""), ThemeTokens.TEXT),
                    Span.of(values.get(BossHighlight.TIMER).map(t -> "  " + t).orElse(""), ThemeTokens.TEXT_MUTED));
        }
        Element stats = Element.text(Span.of(session + " slain, " + rate + "/h", ThemeTokens.TEXT),
                Span.of(average.map(a -> "  avg " + a / 60 + "m " + String.format("%02d", a % 60) + "s").orElse(""),
                        ThemeTokens.TEXT_MUTED));
        Optional<Long> profit = values.get(SlayerProfit.PROFIT_SESSION);
        if (profit.isEmpty() || profit.get() == 0) {
            return Element.column(1, head, stats);
        }
        Element money = Element.text(
                Span.of((profit.get() >= 0 ? "+" : "-") + shortNumber(Math.abs(profit.get())), ThemeTokens.ACCENT),
                Span.of(values.get(SlayerProfit.PROFIT_PER_HOUR).map(h -> "  " + shortNumber(Math.abs(h))
                        + (h < 0 ? " lost" : "") + "/h").orElse(""), ThemeTokens.TEXT),
                Span.of(values.get(SlayerProfit.LAST_DROP).map(d -> "  " + d).orElse(""), ThemeTokens.TEXT_MUTED));
        return Element.column(1, head, stats, money);
    }

    /** 2,400,000 as 2.4M, as Hypixel shows boss health. */
    static String shortNumber(long n) {
        if (n >= 1_000_000_000) {
            return trim(n / 1e9) + "B";
        }
        if (n >= 1_000_000) {
            return trim(n / 1e6) + "M";
        }
        if (n >= 10_000) {
            return trim(n / 1e3) + "k";
        }
        return String.format(java.util.Locale.ROOT, "%,d", n);
    }

    private static String trim(double v) {
        String s = String.format(java.util.Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
