package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Raid panel, raid alerts, Superprotectron outlines and your own Golden or Diamond Goblin with a despawn countdown. */
@RegisterFeature(id = "mining.goblins", islands = {MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS,
        MiningTab.MINESHAFT})
public final class Goblins implements Feature {
    private static final String ID = "mining.goblins";
    public static final Setting<Boolean> ALERTS = Setting.toggle(ID + ".alerts", true);
    public static final Setting<Boolean> SUMMARY = Setting.toggle(ID + ".summary", false);
    public static final Setting<Long> GOAL_KILLS = Setting.wholeNumber(ID + ".goal_kills", 25, 0, 500);
    public static final Setting<Long> ENDING_SECONDS = Setting.wholeNumber(ID + ".ending_seconds", 30, 0, 120);
    public static final Setting<Boolean> SUPERPROTECTRON = Setting.toggle(ID + ".superprotectron", true);
    public static final Setting<String> SUPERPROTECTRON_COLOR = Setting.text(ID + ".superprotectron_color", "FFFFD54F");
    public static final Setting<Boolean> OWN_GOBLIN = Setting.toggle(ID + ".own_goblin", true);
    public static final Setting<String> GOBLIN_COLOR = Setting.text(ID + ".goblin_color", "FF4CAF50");
    public static final Setting<String> DIAMOND_COLOR = Setting.text(ID + ".diamond_color", "FF4DD0E1");
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".line", false);
    public static final Setting<Long> DESPAWN_SECONDS = Setting.wholeNumber(ID + ".despawn_seconds", 30, 10, 120);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);

    public static final ValueKey<Boolean> RAID_ACTIVE = ValueKey.of("mining.raid_active", Boolean.class);
    public static final ValueKey<Boolean> RAID_SHOW = ValueKey.of("mining.raid_show", Boolean.class);
    public static final ValueKey<String> RAID_ZONE = ValueKey.of("mining.raid_zone", String.class);
    public static final ValueKey<Boolean> RAID_IN_ZONE = ValueKey.of("mining.raid_in_zone", Boolean.class);
    public static final ValueKey<Long> RAID_LEFT_SECONDS = ValueKey.of("mining.raid_left_seconds", Long.class);
    public static final ValueKey<Long> RAID_REMAINING = ValueKey.of("mining.raid_remaining", Long.class);
    public static final ValueKey<Double> RAID_PROGRESS = ValueKey.of("mining.raid_progress", Double.class);
    public static final ValueKey<Long> RAID_KILLS = ValueKey.of("mining.raid_kills", Long.class);
    public static final ValueKey<Double> RAID_KILLS_PER_MINUTE = ValueKey.of("mining.raid_kills_per_minute", Double.class);
    public static final ValueKey<Long> RAID_GOAL_LEFT = ValueKey.of("mining.raid_goal_left", Long.class);
    public static final ValueKey<Long> RAID_SUPERPROTECTRONS = ValueKey.of("mining.raid_superprotectrons", Long.class);
    public static final ValueKey<Long> RAIDS_SESSION = ValueKey.of("mining.raids_session", Long.class);
    public static final ValueKey<Long> RAID_LAST_KILLS = ValueKey.of("mining.raid_last_kills", Long.class);
    public static final ValueKey<String> GOBLIN_OWN = ValueKey.of("mining.goblin_own", String.class);
    public static final ValueKey<Long> GOBLIN_OWN_SECONDS = ValueKey.of("mining.goblin_own_seconds", Long.class);
    public static final ValueKey<Long> GOBLIN_OWN_DISTANCE = ValueKey.of("mining.goblin_own_distance", Long.class);
    public static final ValueKey<Boolean> GOBLIN_OWN_SHOW = ValueKey.of("mining.goblin_own_show", Boolean.class);

    private ValuePublisher<Boolean> raidActive;
    private ValuePublisher<Boolean> raidShow;
    private ValuePublisher<String> raidZone;
    private ValuePublisher<Boolean> raidInZone;
    private ValuePublisher<Long> raidLeftSeconds;
    private ValuePublisher<Long> raidRemaining;
    private ValuePublisher<Double> raidProgress;
    private ValuePublisher<Long> raidKills;
    private ValuePublisher<Double> raidKillsPerMinute;
    private ValuePublisher<Long> raidGoalLeft;
    private ValuePublisher<Long> raidSuperprotectrons;
    private ValuePublisher<Long> raidsSession;
    private ValuePublisher<Long> raidLastKills;
    private ValuePublisher<String> goblinOwn;
    private ValuePublisher<Long> goblinOwnSeconds;
    private ValuePublisher<Long> goblinOwnDistance;
    private ValuePublisher<Boolean> goblinOwnShow;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private InstantSource clock;
    private Alerts alerts;
    private PlayerPosition position;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private Subscription need;
    private static final Told TOLD = new Told(Duration.ofMinutes(10));
    private Told.News news;
    private RaidState raid;
    private OwnGoblin own;
    private List<Mob> nearby = List.of();
    private final TextMemo<Boolean> protectrons = new TextMemo<>(
            name -> GoblinPatterns.SUPERPROTECTRON.compiled().matcher(name).matches());
    private static final Kept<long[]> COMPLETED = new Kept<>(() -> new long[1]);
    private long[] completed;
    private String server;

    @Override
    public void activate(FeatureContext context) {
        news = TOLD.open(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        position = context.service(PlayerPosition.class);
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::release);
        raidActive = context.own(values.publish(RAID_ACTIVE));
        raidShow = context.own(values.publish(RAID_SHOW));
        raidZone = context.own(values.publish(RAID_ZONE));
        raidInZone = context.own(values.publish(RAID_IN_ZONE));
        raidLeftSeconds = context.own(values.publish(RAID_LEFT_SECONDS));
        raidRemaining = context.own(values.publish(RAID_REMAINING));
        raidProgress = context.own(values.publish(RAID_PROGRESS));
        raidKills = context.own(values.publish(RAID_KILLS));
        raidKillsPerMinute = context.own(values.publish(RAID_KILLS_PER_MINUTE));
        raidGoalLeft = context.own(values.publish(RAID_GOAL_LEFT));
        raidSuperprotectrons = context.own(values.publish(RAID_SUPERPROTECTRONS));
        raidsSession = context.own(values.publish(RAIDS_SESSION));
        raidLastKills = context.own(values.publish(RAID_LAST_KILLS));
        goblinOwn = context.own(values.publish(GOBLIN_OWN));
        goblinOwnSeconds = context.own(values.publish(GOBLIN_OWN_SECONDS));
        goblinOwnDistance = context.own(values.publish(GOBLIN_OWN_DISTANCE));
        goblinOwnShow = context.own(values.publish(GOBLIN_OWN_SHOW));
        completed = COMPLETED.open(context);
        raidsSession.set(completed[0]);
        reset();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            completed = COMPLETED.of(values);
            raidsSession.set(completed[0]);
        }));
        server = values.get(SkyblockValues.SERVER).orElse(null);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            server = null;
            reset();
        }));
        context.own(values.observe(SkyblockValues.SERVER, value -> value.ifPresent(next -> {
            if (server != null && !server.equals(next)) reset();
            server = next;
        })));
        context.own(values.observe(SkyblockValues.AREA, ignored -> {
            if (raid.active()) publishRaid();
        }));
        context.own(values.observe(MiningEvents.EVENT, event -> {
            if (mines()) update(raid.event(event.orElse(""), now()));
        }));
        for (var setting : List.of(HUD, GOAL_KILLS, ENDING_SECONDS, SUPERPROTECTRON, SUPERPROTECTRON_COLOR,
                OWN_GOBLIN, GOBLIN_COLOR, DIAMOND_COLOR, LINE, DESPAWN_SECONDS)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), MiningEvents.STARTED, match -> {
            if (mines() && "GOBLIN RAID".equals(match.group("event"))) update(raid.chatStarted(now()));
        }));
        context.own(chat.on(context.featureId(), MiningEvents.ENDED, match -> {
            if (mines() && "GOBLIN RAID".equals(match.group("event"))) update(raid.chatEnded(now()));
        }));
        context.own(chat.on(context.featureId(), MiningEvents.GOLDEN_GOBLIN, match -> {
            if (settings.get(OWN_GOBLIN)) {
                own.spawned(match.group("kind"), now());
                refresh();
            }
        }));
        var game = context.service(SkyblockState.class);
        context.on(SidebarChanged.class, event -> {
            if (!mines()) return;
            var edges = raid.sidebar(event.sidebar().lines(), now());
            if (raid.active()) update(edges);
        });
        context.on(TabWidgetChanged.class, event -> {
            if (mines() && ("Mining Event".equals(event.name()) || "Ends in".equals(event.name()) || "Event".equals(event.name()))) {
                update(raid.tab(game.tabList(), now()));
            }
        });
        context.on(MobsUpdated.class, event -> {
            if (settings.get(OWN_GOBLIN)) {
                if (own.watching()) {
                    Vec3 player = position.feet().orElse(null);
                    boolean picked = own.read(event.mobs(), player, now()).isPresent();
                    outcome(player, picked);
                } else {
                    own.remember(event.mobs());
                }
            }
            if (need != null) {
                nearby = event.mobs();
                refresh();
            }
        });
        context.scheduler().every(20, () -> {
            if (own.watching()) {
                Vec3 player = position.feet().orElse(null);
                outcome(player, own.timeout(player, now()).isPresent());
            }
            if (need != null || raid.active()) update(raid.tick(now()));
        });
        if (mines()) {
            update(raid.event(values.get(MiningEvents.EVENT).orElse(""), now()));
            update(raid.tab(game.tabList(), now()));
            update(raid.sidebar(game.sidebar().lines(), now()));
        }
    }

    private long now() { return clock.instant().toEpochMilli(); }

    private boolean mines() {
        return values.get(SkyblockValues.ISLAND).filter(MiningTab.DWARVEN_MINES::equals).isPresent();
    }

    private void reset() {
        raid = new RaidState();
        own = new OwnGoblin();
        nearby = List.of();
        protectrons.clear();
        configure();
    }

    private void configure() {
        if (!settings.get(OWN_GOBLIN)) own = new OwnGoblin();
        own.lifetime(settings.get(DESPAWN_SECONDS));
        raid.configure(settings.get(GOAL_KILLS), settings.get(ENDING_SECONDS));
        update(raid.tick(now()));
    }

    private void update(Set<RaidState.Edge> edges) {
        publishRaid();
        refresh();
        for (var edge : edges) {
            long kills = Math.max(0, raid.kills());
            long goal = settings.get(GOAL_KILLS);
            String raidNews = values.get(SkyblockValues.SERVER).orElse("") + " ";
            if (edge != RaidState.Edge.ENDED && news.again(raidNews + edge)) continue;
            switch (edge) {
                case STARTED -> {
                    String zone = raid.zone().isEmpty() ? "" : " · " + raid.zone();
                    String time = raid.midRaid() && raid.secondsLeft().isPresent()
                            ? " · " + duration(raid.secondsLeft().getAsLong()) + " left" : "";
                    if (settings.get(ALERTS)) alerts.line("Goblin Raid" + zone + time, 3);
                    state("started", kills);
                }
                case GOAL -> {
                    title("Raid bonus reached · " + kills + " kills", Alerts.Sound.BELL);
                    triggers.fire(Id.of("mining.raid_goal"), Map.of("kills", kills));
                }
                case ENDING -> {
                    long seconds = raid.secondsLeft().orElseThrow();
                    title("Raid ends in " + seconds + "s · " + (goal - kills) + (goal - kills == 1 ? " kill to bonus" : " kills to bonus"), Alerts.Sound.WARNING);
                    triggers.fire(Id.of("mining.raid_ending"), Map.of("seconds", seconds, "kills", kills));
                }
                case ENDED -> {
                    raidsSession.set(++completed[0]);
                    if (raid.kills() >= 0) {
                        raidLastKills.set(kills);
                        if (settings.get(SUMMARY)) alerts.chat("Goblin Raid over · " + kills + (kills == 1 ? " kill · " : " kills · ")
                                + Math.round(raid.perMinute()) + "/min" + (goal > 0 && kills >= goal ? " · bonus ✓" : ""));
                    } else raidLastKills.clear();
                    state("ended", kills);
                }
            }
        }
    }

    static String duration(long seconds) {
        return seconds >= 60 && seconds % 60 == 0 ? seconds / 60 + "m" : MiningTab.duration(seconds);
    }

    private void state(String state, long kills) {
        triggers.fire(Id.of("mining.raid"), Map.of("state", state, "zone", raid.zone(), "kills", kills));
    }

    private void title(String text, Alerts.Sound sound) {
        if (settings.get(ALERTS)) {
            alerts.notice("minecraft:gold_nugget", text, 2.5);
            alerts.sound(sound);
        }
    }

    private void publishRaid() {
        if (!raid.active()) {
            raidActive.clear();
            raidShow.clear();
            raidZone.clear();
            raidInZone.clear();
            raidLeftSeconds.clear();
            raidRemaining.clear();
            raidProgress.clear();
            raidKills.clear();
            raidKillsPerMinute.clear();
            raidGoalLeft.clear();
            raidSuperprotectrons.clear();
            return;
        }
        raidActive.set(true);
        if (!raid.zone().isEmpty()) {
            raidZone.set(raid.zone());
            values.get(SkyblockValues.AREA).filter(area -> !area.isBlank()).ifPresentOrElse(
                    area -> raidInZone.set(raid.zone().equalsIgnoreCase(area.strip())), raidInZone::clear);
        }
        raid.secondsLeft().ifPresentOrElse(raidLeftSeconds::set, raidLeftSeconds::clear);
        if (raid.remaining() >= 0) raidRemaining.set(raid.remaining());
        if (raid.highestRemaining() > 0) raidProgress.set(raid.progress());
        if (raid.kills() >= 0) {
            raidKills.set(raid.kills());
            raidKillsPerMinute.set(raid.perMinute());
            long goal = settings.get(GOAL_KILLS);
            if (goal > 0) raidGoalLeft.set(Math.max(0, goal - raid.kills()));
            else raidGoalLeft.clear();
        }
        raidShow.set(settings.get(HUD));
    }

    private void outcome(Vec3 player, boolean picked) {
        if (picked) triggers.fire(Id.of("mining.goblin_own"), Map.of("kind", own.kind(),
                "distance", player == null ? -1L : Math.round(player.distanceTo(own.picked().position()))));
        String reason = own.gone(player, now());
        if (!reason.isEmpty()) {
            triggers.fire(Id.of("mining.goblin_own_gone"), Map.of("kind", own.kind(), "reason", reason));
            own.clear();
        }
    }

    private void release() {
        if (need != null) {
            need.close();
            need = null;
        }
        nearby = List.of();
    }

    private void refresh() {
        boolean highlight = raid.active() && settings.get(SUPERPROTECTRON);
        if (highlight || own.watching()) {
            if (need == null) need = mobs.need();
        } else release();
        List<Shape> next = new ArrayList<>();
        long count = 0;
        if (highlight) {
            int color = argb(settings.get(SUPERPROTECTRON_COLOR), SUPERPROTECTRON_COLOR.defaultValue());
            protectrons.begin(GoblinPatterns.SUPERPROTECTRON.compiled());
            for (Mob mob : nearby) {
                if (mob.box().isEmpty() || !protectrons.get(mob.name())) continue;
                count++;
                if (count <= 20) mark(next, mob, color, count <= 5 ? "Superprotectron · 10 kills" : "");
            }
        }
        if (raid.active()) raidSuperprotectrons.set(count);
        Mob mob = own.picked();
        if (mob == null) {
            goblinOwn.clear();
            goblinOwnShow.clear();
            goblinOwnSeconds.clear();
            goblinOwnDistance.clear();
        } else {
            long seconds = own.secondsLeft(now());
            goblinOwn.set(mob.name());
            goblinOwnSeconds.set(seconds);
            goblinOwnShow.set(settings.get(HUD));
            var setting = "Diamond".equals(own.kind()) ? DIAMOND_COLOR : GOBLIN_COLOR;
            int color = argb(settings.get(setting), setting.defaultValue());
            mark(next, mob, color, mob.name() + " · " + seconds + "s");
            position.feet().ifPresentOrElse(feet -> {
                goblinOwnDistance.set(Math.round(feet.distanceTo(mob.position())));
                if (settings.get(LINE)) next.add(new Shape.Line(feet.add(0, 1.62, 0), mob.position(), color, false));
            }, goblinOwnDistance::clear);
        }
        shapes.set(next);
    }

    private static void mark(List<Shape> next, Mob mob, int color, String label) {
        mob.box().ifPresent(box -> next.add(new Shape.Outline(box, color, false, false)));
        if (!label.isEmpty()) {
            double height = mob.box().map(box -> box.max().y() - mob.position().y()).orElse(2.0);
            next.add(new Shape.Label(mob.position().add(0, height + 0.3, 0), label, color, false, false));
        }
    }

    static int argb(String text, String fallback) {
        String hex = text.strip();
        if (hex.startsWith("#")) hex = hex.substring(1);
        try {
            if (hex.length() == 6) return 0xFF000000 | HexFormat.fromHexDigits(hex);
            if (hex.length() == 8) return HexFormat.fromHexDigits(hex);
        } catch (IllegalArgumentException ignored) {
            // Invalid user colour.
        }
        return HexFormat.fromHexDigits(fallback);
    }
}
