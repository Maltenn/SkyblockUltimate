package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.blaze_fire", islands = {"crimson_isle"})
public final class BlazeFire implements Feature {
    private static final double PILLAR_HEIGHT = 4.0;
    private static final double TAG_GAP = .3;

    public static final Setting<Boolean> TITLE = Setting.toggle("combat.blaze_fire.title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("combat.blaze_fire.sound", true);
    public static final Setting<Boolean> URGENT = Setting.toggle("combat.blaze_fire.urgent", true).onlyIf(SOUND);
    public static final Setting<Long> WARN_AT = Setting.wholeNumber("combat.blaze_fire.warn_at", 5, 2, 7);
    public static final Setting<Long> PACE_HITS = Setting.wholeNumber("combat.blaze_fire.pace_hits", 3, 1, 8);
    public static final Setting<Boolean> OTHERS = Setting.toggle("combat.blaze_fire.others", false);
    public static final Setting<Long> LINK_RANGE = Setting.wholeNumber("combat.blaze_fire.link_range", 16, 6, 32);
    public static final Setting<Boolean> MARKER = Setting.toggle("combat.blaze_fire.marker", true);
    public static final Setting<String> MARKER_COLOR = Setting.color("combat.blaze_fire.marker_color", "FFFFAA00").onlyIf(MARKER);
    public static final Setting<String> URGENT_COLOR = Setting.color("combat.blaze_fire.urgent_color", "FFFF3333").onlyIf(MARKER);
    public static final Setting<Boolean> WARN_PITS = Setting.toggle("combat.blaze_fire.pits", true);
    public static final Setting<String> PIT_PERCENTS = Setting.text("combat.blaze_fire.pit_percents", "33").onlyIf(WARN_PITS);
    public static final Setting<Long> PIT_LEAD = Setting.wholeNumber("combat.blaze_fire.pit_lead", 15, 5, 40).onlyIf(WARN_PITS);
    public static final Setting<String> PIT_BLOCKS = Setting.text("combat.blaze_fire.pit_blocks", "").onlyIf(WARN_PITS);

    public static final ValueKey<Double> PILLAR_SECONDS = ValueKey.of("slayer.fire_pillar_seconds", Double.class);
    public static final ValueKey<Long> PILLAR_HITS = ValueKey.of("slayer.fire_pillar_hits", Long.class);
    public static final ValueKey<Double> PILLAR_DISTANCE = ValueKey.of("slayer.fire_pillar_distance", Double.class);
    public static final ValueKey<Boolean> PILLAR_OWN = ValueKey.of("slayer.fire_pillar_own", Boolean.class);
    public static final ValueKey<Boolean> PILLAR_BEHIND = ValueKey.of("slayer.fire_pillar_behind", Boolean.class);
    public static final ValueKey<Long> PILLARS_BROKEN = ValueKey.of("slayer.fire_pillars_broken", Long.class);
    public static final ValueKey<Long> PILLARS_MISSED = ValueKey.of("slayer.fire_pillars_missed", Long.class);
    public static final ValueKey<Boolean> PITS = ValueKey.of("slayer.fire_pits", Boolean.class);
    public static final ValueKey<Double> PITS_SECONDS = ValueKey.of("slayer.fire_pits_seconds", Double.class);
    public static final ValueKey<Boolean> IN_PIT = ValueKey.of("slayer.fire_in_pit", Boolean.class);

    private static final Map<Values, Session> SESSIONS = new WeakHashMap<>();

    private static final class Session {
        String profile;
        long broken;
        long missed;
    }

    private static final class Notice {
        int lastSecond = Integer.MAX_VALUE;
        boolean urgent;
        boolean behind;
    }

    private ValuePublisher<Double> pillarSeconds;
    private ValuePublisher<Long> pillarHits;
    private ValuePublisher<Double> pillarDistance;
    private ValuePublisher<Boolean> pillarOwn;
    private ValuePublisher<Boolean> pillarBehind;
    private ValuePublisher<Long> pillarsBroken;
    private ValuePublisher<Long> pillarsMissed;
    private ValuePublisher<Boolean> pits;
    private ValuePublisher<Double> pitsSeconds;
    private ValuePublisher<Boolean> inPit;
    private Session session;
    private Mobs mobs;
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private Subscription watch;
    private PillarWatch pillars = new PillarWatch();
    private final Map<Integer, Notice> notices = new HashMap<>();
    private PitWatch pit;
    private Instant standing;
    private Instant nextWarning;
    private boolean entered;
    private Double lastSeconds;
    private Double lastLead;
    private int tier;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0xFFAA00, Tone.WARNING);
        pillarSeconds = context.own(values.publish(PILLAR_SECONDS));
        pillarHits = context.own(values.publish(PILLAR_HITS));
        pillarDistance = context.own(values.publish(PILLAR_DISTANCE));
        pillarOwn = context.own(values.publish(PILLAR_OWN));
        pillarBehind = context.own(values.publish(PILLAR_BEHIND));
        pillarsBroken = context.own(values.publish(PILLARS_BROKEN));
        pillarsMissed = context.own(values.publish(PILLARS_MISSED));
        pits = context.own(values.publish(PITS));
        pitsSeconds = context.own(values.publish(PITS_SECONDS));
        inPit = context.own(values.publish(IN_PIT));
        session = SESSIONS.computeIfAbsent(values, ignored -> new Session());
        context.own((Subscription) this::stopWatching);
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SlayerTracker.BOSS, ignored -> reset()));
        context.own(settings.onChange(PIT_BLOCKS, ignored -> configurePits()));
        context.own(settings.onChange(PIT_PERCENTS, ignored -> configurePits()));
        context.own(settings.onChange(WARN_PITS, ignored -> configurePits()));
        reset();
        context.on(MobsUpdated.class, EventPriority.LATE, ignored -> update(true));
        context.scheduler().every(2, () -> update(false));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.blaze_fire")
                .name("Fire pillars and pits").placement(new Placement(new Placement.Target.Vanilla(VanillaElement.TITLE),
                        Anchor.BOTTOM_CENTER, Anchor.TOP_CENTER, 0, 24, 1f))
                .show(Show.WHEN_ACTIVE).happening(v -> v.get(PILLAR_SECONDS).isPresent() || v.get(PITS).orElse(false))
                .activity(PILLAR_SECONDS, PILLAR_HITS, PITS).content(v -> content(v, settings.get(WARN_AT)))
                .preview(PILLAR_SECONDS, 4.2).preview(PILLAR_HITS, 5L).preview(PILLAR_OWN, true).build()));
    }

    private void reset() {
        values.get(SkyblockValues.PROFILE_ID).ifPresent(profile -> {
            if (!profile.equals(session.profile)) {
                session = new Session();
                session.profile = profile;
                SESSIONS.put(values, session);
            }
        });
        pillarsBroken.set(session.broken);
        pillarsMissed.set(session.missed);
        pillars = new PillarWatch();
        notices.clear();
        publish(null);
        draw(List.of());
        var quest = SlayerLevels.Tier.parse(values.get(SlayerTracker.BOSS).orElse(""));
        tier = quest != null && quest.line() == SlayerLevels.BLAZE ? quest.number() : 0;
        configurePits();
    }

    private void stopWatching() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void configurePits() {
        stopWatching();
        clearPits();
        pit = null;
        if (tier >= 3 && settings.get(WARN_PITS)) {
            pit = new PitWatch(settings.get(PIT_PERCENTS), settings.get(PIT_BLOCKS));
            if (!pit.ids().isEmpty()) watch = mobs.watchBlocks(pit.ids());
        }
    }

    private void update(boolean read) {
        boolean others = settings.get(OTHERS);
        if (tier < 2 && !others && pillars.empty()) return;
        if (!read && pillars.empty() && lastLead == null && drawn.isEmpty()) return;
        Instant now = clock.instant();
        pillars.range = settings.get(LINK_RANGE);
        pillars.pace = settings.get(PACE_HITS);
        var snapshot = read ? pillars.update(tier >= 2 || others ? mobs.nameTags() : List.of(),
                tier >= 2 ? mobs.ownBoss().map(Mob::position)
                : Optional.empty(), tier >= 2 ? mobs.player() : Optional.empty(), now) : pillars.tick(now);
        var draw = new ArrayList<Shape>();
        PillarWatch.Pillar focus = null;
        for (var p : snapshot.ended()) {
            notices.remove(p.id());
            if (p.own() || others) finish(p);
        }
        for (var p : snapshot.active()) {
            if (!p.own() && !others) continue;
            if (focus == null) focus = p;
            announce(p);
        }
        publish(focus);
        if (focus != null && focus.own() && settings.get(MARKER)) {
            Vec3 feet = focus.position().add(0, -TAG_GAP - PILLAR_HEIGHT, 0);
            var key = focus.urgent() ? URGENT_COLOR : MARKER_COLOR;
            int color = ColorCode.of(settings.get(key), key);
            draw.add(new Shape.Outline(Box.around(feet, 1, PILLAR_HEIGHT), color, false, false));
        }
        if (pit != null) updatePits(now, read, draw);
        draw(draw);
    }

    private void draw(List<Shape> next) {
        if (!drawn.equals(next)) {
            drawn = List.copyOf(next);
            shapes.set(drawn);
        }
    }

    private void publish(PillarWatch.Pillar p) {
        if (p == null) {
            lastSeconds = null;
            pillarSeconds.clear();
            pillarHits.clear();
            pillarDistance.clear();
            pillarOwn.clear();
            pillarBehind.clear();
            return;
        }
        if (lastSeconds == null || lastSeconds != p.seconds()) pillarSeconds.set(p.seconds());
        lastSeconds = p.seconds();
        pillarHits.set(p.hits());
        pillarOwn.set(p.own());
        pillarBehind.set(p.behind());
        mobs.player().ifPresentOrElse(pos -> pillarDistance.set(pos.distanceTo(p.position())), pillarDistance::clear);
    }

    private void alert(String text, Alerts.Sound sound) {
        if (settings.get(TITLE)) alerts.title(text, 1.0);
        if (settings.get(SOUND)) alerts.sound(sound);
    }

    private void announce(PillarWatch.Pillar p) {
        Notice notice = notices.computeIfAbsent(p.id(), ignored -> new Notice());
        boolean first = notice.lastSecond == Integer.MAX_VALUE;
        int second = (int) Math.ceil(p.seconds());
        boolean ping = second > 0 && second <= settings.get(WARN_AT) && second < notice.lastSecond;
        notice.lastSecond = second;
        String remaining = " · " + p.hits() + (p.hits() == 1 ? " hit" : " hits");
        if (first) {
            triggers.fire(Id.of("slayer.fire_pillar"), Map.of("seconds", p.seconds(), "hits", p.hits(),
                    "own", p.own(), "distance", mobs.player().map(p.position()::distanceTo).orElse(0.0)));
            alert("Fire pillar" + remaining, Alerts.Sound.WARNING);
        }
        boolean urgent = p.urgent() && !notice.urgent;
        if (urgent) {
            notice.urgent = true;
            triggers.fire(Id.of("slayer.fire_pillar_urgent"), Map.of("seconds", p.seconds(),
                    "hits", p.hits(), "reason", p.behind() ? "pace" : "time"));
        }
        if (!first && ping) alert((p.behind() ? "Hit faster" : second + "s") + remaining, Alerts.Sound.PING);
        if (urgent && settings.get(URGENT) && settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        if (p.behind() && !notice.behind && settings.get(TITLE) && (first || !ping)) {
            alerts.title("Hit faster" + remaining, 1);
        }
        notice.behind = p.behind();
    }

    private void finish(PillarWatch.Pillar p) {
        if (p.broken()) {
            if (p.own()) pillarsBroken.set(++session.broken);
            triggers.fire(Id.of("slayer.fire_pillar_broken"), Map.of("seconds_left", p.seconds()));
            if (settings.get(TITLE)) alerts.line("Pillar broken", 2);
        } else {
            if (p.own()) pillarsMissed.set(++session.missed);
            triggers.fire(Id.of("slayer.fire_pillar_missed"), Map.of("hits_left", p.hits()));
        }
    }

    private void clearPits() {
        pits.clear();
        pitsSeconds.clear();
        inPit.clear();
        lastLead = null;
        standing = nextWarning = null;
        entered = false;
    }

    private void updatePits(Instant now, boolean read, List<Shape> draw) {
        if (read) {
            pit.lead = settings.get(PIT_LEAD);
            var boss = mobs.ownBoss();
            var crossed = pit.onHealth(boss.map(Mob::health).orElse(OptionalLong.empty()).orElse(-1),
                    boss.map(Mob::maxHealth).orElse(OptionalLong.empty()).orElse(0), tier, now);
            for (int percent : crossed) {
                triggers.fire(Id.of("slayer.fire_pits"), Map.of("source", "health", "percent", (long) percent));
            }
            boolean added = watch != null && pit.onBlocks(mobs.blocksAvailable() ? mobs.blocks() : List.of(),
                    mobs.player(), now);
            if (added) triggers.fire(Id.of("slayer.fire_pits"), Map.of("source", "blocks"));
            if (added || !crossed.isEmpty()) {
                standing = nextWarning = null;
                entered = false;
                alert("Fire pits · move", Alerts.Sound.WARNING);
            }
        }
        var state = pit.state(now);
        if (!state.active()) {
            if (lastLead != null) clearPits();
            return;
        }
        pits.set(true);
        if (lastLead == null || lastLead != state.seconds()) pitsSeconds.set(state.seconds());
        lastLead = state.seconds();
        inPit.set(state.inPit());
        if (state.inPit() && !entered) {
            triggers.fire(Id.of("slayer.fire_in_pit"), Map.of());
            entered = true;
        }
        if (!state.inPit() || !state.burning()) standing = null;
        else {
            if (standing == null) standing = now;
            if (now.isAfter(standing.plusMillis(500)) && (nextWarning == null || !now.isBefore(nextWarning))) {
                alert("Out of the fire", Alerts.Sound.WARNING);
                nextWarning = now.plusSeconds(1);
            }
        }
        if (settings.get(MARKER)) {
            for (var block : state.blocks()) {
                draw.add(new Shape.Outline(new Box(block, block.add(1, 1, 1)), 0xFFFF3333, false, false));
            }
        }
    }

    static Element content(ValueReader v, long warnAt) {
        if (v.get(PILLAR_SECONDS).isEmpty() && v.get(PITS).orElse(false)) {
            return Ui.card(Ui.header("Fire pits", Ui.value(v.get(PITS_SECONDS).orElse(0.0) + "s left", Tone.DANGER)),
                    List.of(Ui.hint(v.get(IN_PIT).orElse(false) ? "You are in the fire" : "Move")));
        }
        // No pillar: no card. A made-up one would look like an alarm and hold the card on screen.
        if (v.get(PILLAR_SECONDS).isEmpty()) return Element.EMPTY;
        double left = v.get(PILLAR_SECONDS).orElseThrow();
        boolean behind = v.get(PILLAR_BEHIND).orElse(false);
        Tone tone = behind || left <= 2 ? Tone.DANGER : left <= warnAt ? Tone.WARNING : Tone.NEUTRAL;
        var rows = new ArrayList<Element>();
        rows.add(HealthLabel.meter(left / 7, tone));
        rows.add(Ui.row("Hits to break", Long.toString(v.get(PILLAR_HITS).orElse(5L)), tone));
        if (behind) rows.add(Ui.hint("Hit faster"));
        if (!v.get(PILLAR_OWN).orElse(true)) rows.add(Ui.hint("Another player's pillar"));
        return Ui.card(Ui.header("Fire pillar", Ui.value(left + "s left", tone)), rows);
    }
}
