package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Leads through the day's faction quests. It begins with a sign from the player: they looked at the Town Board, which
 * leads from one open quest to the next and back to the board in the end, or a quest got ready without that, which leads
 * to the board alone. The way is gone once the player is there, and rests when they do not come nearer for two minutes.
 */
final class QuestLead {
    private static final int COLOR = 0xFFE8B84A;
    /** Quieter than the guided place: no beam, no line, half as strong. */
    static final int OTHER_COLOR = 0x90E8B84A;
    private static final int OTHERS = 3;
    private static final int SAMPLE_TICKS = 10;
    /** Samples without coming nearer until the lead goes away. */
    private static final int PATIENCE = 240;
    /** Samples to wait for walking distances before the nearest place as the crow flies has to do. */
    private static final int WAIT = 8;
    /** Blocks nearer than ever that count as following. */
    private static final double NEARER = 8;
    /** Blocks beyond a place where its quest is still being done. */
    private static final double ROAM = 40;
    /** Places of one quest whose walking distance is compared. */
    private static final int COMPARED = 4;
    /** A plan older than this is not taken up again: the player came for something else. */
    private static final Duration KEPT = Duration.ofHours(1);
    private static final String BOARD = "Town Board";

    private enum Aim { NONE, BOARD, PLAN }

    /** What outlives a warp, to Kuudra and back for example. */
    private static final class Plan {
        private boolean on;
        private Instant seen = Instant.EPOCH;
        private String profile = "", picked = "";
        private final Set<String> skipped = new HashSet<>();
    }

    private static final AcrossWarps<Plan> PLANS = new AcrossWarps<>(Plan::new);

    private final Values values;
    private final Scheduler scheduler;
    private final PlayerPosition player;
    private final Settings settings;
    private final InstantSource clock;
    /** Whether a quest cannot be done right now. */
    private final Predicate<FactionQuest> later;
    private final Runnable changed;
    private final WorldShapes.Handle mark, others;
    private final WayLine line;
    private final WalkedPaths.Trail trail;
    /** To the board for a reward that is ready, and through the quests of the board the player read. */
    private final GuideLines.Line ready, begun;
    private final WalkedPaths.Walks walks;
    private final WalkedPaths.Round round;
    private FactionQuestBook book;
    private Subscription timer;
    private Aim aim = Aim.NONE;
    /** The quest that is led to, or the board. Its place is null where nobody knows one. */
    private String goal;
    private QuestPlace target, marked;
    /** The player is where the quest is done. */
    private boolean there;
    private Map<String, List<QuestPlace>> asked = Map.of();
    private List<QuestPlace> compared = List.of(), near = List.of();
    private int waited;
    /** What the quiet names were chosen from, so that they do not change with every step. */
    private List<String> named = List.of();
    private Route way = Route.NONE;
    private double length, least;
    private boolean walked;
    private int idle;

    QuestLead(FeatureContext context, Predicate<FactionQuest> later, Runnable changed) {
        this.later = later;
        this.changed = changed;
        values = context.service(Values.class);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        mark = context.own(context.service(WorldShapes.class).add(List.of()));
        mark.category(MarkerLook.HELPERS);
        others = context.own(context.service(WorldShapes.class).add(List.of()));
        others.category(MarkerLook.HELPERS);
        context.own(settings.onChange(CrimsonQuests.OTHERS, ignored -> update()));
        line = new WayLine(context);
        var paths = context.service(WalkedPaths.class);
        trail = paths.trail();
        walks = paths.walks();
        round = paths.round();
        // Their own guides take over at once.
        context.own(values.observe(Rescue.ACTIVE, ignored -> update()));
        context.own(values.observe(Matriarch.IN_BELLY, ignored -> update()));
        var lines = context.service(GuideLines.class);
        ready = context.own(lines.join(context.featureId(), GuideLines.Rank.TIMED, this::update));
        begun = context.own(lines.join(context.featureId(), GuideLines.Rank.STARTED, this::update));
        context.own(this::cancel);
    }

    /** A quest got ready while the player is on the Isle, or just before they came back. */
    void ready(FactionQuestBook book) {
        if (aim == Aim.PLAN) update();
        else begin(Aim.BOARD, book);
    }

    /** The player reads the board, so what is left to do is next. */
    void board(FactionQuestBook book) {
        if (aim == Aim.PLAN) {
            idle = 0;
            update();
            return;
        }
        var plan = plan();
        plan.on = true;
        plan.picked = "";
        plan.skipped.clear();
        begin(Aim.PLAN, book);
    }

    /** Goes on after a warp. False when there was nothing to go on with. */
    boolean resume(FactionQuestBook book) {
        var plan = plan();
        if (!plan.on || clock.instant().isAfter(plan.seen.plus(KEPT))) return false;
        begin(Aim.PLAN, book);
        return true;
    }

    /** This quest is next, whatever the order says. */
    void pick(FactionQuestBook book, String quest) {
        var plan = plan();
        plan.on = true;
        plan.picked = quest;
        plan.skipped.remove(quest);
        aim(null, null);
        begin(Aim.PLAN, book);
    }

    /** Another quest before the one that is led to. */
    void skip(FactionQuestBook book) {
        var plan = plan();
        plan.on = true;
        plan.picked = "";
        if (aim == Aim.PLAN && goal != null) plan.skipped.add(goal);
        aim(null, null);
        begin(Aim.PLAN, book);
    }

    /** Ended for good, not only by a warp. */
    void stop() {
        plan().on = false;
        end();
    }

    boolean leading() { return aim != Aim.NONE; }

    boolean planning() { return aim == Aim.PLAN; }

    boolean there() { return there; }

    /** The quest that is led to, or null for the board and while none is chosen. */
    FactionQuest quest() {
        return aim != Aim.PLAN || goal == null ? null : book.quests.get(goal);
    }

    private Plan plan() {
        var plan = PLANS.of(values);
        // The profile is not known in the first seconds after a warp.
        String profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        if (!profile.isEmpty() && !profile.equals(plan.profile)) {
            if (!plan.profile.isEmpty()) {
                PLANS.forget(values);
                plan = PLANS.of(values);
            }
            plan.profile = profile;
        }
        return plan;
    }

    private void begin(Aim next, FactionQuestBook quests) {
        book = quests;
        if (aim != next) aim(null, null);
        aim = next;
        idle = 0;
        if (timer == null) timer = scheduler.every(SAMPLE_TICKS, this::sample);
        update();
        (ground() == ready ? begun : ready).rest();
    }

    private GuideLines.Line ground() {
        return aim == Aim.BOARD || BOARD.equals(goal) ? ready : begun;
    }

    private void rest() {
        ready.rest();
        begun.rest();
    }

    /** Nothing is drawn any more; a plan can go on after a warp. */
    void end() {
        aim = Aim.NONE;
        aim(null, null);
        cancel();
        hide();
        rest();
        changed.run();
    }

    private void cancel() {
        if (timer != null) timer.close();
        timer = null;
    }

    private void aim(String quest, QuestPlace next) {
        goal = quest;
        target = next;
        there = false;
        asked = Map.of();
        restart();
    }

    private void restart() {
        way = Route.NONE;
        walked = false;
        least = Double.POSITIVE_INFINITY;
    }

    private void hide() {
        if (marked != null) mark.set(List.of());
        marked = null;
        others(List.of(), null);
        line.hide();
    }

    private void sample() {
        waited++;
        // Nobody sees whether the player still looks for something that lies anywhere, so that has longer.
        if ((!there || target == null) && ++idle >= (target == null && goal != null ? 5 * PATIENCE : PATIENCE)) stop();
        else update();
    }

    /** After every change of the quests, and twice a second: ways load late. */
    void update() {
        if (aim == Aim.NONE) return;
        step();
        changed.run();
    }

    private void step() {
        Vec3 feet = player.feet().orElse(null);
        boolean busy = values.get(Rescue.ACTIVE).orElse(false) || values.get(Matriarch.IN_BELLY).orElse(false);
        if (feet == null || busy) {
            hide();
            rest();
            if (busy) pause();
            return;
        }
        if (aim == Aim.PLAN) plan().seen = clock.instant();
        var goals = goals();
        if (goals.isEmpty()) {
            stop();
            return;
        }
        if (goal != null && !goals.containsKey(goal)) {
            // Done or gone: the next one is a new lead, with its own time to follow it and to work out a round.
            aim(null, null);
            idle = 0;
        }
        if (goal == null) {
            // The next quest has its round in a moment: no other line comes in between.
            if (!choose(goals, feet, ground().waits())) {
                ground().lead(false);
                hide();
                return;
            }
            (ground() == ready ? begun : ready).rest();
        }
        if (target == null || at(feet)) {
            if (aim == Aim.BOARD || BOARD.equals(goal)) {
                stop();
                return;
            }
            there = true;
            if (target != null) idle = 0;
            hide();
            rest();
            return;
        }
        if (there) {
            there = false;
            restart();
        }
        var ground = ground();
        if (ground.waits()) pause();
        else {
            follow(feet);
            ground.lead(!way.isEmpty());
        }
        if (target != marked) {
            marked = target;
            mark.set(List.of(new Shape.Beam(target.point(), COLOR),
                    new Shape.Label(target.point().add(0, 2, 0), target.name(), COLOR, true, true)));
        }
        others(settings.get(CrimsonQuests.OTHERS) ? beside() : List.of(), feet);
        line.show(way, null, COLOR);
    }

    /** Close enough, and then for as long as the player roams about there. */
    private boolean at(Vec3 feet) {
        double away = feet.distanceTo(target.point());
        return away <= target.reach() || there && away <= target.reach() + ROAM;
    }

    /** Names of the other open quests first, then minibosses that still give reputation today and are not known to be dead. */
    private List<String> beside() {
        var names = new ArrayList<String>();
        for (var quest : book.quests.values()) {
            var places = QuestPlace.of(quest, book.faction);
            if (quest.state() == FactionQuest.State.TODO && !quest.name().equals(goal) && !away(quest)
                    && !places.isEmpty() && places.size() <= QuestPlace.FEW) names.add(quest.name());
        }
        for (var boss : CrimsonBoss.values()) {
            String name = boss.displayName();
            if (!book.kills.contains(boss) && !away(boss) && !name.equals(goal) && !names.contains(name)) names.add(name);
        }
        return names;
    }

    /** The few nearest, quests before bosses. */
    private void others(List<String> names, Vec3 feet) {
        if (names.equals(named)) return;
        named = List.copyOf(names);
        others.set(names.stream().sorted(Comparator.comparing((String n) -> !book.quests.containsKey(n))
                        .thenComparingDouble(n -> feet.distanceTo(beside(n, feet).point()))).limit(OTHERS)
                .map(n -> beside(n, feet)).map(p -> new Shape.Label(p.point().add(0, 2, 0), p.name(), OTHER_COLOR, true, true))
                .toList());
    }

    private QuestPlace beside(String name, Vec3 feet) {
        var quest = book.quests.get(name);
        return quest == null ? QuestPlace.of(CrimsonBoss.byName(name).orElseThrow())
                : nearest(QuestPlace.of(quest, book.faction), feet);
    }

    /** The quests to choose from, with their places. */
    private Map<String, List<QuestPlace>> goals() {
        var board = book.faction == null || book.count(FactionQuest.State.READY) == 0 ? Map.<String, List<QuestPlace>>of()
                : Map.of(BOARD, List.of(QuestPlace.board(book.faction)));
        if (aim == Aim.BOARD) return board;
        var plan = plan();
        var open = book.quests.values().stream().filter(q -> q.state() == FactionQuest.State.TODO).toList();
        if (open.isEmpty()) return board;
        for (var quest : open) if (quest.name().equals(plan.picked)) return places(List.of(quest));
        plan.picked = "";
        var wanted = open.stream().filter(q -> !plan.skipped.contains(q.name())).toList();
        if (wanted.isEmpty()) {
            plan.skipped.clear();
            wanted = open;
        }
        // A rescue mission is the slowest and begins beside the board, where the way ends anyway.
        var now = wanted.stream().filter(q -> q.category() != FactionQuest.Category.Rescue && !later.test(q)).toList();
        var goals = places(now.isEmpty() ? wanted : now);
        // A quest nobody can lead to comes when no other is left.
        var known = new LinkedHashMap<>(goals);
        known.values().removeIf(List::isEmpty);
        return known.isEmpty() ? goals : known;
    }

    private Map<String, List<QuestPlace>> places(List<FactionQuest> quests) {
        var places = new LinkedHashMap<String, List<QuestPlace>>();
        for (var quest : quests) places.put(quest.name(), QuestPlace.of(quest, book.faction));
        return places;
    }

    /** Whether the miniboss timers know that it is dead. */
    private boolean away(FactionQuest quest) {
        return quest.category() == FactionQuest.Category.Miniboss
                && CrimsonBoss.byName(quest.name()).filter(this::away).isPresent();
    }

    private boolean away(CrimsonBoss boss) {
        return values.get(CrimsonMinibosses.state(boss)).filter("waiting"::equals).isPresent();
    }

    /**
     * For every quest its nearest place on foot, and of those the first of a round, else the nearest.
     *
     * @param waits while another guide leads: nothing is worked out for a line that is not drawn
     * @return false while it is worked out
     */
    private boolean choose(Map<String, List<QuestPlace>> goals, Vec3 feet, boolean waits) {
        var all = goals.values().stream().flatMap(List::stream).toList();
        if (all.isEmpty()) {
            aim(goals.keySet().iterator().next(), null);
            return true;
        }
        if (waits || all.size() == 1) return take(goals, nearest(all, feet));
        if (!goals.equals(asked)) {
            asked = goals;
            waited = 0;
            near = List.of();
            compared = goals.values().stream().flatMap(places -> places.stream()
                    .sorted(Comparator.comparingDouble(p -> feet.distanceTo(p.point()))).limit(COMPARED)).toList();
        }
        if (near.isEmpty()) {
            if (compared.size() == goals.size()) near = compared;
            else {
                var blocks = walks.from(feet, compared.stream().map(QuestPlace::point).toList());
                if (waited < WAIT / 2 && blocks.stream().allMatch(b -> b.isInfinite())) return false;
                near = onFoot(goals, blocks);
            }
            if (near.size() > 1) round.over(near.stream().map(QuestPlace::point).toList(), List.of());
        }
        if (near.size() == 1) return take(goals, near.getFirst());
        var order = round.from(feet);
        if (order == null && waited < WAIT) return false;
        return take(goals, order != null && !order.isEmpty() ? near.get(order.getFirst()) : nearest(near, feet));
    }

    /** One place for every quest. They stand sorted as the crow flies, which decides where no way is known. */
    private List<QuestPlace> onFoot(Map<String, List<QuestPlace>> goals, List<Double> blocks) {
        var best = new ArrayList<QuestPlace>();
        int at = 0;
        for (var places : goals.values()) {
            int end = at + Math.min(COMPARED, places.size()), first = at;
            for (int i = at + 1; i < end; i++) if (blocks.get(i) < blocks.get(first)) first = i;
            best.add(compared.get(first));
            at = end;
        }
        return best;
    }

    private boolean take(Map<String, List<QuestPlace>> goals, QuestPlace place) {
        for (var quest : goals.entrySet()) if (quest.getValue().contains(place)) {
            aim(quest.getKey(), place);
            return true;
        }
        return false;
    }

    private static QuestPlace nearest(List<QuestPlace> places, Vec3 feet) {
        QuestPlace nearest = places.getFirst();
        for (var place : places)
            if (feet.distanceTo(place.point()) < feet.distanceTo(nearest.point())) nearest = place;
        return nearest;
    }

    /** While another guide leads: the place stays, and the time to follow begins again afterwards. */
    private void pause() {
        restart();
        idle = 0;
    }

    private void follow(Vec3 feet) {
        Route next = trail.to(feet, target.point());
        if (next != way) {
            way = next;
            length = 0;
            for (int i = 1; i < next.points().size(); i++)
                length += next.points().get(i).distanceTo(next.points().get(i - 1));
        }
        double left = way.isEmpty() ? feet.distanceTo(target.point())
                : way.points().getFirst().distanceTo(feet) + length;
        if (walked == way.isEmpty()) {
            // A way that appears or ends makes what is left longer or shorter without a step.
            walked = !way.isEmpty();
            least = left;
        } else if (least == Double.POSITIVE_INFINITY) least = left;
        else if (left <= least - NEARER) {
            least = left;
            idle = 0;
        }
    }
}
