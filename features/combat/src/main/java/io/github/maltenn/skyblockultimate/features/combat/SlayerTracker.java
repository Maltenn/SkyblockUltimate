package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.SlayerQuestPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Slayer HUD and tracker (roadmap area 9, features 1 and 2): the current quest from the sidebar's
 * {@code Slayer Quest} lines (boss, tier, progress to spawn), an alert when the boss spawns, and per
 * profile: bosses slain, bosses per hour and the average time from quest start to kill.
 *
 * <p>Publishes {@code slayer.boss}, {@code slayer.progress} (the sidebar text, such as
 * {@code 1,234/2,400 Combat XP} or {@code Slay the boss!}), {@code slayer.bosses_session},
 * {@code slayer.bosses_per_hour}, {@code slayer.average_seconds}; fires the triggers
 * {@code slayer.boss_spawned} and {@code slayer.boss_slain} (fields {@code boss}, {@code seconds}).
 */
@RegisterFeature(id = "combat.slayer")
public final class SlayerTracker implements Feature {
    public static final ValueKey<String> BOSS = ValueKey.of("slayer.boss", String.class);
    public static final ValueKey<String> PROGRESS = ValueKey.of("slayer.progress", String.class);
    public static final ValueKey<Long> XP_CURRENT = ValueKey.of("slayer.xp_current", Long.class);
    public static final ValueKey<Long> XP_NEEDED = ValueKey.of("slayer.xp_needed", Long.class);
    public static final ValueKey<Long> XP_LEFT = ValueKey.of("slayer.xp_left", Long.class);
    public static final ValueKey<Double> SPAWN_PERCENT = ValueKey.of("slayer.spawn_percent", Double.class);
    public static final ValueKey<Double> XP_PER_KILL = ValueKey.of("slayer.xp_per_kill", Double.class);
    public static final ValueKey<Long> KILLS_LEFT = ValueKey.of("slayer.kills_left", Long.class);
    public static final ValueKey<Long> SPAWN_ETA_SECONDS = ValueKey.of("slayer.spawn_eta_seconds", Long.class);
    public static final ValueKey<String> KILL_TARGET = ValueKey.of("slayer.kill_target", String.class);
    public static final ValueKey<Double> KILL_TARGET_XP = ValueKey.of("slayer.kill_target_xp", Double.class);
    public static final ValueKey<Long> KILL_TARGET_LEFT = ValueKey.of("slayer.kill_target_left", Long.class);
    public static final ValueKey<String> KILLS_LEFT_BY_MOB = ValueKey.of("slayer.kills_left_by_mob", String.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("slayer.bosses_session", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("slayer.bosses_per_hour", Long.class);
    public static final ValueKey<Long> AVERAGE = ValueKey.of("slayer.average_seconds", Long.class);
    public static final Id TRACKER = Id.of("slayer");
    /** The coin symbol before a profit (round 5). */
    static final String COIN_ICON = Ui.COIN;
    /** The scoreboard counts the quest already, so the card says it only when asked to (Marc, 2026-12-30). */
    public static final Setting<Boolean> SHOW_KILLS_LEFT = Setting.toggle("combat.slayer.show_kills_left", false);
    public static final Setting<Boolean> KILLS_BY_MOB = Setting.toggle("combat.slayer.kills_by_mob", true);
    public static final Setting<Long> KILLS_BY_MOB_ROWS =
            Setting.wholeNumber("combat.slayer.kills_by_mob_rows", 1, 0, 3).onlyIf(KILLS_BY_MOB);
    public static final Setting<Boolean> SPAWN_ALERT = Setting.toggle("combat.slayer.spawn_alert", true);
    public static final Setting<Boolean> SPAWN_SOON = Setting.toggle("combat.slayer.spawn_soon", false);
    public static final Setting<Long> SPAWN_SOON_PERCENT =
            Setting.wholeNumber("combat.slayer.spawn_soon_percent", 85, 50, 99);
    public static final Setting<Long> SPAWN_SOON_SECONDS =
            Setting.wholeNumber("combat.slayer.spawn_soon_seconds", 10, 0, 300);
    public static final Setting<Long> SPAWN_SOON_KILLS =
            Setting.wholeNumber("combat.slayer.spawn_soon_kills", 2, 0, 100);
    /** One line after a boss while a menu has shown that this meter has no drop selected. */
    public static final Setting<Boolean> RNG_EMPTY = Setting.toggle("combat.slayer.rng_empty", true);
    /** Hides the stored XP line while the card shows the same meter. */
    public static final Setting<Boolean> RNG_HIDE_CHAT = Setting.toggle("combat.slayer.rng_hide_chat", false);

    public static final TextPattern STARTED = SlayerQuestPatterns.STARTED;
    /**
     * The boss died. Live chat (2026-12-17 recording, Revenant Horror V and Voidgloom Seraph II)
     * shows only "SLAYER QUEST COMPLETE!" when the quest completes at once, with no "SLAIN" line,
     * so both count; a quest counts once even if both lines arrive.
     * Source: Skyblocker SlayerManager.java; OBSERVED
     */
    public static final TextPattern SLAIN = TextPattern.anchored("chat.combat.slayer_boss_slain",
            "SLAYER ", "\\s*(?:(?<slain>NICE! SLAYER BOSS SLAIN!)|SLAYER QUEST COMPLETE!)\\s*",
            "  NICE! SLAYER BOSS SLAIN!", "  SLAYER QUEST COMPLETE!");
    /** Source: SkyHanni SlayerApi.kt; OBSERVED */
    public static final TextPattern FAILED = TextPattern.anchored("chat.combat.slayer_failed",
            "SLAYER QUEST FAILED!", "\\s*SLAYER QUEST FAILED!\\s*", "  SLAYER QUEST FAILED!");

    static final String NUMBER = "(?:\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})(?:\\.\\d{1,6})?[kKmM]?";
    /**
     * The line under the boss. Hypixel cuts a long line, so the last word can end anywhere: our recordings hold
     * {@code (1,777/10k) Combat} (issue #507) and {@code (660/6.6k) Combat X}.
     * Source: live recordings 2026-12-14 and 2026-12-17, SkyHanni SlayerBossSpawnSoon.kt; VERIFIED
     */
    static final TextPattern SLAYER_PROGRESS = TextPattern.of("sidebar.combat.slayer_progress",
            "(?=\\(.*\\)|[^()]+$)\\(?(?<current>" + NUMBER + ")\\s*/\\s*(?<total>" + NUMBER + ")\\)?\\s+(?<unit>Comb(?:a(?:t(?: XP?)?)?)?|Kills?)",
            "(1,777/10k) Combat", "(660/6.6k) Combat X", "(1,200/2,400) Combat XP", "(4.2k/4.8k) Combat XP", "38/40 Kills",
            "722/1,048 Kills", "(0/4.8k) Combat XP", "(1,000/10k) Combat XP", "(1,000/10k) Combat");
    static final String SLAY = "Slay the boss!";

    static final String KILLS = "kills";
    static final String SECONDS = "seconds";
    /** Kills with a known quest start, the ones the average time counts. */
    static final String TIMED = "timed_kills";

    private static final class Kept {
        Instant questStart;
        /** The current quest's kill is counted, so a later "QUEST COMPLETE" line does not count it again. */
        boolean counted;
        final SlayerSpawn.Warning warning = new SlayerSpawn.Warning();
    }

    private static final WarpMemory<Kept> MEMORY = new WarpMemory<>(Kept::new, WarpMemory.TRANSFER_MILLIS);
    private Kept kept;
    private boolean bossUp;
    /** The quest was seen before its boss, so a boss is news and not a state found on arrival. */
    private boolean beforeBoss;
    /** Until when a missing quest is the boss in its cocoon. It comes back as the same boss, not as a new one. */
    private long cocoonedUntil;
    /** Five seconds in the cocoon, one more until the sidebar says so, and room for lag. */
    static final long COCOON_MILLIS = 10_000;

    /** The quest as the sidebar shows it: boss with tier, and the line under it. */
    record Quest(String boss, String progress, Optional<Progress> amount) {
    }

    record Progress(long current, long total, boolean kills) {
    }

    static boolean fighting(String line) {
        return line != null && FightPatterns.SLAY.compiled().matcher(line).matches();
    }

    static long amount(String text) {
        int places = switch (text.charAt(text.length() - 1)) {
            case 'k', 'K' -> 3;
            case 'm', 'M' -> 6;
            default -> 0;
        };
        String digits = places == 0 ? text : text.substring(0, text.length() - 1);
        return new BigDecimal(digits.replace(",", "")).movePointRight(places).longValue();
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
        SlayerSidebar.READING.join(context);
        SlayerKills.READING.join(context);
        ValuePublisher<Long> session = context.own(values.publish(SESSION));
        ValuePublisher<Long> perHour = context.own(values.publish(PER_HOUR));
        ValuePublisher<Long> average = context.own(values.publish(AVERAGE));
        bossUp = false;
        beforeBoss = false;
        cocoonedUntil = 0;
        SlayerRng rng = new SlayerRng(context);
        SlayerSpawn spawn = new SlayerSpawn(context);
        kept = MEMORY.open(context, fresh -> {
            kept = fresh;
            spawn.warning(fresh.warning);
        });
        spawn.warning(kept.warning);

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
        context.own(tracker.onReset(publishRates));
        context.on(SidebarChanged.class, e -> {
            Optional<Quest> quest = quest(e.sidebar());
            rng.sidebar(quest);
            spawn.sidebar(quest);
            if (quest.isEmpty()) {
                bossUp &= clock.millis() < cocoonedUntil;
                return;
            }
            if (kept.questStart == null) {
                kept.questStart = clock.instant();
            }
            boolean up = fighting(quest.get().progress());
            if (up && !bossUp && beforeBoss) {
                triggers.fire(Id.of("slayer.boss_spawned"), Map.of("boss", quest.get().boss()));
                if (settings.get(SPAWN_ALERT)) {
                    var line = SlayerLevels.fromBoss(quest.get().boss());
                    alerts.toast(line == null ? "" : line.icon(), "Boss spawned", quest.get().boss(), false, 3);
                    alerts.sound(Alerts.Sound.WARNING);
                }
            }
            bossUp = up || bossUp && clock.millis() < cocoonedUntil;
            beforeBoss |= !up;
        });
        context.own(chat.on(context.featureId(), CocoonPatterns.SLAYER, m -> cocoonedUntil = clock.millis() + COCOON_MILLIS));
        context.own(chat.on(context.featureId(), STARTED, m -> {
            cocoonedUntil = 0;
            spawn.reset();
            beforeBoss = true;
            kept.questStart = clock.instant();
            kept.counted = false;
        }));
        context.own(chat.on(context.featureId(), FAILED, m -> {
            cocoonedUntil = 0;
            spawn.reset();
            kept.questStart = null;
            kept.counted = false;
        }));
        context.own(chat.on(context.featureId(), SLAIN, m -> {
            cocoonedUntil = 0;
            if (kept.counted) {
                kept.counted = false; // the claim line after a "SLAIN" line: same boss
                return;
            }
            kept.counted = m.group("slain") != null;
            spawn.reset();
            long seconds = kept.questStart == null ? 0 : Duration.between(kept.questStart, clock.instant()).toSeconds();
            tracker.count(KILLS, 1);
            if (seconds > 0) {
                tracker.count(SECONDS, seconds);
                tracker.count(TIMED, 1);
            }
            triggers.fire(Id.of("slayer.boss_slain"), Map.of("boss", values.get(BOSS).orElse(""), "seconds", seconds));
            kept.questStart = null;
            // The sidebar still says "Slay the boss!" for a moment: bossUp waits for its next line.
            publishRates.run();
        }));
        context.scheduler().every(100, publishRates);
        publishRates.run();

        context.own(context.service(Hud.class).add(HudWidget.builder("combat.slayer")
                .name("hud.combat.slayer")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f))
                .content(reader -> content(reader, settings.get(SHOW_KILLS_LEFT), settings.get(SPAWN_SOON_KILLS),
                        settings.get(KILLS_BY_MOB_ROWS)))
                // A kill, a new quest, boss health in a fight, profit; the rates decay on their own.
                .activity(SESSION, BOSS, XP_CURRENT, BossHighlight.HEALTH, SlayerProfit.PROFIT_SESSION,
                        SlayerRng.PERCENT, SlayerLevel.XP, BlazeDaggers.ATTUNEMENT, VoidGlyphs.STATE, VoidGlyphs.SKULLS,
                        SlayerWrong.STATE, Bloodfiend.PHASE, Bloodfiend.HEALTH, SvenPups.COUNT,
                        Packmaster.STATE, Packmaster.FRENZY)
                .preview(Bloodfiend.PHASE, "mania")
                .preview(Bloodfiend.MANIA_SECONDS, 14.2)
                .preview(Bloodfiend.MANIA_SAFE, true)
                .preview(Bloodfiend.STEAK_HP, 140L)
                .preview(Bloodfiend.SPRINGS, 1L)
                .preview(Bloodfiend.EFFECT_DISTANCE, 6.5)
                .preview(SlayerWrong.STATE, "wrong_area")
                .preview(SlayerWrong.WHERE, "Spider's Den")
                .preview(SlayerLevel.CURRENT, 7L)
                .preview(SlayerLevel.LEFT, 123_456L)
                .preview(SlayerLevel.PERCENT, 58.8)
                .preview(SlayerLevel.BOSSES, 247L)
                .preview(SlayerLevel.ETA, 15_000L)
                .preview(SlayerRng.PERCENT, 92.0)
                .preview(SlayerRng.XP, "92,000/100,000 XP")
                .preview(SlayerRng.DROP, "Scythe Blade 18.2M")
                .preview(SlayerRng.LEFT, 16L)
                .preview(BOSS, "Revenant Horror IV")
                .preview(PROGRESS, "1,234/2,400 Combat XP")
                .preview(KILLS_LEFT, 6L)
                .preview(KILL_TARGET, "Revenant")
                .preview(KILL_TARGET_XP, 200.0)
                .preview(KILL_TARGET_LEFT, 6L)
                .preview(KILLS_LEFT_BY_MOB, "Revenant 6 · Crypt Ghoul 9")
                .preview(SPAWN_ETA_SECONDS, 24L)
                .preview(SESSION, 12L)
                .preview(PER_HOUR, 18L)
                .preview(AVERAGE, 145L)
                .preview(BossHighlight.HEALTH, 2_400_000L)
                .preview(BossHighlight.TIMER, "02:41")
                .preview(BlazeDaggers.ATTUNEMENT, "spirit")
                .preview(BlazeDaggers.HITS_LEFT, 6L)
                .preview(BlazeDaggers.ADVICE, "Right-click: Spirit")
                .preview(BlazeDaggers.ACTION, "switch")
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
            if (LineMatcher.once(FightPatterns.QUEST, lines.get(i).strip()) == null) {
                continue;
            }
            Matcher boss = FightPatterns.BOSS_LINE.compiled().matcher(lines.get(i + 1).strip());
            if (!boss.matches()) {
                return Optional.empty();
            }
            String progress = i + 2 < lines.size() ? lines.get(i + 2).strip() : "";
            Matcher match = SLAYER_PROGRESS.compiled().matcher(progress);
            Optional<Progress> parsed = Optional.empty();
            if (match.matches()) {
                long current = amount(match.group("current"));
                long total = amount(match.group("total"));
                if (total > 0 && current <= total) {
                    parsed = Optional.of(new Progress(current, total, match.group("unit").startsWith("Kill")));
                }
                String unit = match.group("unit");
                // A word the game cut off is shown whole.
                progress = progress.substring(0, match.start("unit")).replace("(", "").replace(")", "")
                        + (unit.startsWith("Kill") ? "Kills" : unit.endsWith("XP") ? unit : "Combat");
            }
            return Optional.of(new Quest(SlayerLevels.canonical(boss.group("boss")) + " " + boss.group("tier"), progress, parsed));
        }
        return Optional.empty();
    }

    /** From here on the boss is near enough to say so, whatever the warning is set to. */
    private static final long SOON_KILLS = 5;
    /** A boss with less time than this is about to leave. */
    private static final long LATE_SECONDS = 30;

    /** The boss's own clock, {@code 02:41}, as every other time here is written. */
    static String timeLeft(String clock) {
        long seconds = seconds(clock);
        return seconds == Long.MAX_VALUE ? clock : SkyblockCalendar.countdown(seconds);
    }

    /** That clock in seconds, or the largest number when it is no clock. */
    private static long seconds(String clock) {
        int colon = clock.indexOf(':');
        try {
            return Long.parseLong(clock.substring(0, Math.max(0, colon))) * 60 + Long.parseLong(clock.substring(colon + 1));
        } catch (NumberFormatException e) {
            return Long.MAX_VALUE;
        }
    }

    static Element content(ValueReader values) {
        return content(values, SHOW_KILLS_LEFT.defaultValue(), SPAWN_SOON_KILLS.defaultValue(), KILLS_BY_MOB_ROWS.defaultValue());
    }

    static Element content(ValueReader values, boolean killsLeft, long warning, long others) {
        // Tracking runs everywhere, but these islands have their own card below the sidebar.
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        if (island.equals("garden") || island.equals("dungeon")) {
            return Element.EMPTY;
        }
        Optional<String> boss = values.get(BOSS);
        Optional<Long> health = values.get(BossHighlight.HEALTH);
        Optional<String> shield = values.get(BlazeDaggers.ATTUNEMENT);
        long session = values.get(SESSION).orElse(0L);
        long rate = values.get(PER_HOUR).orElse(0L);
        Optional<Long> average = values.get(AVERAGE);
        Optional<Long> profit = values.get(SlayerProfit.PROFIT_SESSION).filter(p -> p != 0
                || values.get(SlayerProfit.PROFIT_UNPRICED).orElse(false));
        if (boss.isEmpty() && health.isEmpty() && shield.isEmpty() && session == 0 && rate == 0 && average.isEmpty()
                && profit.isEmpty() && values.get(SlayerRng.PERCENT).isEmpty()
                && values.get(VoidGlyphs.STATE).isEmpty() && values.get(VoidGlyphs.SKULLS).orElse(0L) == 0
                && values.get(VoidLaser.STATE).isEmpty() && values.get(Bloodfiend.PHASE).isEmpty()
                && values.get(Revenant.STATE).isEmpty() && values.get(Packmaster.STATE).isEmpty()
                && values.get(Packmaster.FRENZY).orElse(0L) == 0) {
            return Element.EMPTY;
        }
        // No title: the sidebar already names the quest and its progress (density first). In a
        // fight the HUD shows health and the timer (a phase warning first); else kills and profit.
        // The rest waits for the details key.
        boolean details = values.get(HudWidget.EXPANDED).orElse(false);
        List<Element> rows = new ArrayList<>();
        values.get(KILLS_LEFT).filter(k -> killsLeft && k > 0 && (details || k <= Math.max(warning, SOON_KILLS))).ifPresent(k -> {
            String eta = values.get(SPAWN_ETA_SECONDS).map(s -> " · ~" + s + "s").orElse("");
            Optional<String> target = values.get(KILL_TARGET);
            String label = target.map(name -> "~" + k + " " + name).orElseGet(() -> SlayerSpawn.killsLabel(k));
            rows.add(Ui.keyRow("Boss in", label + eta, k <= warning ? Tone.WARNING : Tone.NEUTRAL));
            if (details && others > 0) {
                values.get(KILLS_LEFT_BY_MOB).ifPresent(list -> {
                    String hint = java.util.Arrays.stream(list.split(" · "))
                            .filter(entry -> !entry.equals(target.orElse("") + " " + k))
                            .limit(others).collect(java.util.stream.Collectors.joining(" · "));
                    if (!hint.isEmpty()) {
                        rows.add(Ui.row("Or kill", hint));
                    }
                });
            }
        });
        switch (values.get(VoidGlyphs.STATE).orElse("")) {
            case "unavailable" -> rows.add(Ui.hint("Glyph marker unavailable"));
            case "carried" -> rows.add(Ui.row("Glyph", "In hand", Tone.WARNING));
            case "thrown" -> rows.add(Ui.row("Glyph", "Incoming", Tone.WARNING));
            case "placed" -> {
                double left = values.get(VoidGlyphs.SECONDS).orElse(0.0);
                long glyphs = values.get(VoidGlyphs.COUNT).orElse(1L);
                Tone tone = left < 2 ? Tone.DANGER : Tone.WARNING;
                String text = (glyphs > 1 ? glyphs + "× " : "") + left + "s left"
                        + values.get(VoidGlyphs.DISTANCE).map(d -> " · " + d + " m").orElse("")
                        + (values.get(VoidGlyphs.IN_REACH).orElse(false) ? " · in reach" : "");
                rows.add(Ui.row("Glyph", text, tone));
                rows.add(Ui.meter((float) (left / values.get(VoidGlyphs.LIFETIME).orElse(5.0)), tone));
            }
            default -> { }
        }
        values.get(VoidGlyphs.SKULLS).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Heads",
                n + values.get(VoidGlyphs.SKULL_DISTANCE).map(d -> " · " + d + " m").orElse(""), Tone.WARNING)));
        switch (values.get(VoidLaser.STATE).orElse("")) {
            case "laser" -> {
                double left = values.get(VoidLaser.SECONDS).orElse(0.0);
                String text = VoidLaser.display(left, values.get(VoidLaser.SOURCE).orElse("").equals("health"),
                        values.get(VoidLaser.INDEX).orElse(0L), values.get(VoidLaser.TOTAL).orElse(0L));
                rows.add(Ui.row("Laser ends in", text, left < 2 ? Tone.SUCCESS : Tone.DANGER));
                rows.add(Ui.meter((float) (left / values.get(VoidLaser.LENGTH).orElse(8.0)), Tone.DANGER));
            }
            case "soon" -> values.get(VoidLaser.NEXT_HEALTH).ifPresent(n ->
                    rows.add(Ui.row("Laser in", shortNumber(n) + " HP", Tone.WARNING)));
            default -> {
                if (details) {
                    values.get(VoidLaser.NEXT_HEALTH).ifPresent(n -> rows.add(Ui.row("Next laser", shortNumber(n) + " HP")));
                }
            }
        }
        Bloodfiend.rows(rows, values);
        Revenant.rows(rows, values);
        Packmaster.rows(rows, values);
        Tarantula.rows(rows, values);
        SvenPups.rows(rows, values);
        if (shield.isPresent()) {
            String count = values.get(BlazeDaggers.HITS_LEFT).map(n -> " · " + n + (n == 1 ? " hit" : " hits")).orElse("");
            rows.add(Ui.row("Shield", shield.get().substring(0, 1).toUpperCase(Locale.ROOT) + shield.get().substring(1) + count,
                    shield.get().equals("immune") ? Tone.DANGER : Tone.NEUTRAL));
            values.get(BlazeDaggers.ADVICE).ifPresent(text -> rows.add(Ui.row("Dagger", text,
                    DaggerAdvice.Advice.tone(values.get(BlazeDaggers.ACTION).orElse("")))));
            Vengeance.rows(rows, values);
        } else if (health.isPresent()) {
            values.get(BossHighlight.PHASE).ifPresent(p -> rows.add(Ui.row("Phase", p, Tone.WARNING)));
        }
        if (health.isPresent()) {
            // Both stand above the boss's head.
            if (details) rows.add(Ui.row("Boss health", shortNumber(health.get())));
            values.get(BossHighlight.TIMER).ifPresent(t -> {
                boolean late = seconds(t) < LATE_SECONDS;
                if (details || late) rows.add(Ui.row("Time left", timeLeft(t), late ? Tone.WARNING : Tone.NEUTRAL));
            });
            values.get(BossHighlight.TIME_TO_KILL).ifPresent(t -> rows.add(Ui.row("Dies in", "~" + t + "s")));
        }
        SlayerWrong.rows(rows, values);
        // Only what to do now. The counts wait for the details key: after a quest they followed the player to other islands.
        boolean counts = details;
        if (counts && (session > 0 || rate > 0)) rows.add(Ui.row("Bosses killed", Span.of(Long.toString(session), ThemeTokens.TEXT),
                Span.of(Ui.perHour(rate, Long.toString(rate)), ThemeTokens.HUD_LABEL)));
        String prefix = values.get(SlayerProfit.PROFIT_UNPRICED).orElse(false) ? "~" : "";
        String unit = details ? values.get(SlayerProfit.PROFIT_PER_BOSS)
                .map(n -> " · " + SlayerProfit.compact(n) + "/boss").orElse("") : "";
        profit.filter(p -> counts).ifPresent(p -> {
            Tone tone = p >= 0 ? Tone.SUCCESS : Tone.DANGER;
            rows.add(Ui.itemRow(COIN_ICON, "Session profit", new Span(prefix + SlayerProfit.signed(p) + unit,
                    tone.text(), true)));
        });
        if (!details) return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
        average.ifPresent(a -> rows.add(Ui.row("Avg boss time", SkyblockCalendar.countdown(a))));
        profit.flatMap(p -> values.get(SlayerProfit.PROFIT_PER_HOUR)).filter(h -> h != 0).ifPresent(h -> rows.add(Ui.itemRow(COIN_ICON,
                "Profit/h", new Span(prefix + SlayerProfit.signed(h),
                        h >= 0 ? ThemeTokens.SUCCESS : ThemeTokens.DANGER, true))));
        if (values.get(SlayerProfit.PROFIT_BREAKDOWN).orElse(true)) {
            values.get(SlayerProfit.PROFIT_DROPS).ifPresent(n -> rows.add(Ui.row("Drop value", SlayerProfit.compact(n))));
            values.get(SlayerProfit.PROFIT_SACKS).ifPresent(n -> rows.add(Ui.row("Sack value", SlayerProfit.compact(n))));
            values.get(SlayerProfit.PROFIT_MOB_COINS).filter(n -> n != 0)
                    .ifPresent(n -> rows.add(Ui.row("Mob coins", SlayerProfit.compact(n))));
            values.get(SlayerProfit.PROFIT_FEES).ifPresent(n ->
                    rows.add(Ui.row("Quest cost", SlayerProfit.compact(n), Tone.DANGER)));
            values.get(SlayerProfit.PROFIT_BEST_TIER).ifPresent(label -> rows.add(Ui.hint(label)));
        }
        values.get(SlayerProfit.LAST_DROP).ifPresent(d -> rows.add(Ui.row("Last drop", d)));
        SlayerRng.rows(rows, values, rate);
        SlayerLevel.rows(rows, values);
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
    }

    /** 2,400,000 as 2.4M, as Hypixel shows boss health. */
    static String shortNumber(long n) {
        if (n >= 1_000_000_000) {
            return tenths(n, 1_000_000_000) + "B";
        }
        if (n >= 1_000_000) {
            return tenths(n, 1_000_000) + "M";
        }
        if (n >= 10_000) {
            return tenths(n, 1_000) + "k";
        }
        return grouped(n);
    }

    /** 1234567 as 1,234,567. {@code String.format} costs over a kilobyte, and the cards write many numbers. */
    static String grouped(long n) {
        if (n > -1_000 && n < 1_000) return Long.toString(n);
        String digits = Long.toString(n);
        int start = n < 0 ? 1 : 0;
        var text = new StringBuilder(digits.length() + digits.length() / 3);
        for (int i = 0; i < digits.length(); i++) {
            if (i > start && (digits.length() - i) % 3 == 0) text.append(',');
            text.append(digits.charAt(i));
        }
        return text.toString();
    }

    /** {@code n / unit} with one decimal, rounded half up, and none for a whole number. */
    private static String tenths(long n, long unit) {
        long tenth = unit / 10;
        long rounded = n / tenth + (n % tenth >= tenth / 2 ? 1 : 0);
        return rounded % 10 == 0 ? Long.toString(rounded / 10) : rounded / 10 + "." + rounded % 10;
    }
}
