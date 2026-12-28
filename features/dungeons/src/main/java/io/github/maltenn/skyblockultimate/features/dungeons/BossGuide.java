package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

/** What to do in the boss fight, phase by phase, and when the ultimate fits. The words go on the Next card. */
@RegisterFeature(id = "dungeons.boss_guide", islands = {"dungeon"})
public final class BossGuide implements Feature {
    private static final String ID = "dungeons.boss_guide";
    public static final Setting<Boolean> PHASES = Setting.toggle(ID + ".phases", true);
    public static final Setting<Boolean> COUNTDOWN = Setting.toggle(ID + ".countdown", true);
    public static final Setting<Boolean> CLASS_JOBS = Setting.toggle(ID + ".class_jobs", true);
    public static final Setting<Boolean> ULTIMATE = Setting.toggle(ID + ".ultimate", true);

    static final ValueKey<String> ABILITY = ValueKey.of("dungeons.class_hint", String.class);
    private static final ValueKey<Long> WINDOW = ValueKey.of("dungeon.guardians_window_tenths", Long.class);
    private static final ValueKey<Boolean> READY = ValueKey.of("dungeon.guardians_ready", Boolean.class);
    private static final ValueKey<String> LOWEST = ValueKey.of("dungeon.guardians_lowest", String.class);
    private static final ValueKey<String> HIGHEST = ValueKey.of("dungeon.guardians_highest", String.class);
    private static final ValueKey<Double> SPREAD = ValueKey.of("dungeon.guardians_spread", Double.class);
    private static final ValueKey<Long> KNOWN = ValueKey.of("dungeon.guardians_known", Long.class);
    private static final ValueKey<Long> ALIVE = ValueKey.of("dungeon.guardians_alive", Long.class);
    /** Source: SkyHanni QuiverApi.kt (fakebows). */
    private static final String BOW = "BOSS_SPIRIT_BOW";

    /** The fight in progress. It waits out a disconnect. */
    private static final class Fight {
        private BossPhase phase;
        private boolean boss;
        private long from;
        private final ClassHint hint = new ClassHint();
    }

    private static final KeptRun<Fight> RUN = new KeptRun<>();
    private final RunClock run = new RunClock();
    private Fight fight = new Fight();
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private ValuePublisher<BossStep> step;
    private ValuePublisher<String> ability;
    private BossStep shown;
    private String hinted;

    @Override public void activate(FeatureContext context) {
        TeamReading.READING.join(context);
        BearReading.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        RUN.open(context);
        step = context.own(values.publish(BossStep.KEY));
        ability = context.own(values.publish(ABILITY));
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(chat.on(id, SplitCues.START, ignored -> reset()));
        context.own(chat.on(id, SplitCues.ENTRY, m -> {
            fight.boss = true;
            begin(switch (m.group("boss")) {
                case "Bonzo" -> BossPhase.BONZO;
                case "The Professor" -> BossPhase.GUARDIANS;
                case "Thorn" -> BossPhase.THORN;
                case "Sadan" -> BossPhase.TERRACOTTAS;
                default -> null;
            });
        }));
        for (var cue : List.of(Map.entry(SplitCues.BONZO.cue(), BossPhase.BONZO_AGAIN),
                Map.entry(BossGuidePatterns.SCARF_RISE, BossPhase.SCARF_UNDEAD),
                Map.entry(BossGuidePatterns.SCARF_JOINS, BossPhase.SCARF),
                Map.entry(SplitCues.GUARDIANS.cue(), BossPhase.PROFESSOR),
                Map.entry(SplitCues.PROFESSOR.cue(), BossPhase.PROFESSOR_LAST),
                Map.entry(SplitCues.TERRACOTTAS.cue(), BossPhase.GIANTS),
                Map.entry(SplitCues.GIANTS.cue(), BossPhase.SADAN),
                Map.entry(SplitCues.TERMS.cue(), BossPhase.GOLDOR),
                Map.entry(SplitCues.GOLDOR.cue(), BossPhase.NECRON_TALKS),
                Map.entry(TickPatterns.NECRON_DROP, BossPhase.NECRON))) {
            context.own(chat.on(id, cue.getKey(), ignored -> begin(cue.getValue())));
        }
        for (var over : List.of(BossGuidePatterns.OVER, SplitCues.NECRON.cue())) context.own(chat.on(id, over, ignored -> begin(null)));
        context.own(chat.on(id, SplitCues.END, ignored -> reset()));
        // A lost run ends with its score alone.
        context.own(chat.on(id, DungeonStats.TEAM_SCORE, ignored -> reset()));
        for (var line : List.of(BossGuidePatterns.ULTIMATE_READY, BossGuidePatterns.WISH_READY)) {
            context.own(chat.on(id, line, m -> fight.hint.ready(m.group("ability"))));
        }
        context.on(ProfileChanged.class, e -> {
            // The first profile line after a rejoin is not a switch.
            if (e.previous().isPresent()) reset();
        });
        context.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        sidebar(context.service(SkyblockState.class).sidebar());
        context.scheduler().every(4, this::update);
    }

    private void sidebar(Sidebar sidebar) {
        boolean known = run.floor() != null;
        if (run.update(DungeonText.lines(sidebar)) && known) reset();
        fight = RUN.sync(values, run, clock.millis(), fight);
    }

    private void begin(BossPhase phase) {
        if (phase != null) fight.boss = true;
        fight.phase = phase;
        fight.from = clock.millis();
        update();
    }

    /** Empties the fight that a rejoin would find, too. */
    private void reset() {
        fight.boss = false;
        fight.phase = null;
        fight.hint.ready(null);
        update();
    }

    private void update() {
        var me = values.get(MapMarks.ROSTER).stream().flatMap(r -> r.mates().stream()).filter(TeamBook.Mate::self).findFirst().orElse(null);
        var cls = me == null ? null : me.cls().orElse(null);
        long now = clock.millis();
        long left = fight.phase == null ? 0 : fight.phase.delay - (now - fight.from);
        var job = settings.get(CLASS_JOBS) ? cls : null;
        show(fight.phase == null || !settings.get(PHASES) ? null : left > 0 && !fight.phase.who.isEmpty() ? countdown(left, job)
                : fight.phase.step(master(), job, revive(), facts()));
        if (!fight.hint.waiting() && hinted == null) return;
        boolean alive = me != null && me.state() != TeamBook.State.DEAD;
        boolean livid = values.get(LividFinder.LIVID_COLOR).isPresent() && values.get(LividFinder.HIT_IN).isEmpty()
                && !values.get(LividFinder.STATE).orElse("").equals("done");
        boolean burst = left <= 0 && (livid || fight.phase != null && (fight.phase.burst || fight.phase == BossPhase.TERRACOTTAS && cls == DungeonClass.MAGE));
        hint(!alive || !settings.get(ULTIMATE) ? null : fight.hint.next(cls, fight.boss, burst,
                values.get(Teammates.LOW).orElse(0L) - (me.state() == TeamBook.State.LOW ? 1 : 0),
                values.get(Teammates.LOWEST_PERCENT).orElse(100L), now));
    }

    private String floor() { return run.floor() != null ? run.floor() : values.get(DungeonRun.FLOOR).orElse(""); }

    private boolean master() { return floor().startsWith("M"); }

    private long revive() { return Math.round(settings.get(master() ? Guardians.MASTER : Guardians.WINDOW)); }

    /** The times are those of the long talks. Since patch 0.27.2 a party that has cleared the floor waits less. */
    private BossStep countdown(long left, DungeonClass job) {
        return !settings.get(COUNTDOWN) ? null
                : new BossStep(fight.phase.who + " within " + (left + 999) / 1000 + "s", fight.phase.waiting(job));
    }

    private BossPhase.Facts facts() {
        var guardians = fight.phase != BossPhase.GUARDIANS ? null : new BossPhase.Guardians(values.get(WINDOW).orElse(null),
                values.get(READY).orElse(false), values.get(LOWEST).orElse(null), values.get(HIGHEST).orElse(null),
                values.get(KNOWN).orElse(null), values.get(ALIVE).orElse(null), apart());
        var bear = fight.phase != BossPhase.THORN ? null : new BossPhase.Bear(values.get(SpiritBear.STATE).orElse(""),
                values.get(SpiritBear.REST).orElse(null),
                values.get(SkyblockValues.HELD_ITEM).map(SkyblockItem::id).orElse("").equals(BOW));
        return new BossPhase.Facts(guardians, bear);
    }

    /** One guardian is about to fall while another is far from it, as on the Guardians card. */
    private boolean apart() {
        double low = values.get(LOWEST).flatMap(kind -> values.get(ValueKey.of("dungeon.guardian_" + kind + "_percent", Double.class))).orElse(100.0);
        return low <= settings.get(Guardians.READY_PERCENT) && values.get(SPREAD).orElse(0.0) > settings.get(Guardians.AHEAD_GAP);
    }

    private void show(BossStep next) {
        if (Objects.equals(next, shown)) return;
        shown = next;
        if (next == null) step.clear();
        else step.set(next);
    }

    private void hint(String next) {
        if (Objects.equals(next, hinted)) return;
        hinted = next;
        if (next == null) ability.clear();
        else ability.set(next);
    }
}
