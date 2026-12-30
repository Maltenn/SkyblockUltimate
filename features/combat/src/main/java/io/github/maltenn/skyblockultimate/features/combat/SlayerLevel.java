package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevelState.History;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.time.Instant;
import java.time.InstantSource;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Slayer XP, independent of spawn Combat XP and RNG storage. Chat follows Skyblocker SlayerManager.java. */
@RegisterFeature(id = "combat.slayer_level")
public final class SlayerLevel implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("combat.slayer_level.hud", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("combat.slayer_level.panel", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("combat.slayer_level.tooltip", true);
    public static final Setting<Boolean> ALERT = Setting.toggle("combat.slayer_level.alert", false);
    public static final Setting<Long> NEAR = Setting.wholeNumber("combat.slayer_level.near_bosses", 1, 0, 20);
    public static final Setting<Long> BONUS = Setting.wholeNumber("combat.slayer_level.xp_bonus_percent", 0, 0, 200);

    static final ValueKey<String> TYPE = ValueKey.of("slayer.level.type", String.class);
    static final ValueKey<Long> CURRENT = ValueKey.of("slayer.level.current", Long.class);
    static final ValueKey<Long> XP = ValueKey.of("slayer.level.xp", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("slayer.level.xp_to_next", Long.class);
    static final ValueKey<Double> PERCENT = ValueKey.of("slayer.level.percent", Double.class);
    static final ValueKey<Double> PER_BOSS = ValueKey.of("slayer.level.xp_per_boss", Double.class);
    static final ValueKey<Long> BOSSES = ValueKey.of("slayer.level.bosses_to_next", Long.class);
    static final ValueKey<Long> ETA = ValueKey.of("slayer.level.eta_seconds", Long.class);
    static final ValueKey<Boolean> MAXED = ValueKey.of("slayer.level.maxed", Boolean.class);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of("slayer.level.hud", Boolean.class);
    private static final ValueKey<Long> WARNING = ValueKey.of("slayer.level.near_bosses", Long.class);
    static final ValueKey<Boolean> AATROX = ValueKey.of("mayor.perk.slayer_xp_buff.active", Boolean.class);
    static final ValueKey<Boolean> AURA = ValueKey.of("mayor.perk.work_smarter.active", Boolean.class);
    static final ValueKey<Boolean> SLASHED = ValueKey.of("mayor.perk.slashed_pricing.active", Boolean.class);

    static final String WORD = "(?<word>Zombie|Spider|Wolf|Enderman|Blaze|Vampire)";
    static final String NUMBER = "(?:\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})";
    /** Source: Skyblocker SlayerManager.java, live recording 2026-12-17; VERIFIED */
    static final TextPattern LEVEL = TextPattern.anchored("chat.combat.slayer_level", "Slayer LVL",
            "\\s*" + WORD + " Slayer LVL (?<level>\\d) - (?:Next LVL in (?<left>" + NUMBER
                    + ") XP!|LVL MAXED OUT!)\\s*", "   Zombie Slayer LVL 7 - Next LVL in 123,456 XP!",
            "   Wolf Slayer LVL 9 - LVL MAXED OUT!");
    /** Source: Skyblocker SlayerManager.java; OBSERVED */
    static final TextPattern UP = TextPattern.anchored("chat.combat.slayer_level_up", "LVL UP!",
            "\\s*LVL UP! ➜ " + WORD + " Slayer LVL (?<level>[1-9])\\s*", "  LVL UP! ➜ Zombie Slayer LVL 8");

    private final Map<SlayerLevels, SlayerLevelState> states = new EnumMap<>(SlayerLevels.class);
    private final Map<SlayerLevels, ValuePublisher<Long>> levels = new EnumMap<>(SlayerLevels.class);
    private final Map<SlayerLevels, Long> beforeUp = new EnumMap<>(SlayerLevels.class);
    private final Map<Tier, History> learned = new HashMap<>();
    private final Map<Tier, Long> firstPending = new HashMap<>();
    private static final class Kept {
        final Set<String> announced = new HashSet<>();
        final Set<String> warned = new HashSet<>();
    }

    private static final WarpMemory<Kept> MEMORY = new WarpMemory<>(Kept::new, WarpMemory.SESSION);
    private Kept kept;
    private Tracker tracker;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private SlayerLevelMenus menus;
    private Tier quest;
    private Instant expires;
    private SlayerLevels last;
    private boolean identified;
    private ValuePublisher<String> type;
    private ValuePublisher<Long> current, xp, left, bosses, eta;
    private ValuePublisher<Double> percent, perBoss;
    private ValuePublisher<Boolean> maxed;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        SlayerKills.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("slayer_level"));
        kept = MEMORY.open(context, fresh -> kept = fresh);
        type = context.own(values.publish(TYPE));
        current = context.own(values.publish(CURRENT));
        xp = context.own(values.publish(XP));
        left = context.own(values.publish(LEFT));
        bosses = context.own(values.publish(BOSSES));
        eta = context.own(values.publish(ETA));
        percent = context.own(values.publish(PERCENT));
        perBoss = context.own(values.publish(PER_BOSS));
        maxed = context.own(values.publish(MAXED));
        for (var line : SlayerLevels.values()) {
            levels.put(line, context.own(values.publish(ValueKey.of("slayer.level." + line.type, Long.class))));
        }
        var visible = context.own(values.publish(VISIBLE));
        var warning = context.own(values.publish(WARNING));
        visible.set(settings.get(HUD));
        warning.set(settings.get(NEAR));
        context.own(settings.onChange(HUD, visible::set));
        context.own(settings.onChange(NEAR, n -> {
            warning.set(n);
            publish();
        }));
        context.own(settings.onChange(BONUS, n -> publish()));
        context.own(values.observe(AATROX, v -> publish()));
        context.own(values.observe(AURA, v -> publish()));
        context.own(values.observe(SlayerTracker.AVERAGE, v -> publish()));
        context.own(values.observe(SlayerTracker.PER_HOUR, v -> publish()));
        menus = new SlayerLevelMenus(context, this);
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (identified) reset();
            if (id.isPresent()) attachProfile();
        }));
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) attachProfile();
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        var game = context.service(SkyblockState.class);
        sidebar(game.sidebar());
        game.menu().ifPresent(menus::read);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), LEVEL, this::reward));
        context.own(chat.on(context.featureId(), UP, match -> {
            var line = SlayerLevels.fromWord(match.group("word"));
            if (line != null) levelOnly(line, (int) match.number("level"), true);
        }));
        context.scheduler().every(20, () -> {
            if (expires != null && clock.instant().isAfter(expires)) {
                expires = null;
                quest = null;
                publish();
            }
        });
    }

    private void reset() {
        identified = false;
        states.clear();
        beforeUp.clear();
        learned.clear();
        firstPending.clear();
        menus.reset();
        levels.values().forEach(ValuePublisher::clear);
        quest = null;
        expires = null;
        last = null;
        publish();
    }

    private void attachProfile() {
        identified = true;
        for (var line : SlayerLevels.values()) {
            var recent = states.get(line);
            var saved = tracker.label(line.type).flatMap(SlayerLevelState::parse)
                    .filter(s -> s.level() <= line.maxLevel()).orElse(null);
            if (saved != null && (recent == null || recent.level() == saved.level() && recent.toNext() < 0
                    && !recent.maxed() && saved.toNext() >= 0)) {
                states.put(line, saved);
            } else if (recent != null) {
                tracker.setLabel(line.type, recent.format());
            }
            if (states.containsKey(line)) levels.get(line).set((long) states.get(line).level());
            if (saved != null && recent != null && recent.level() > saved.level()) {
                levelUp(line, recent.level());
            }
            for (int i = 1; i <= line.maxTier(); i++) {
                Tier tier = new Tier(line, i);
                var prior = tracker.label(tier.key()).flatMap(History::parse).orElse(null);
                var pending = learned.get(tier);
                if (pending == null) {
                    if (prior != null) learned.put(tier, prior);
                    continue;
                }
                // Replay the pending exponential average against the saved seed in constant space.
                if (prior != null) {
                    double correction = (prior.average() - firstPending.get(tier)) * Math.pow(0.7, pending.samples());
                    pending = new History(pending.average() + correction, prior.samples() + pending.samples());
                    learned.put(tier, pending);
                }
                tracker.setLabel(tier.key(), pending.format());
            }
        }
        firstPending.clear();
        publish();
    }

    private void sidebar(Sidebar sidebar) {
        var active = SlayerTracker.quest(sidebar);
        if (active.isPresent()) {
            var tier = Tier.parse(active.get().boss());
            if (expires == null && Objects.equals(tier, quest)) return;
            quest = tier;
            expires = null;
        } else if (quest != null && expires == null) {
            expires = clock.instant().plus(SlayerProfit.AFTER_KILL);
        } else {
            return;
        }
        publish();
    }

    SlayerLevelState state(SlayerLevels line) {
        return states.get(line);
    }

    void opened(SlayerLevels line) {
        last = line;
        publish();
    }

    void levelOnly(SlayerLevels line, int level, boolean explicit) {
        if (level > line.maxLevel()) return;
        var previous = state(line);
        if (explicit) last = line;
        if (previous == null || level > previous.level()) {
            if (previous != null && previous.xp() >= 0) beforeUp.put(line, previous.xp());
            update(line, new SlayerLevelState(level, -1, -1, level == line.maxLevel(), explicit ? "chat" : "menu"));
        } else if (explicit) {
            publish();
        }
        if (explicit) levelUp(line, level);
    }

    private void reward(TextMatch match) {
        var line = SlayerLevels.fromWord(match.group("word"));
        int level = (int) match.number("level");
        if (line == null || level > line.maxLevel()) return;
        last = line;
        boolean max = match.group("left") == null;
        long remaining = max ? -1 : match.number("left");
        long total = line.cumulative(level, remaining);
        var old = state(line);
        long prior = beforeUp.getOrDefault(line, old == null ? -1 : old.xp());
        beforeUp.remove(line);
        if (old != null && old.level() == level && old.toNext() >= 0 && old.xp() < 0) {
            total = -1; // An incompatible goal or backwards reading made this threshold suspect.
        }
        if (prior >= 0 && total >= 0) {
            long delta = total - prior;
            if (delta < 0) {
                total = -1;
            } else if (delta > 0 && validTier(line) && delta <= 4L * quest.base()) {
                if (!identified) firstPending.putIfAbsent(quest, delta);
                History history = learned.compute(quest, (key, h) ->
                        h == null ? new History(delta, 1) : h.add(delta));
                if (identified) tracker.setLabel(quest.key(), history.format());
            }
        }
        update(line, new SlayerLevelState(level, total, remaining, max, "chat"));
    }

    void update(SlayerLevels line, SlayerLevelState next) {
        if (next.toNext() >= 0 || next.maxed()) beforeUp.remove(line);
        var old = states.put(line, next);
        levels.get(line).set((long) next.level());
        if (identified && !next.equals(old)) tracker.setLabel(line.type, next.format());
        publish();
        if (old != null && next.level() > old.level()) levelUp(line, next.level());
    }

    private void levelUp(SlayerLevels line, int level) {
        if (!kept.announced.add(line.type + level)) return;
        triggers.fire(Id.of("slayer.level_up"), Map.of("type", line.type, "level", (long) level));
        if (settings.get(ALERT)) {
            alerts.line(line.word + " Slayer LVL " + level + "!", 4);
        }
    }

    private boolean validTier(SlayerLevels line) {
        return quest != null && quest.line() == line && (expires == null || !clock.instant().isAfter(expires));
    }

    double reward(Tier tier) {
        var measured = learned.get(tier);
        if (measured != null) return measured.average();
        var shown = menus.reward(tier);
        if (shown != null) return shown;
        return tier.base() * (values.get(AATROX).orElse(false) ? 1.25 : 1)
                * (values.get(AURA).orElse(false) ? 1.5 : 1) * (1 + settings.get(BONUS) / 100.0);
    }

    long seconds(long count) {
        long average = values.get(SlayerTracker.AVERAGE).orElse(0L);
        if (average > 0) return count * average;
        long rate = values.get(SlayerTracker.PER_HOUR).orElse(0L);
        return rate > 0 ? Math.round(count * 3600.0 / rate) : -1;
    }

    private void publish() {
        var line = quest != null && expires == null ? quest.line() : last;
        var state = line == null ? null : state(line);
        if (line == null) type.clear();
        else type.set(line.type);
        if (state == null) {
            current.clear();
            maxed.clear();
        } else {
            current.set((long) state.level());
            maxed.set(state.maxed());
        }
        if (state != null && state.xp() >= 0) {
            xp.set(state.xp());
            percent.set(line.percentInLevel(state.xp()));
        } else {
            xp.clear();
            percent.clear();
        }
        if (state != null && state.toNext() >= 0) left.set(state.toNext());
        else left.clear();
        double rate = validTier(line) ? reward(quest) : 0;
        if (rate > 0) perBoss.set(rate);
        else perBoss.clear();
        if (state == null || state.toNext() < 0 || rate <= 0) {
            bosses.clear();
            eta.clear();
            return;
        }
        long count = SlayerLevels.bossesNeeded(state.toNext(), rate);
        bosses.set(count);
        long time = seconds(count);
        if (time >= 0) eta.set(time);
        else eta.clear();
        if (count > 0 && count <= settings.get(NEAR) && kept.warned.add(line.type + state.level())) {
            triggers.fire(Id.of("slayer.level_near"), Map.of("type", line.type, "level", (long) state.level(),
                    "bosses", count, "tier", (long) quest.number()));
            if (settings.get(ALERT)) {
                alerts.line(bossLabel(count) + " to " + line.word + " LVL " + (state.level() + 1), 4);
            }
        }
    }

    static String bossLabel(long count) {
        return count + (count == 1 ? " boss" : " bosses");
    }

    static String duration(long seconds) {
        return "~" + SkyblockCalendar.countdown(seconds < 60 ? seconds : (seconds + 59) / 60 * 60);
    }

    static void rows(List<Element> rows, ValueReader values) {
        if (values.get(SlayerTracker.BOSS).isEmpty() || !values.get(VISIBLE).orElse(true)) return;
        long level = values.get(CURRENT).orElse(-1L);
        if (level < 0) return;
        String label = "Slayer level " + level;
        if (values.get(MAXED).orElse(false)) {
            rows.add(Ui.row(label, "Max", Tone.SUCCESS));
            return;
        }
        values.get(LEFT).ifPresent(remaining -> {
            long count = values.get(BOSSES).orElse(-1L);
            boolean near = count > 0 && count <= values.get(WARNING).orElse(1L);
            Tone tone = near ? Tone.WARNING : Tone.NEUTRAL;
            rows.add(Ui.row("To slayer level " + (level + 1), SlayerTracker.shortNumber(remaining) + " XP", tone));
            values.get(PERCENT).ifPresent(p -> rows.add(Ui.meter(p.floatValue() / 100f, Tone.ACCENT)));
            String eta = (count < 0 ? "" : "~" + bossLabel(count))
                    + values.get(ETA).map(time -> (count < 0 ? "" : " · ") + duration(time)).orElse("");
            if (!eta.isEmpty()) rows.add(Ui.row("Level " + (level + 1) + " in", eta, tone));
        });
    }
}
