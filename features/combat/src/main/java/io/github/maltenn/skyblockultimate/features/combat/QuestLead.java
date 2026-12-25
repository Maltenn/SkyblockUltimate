package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Leads to one place of the day's faction quests. It begins with a sign from the player: a quest got ready, which leads
 * to the board, or they looked at a page of the board, which leads to an open quest. It ends there, and also when the
 * player does not come nearer for two minutes.
 */
final class QuestLead {
    private static final int COLOR = 0xFFE8B84A;
    /** Quieter than the guided place: no beam, no line, half as strong. */
    static final int OTHER_COLOR = 0x90E8B84A;
    private static final int OTHERS = 3;
    private static final int SAMPLE_TICKS = 10;
    /** Samples without coming nearer until the lead goes away. */
    private static final int PATIENCE = 240;
    /** Samples to wait for an order by walking distance before the nearest place as the crow flies has to do. */
    private static final int WAIT = 8;
    /** Blocks nearer than ever that count as following. */
    private static final double NEARER = 8;

    private enum Aim { NONE, BOARD, OPEN }

    private final Values values;
    private final Scheduler scheduler;
    private final PlayerPosition player;
    private final Settings settings;
    private final WorldShapes.Handle mark, others;
    private final WayLine line;
    private final WalkedPaths.Trail trail;
    /** To the board for a reward that is ready, and to a quest of the page the player read. */
    private final GuideLines.Line ready, begun;
    private final WalkedPaths.Round round;
    private FactionQuestBook book;
    private Subscription timer;
    private Aim aim = Aim.NONE;
    private QuestPlace target, marked;
    private List<QuestPlace> asked = List.of();
    /** What the quiet names were chosen from, so that they do not change with every step. */
    private List<QuestPlace> open = List.of();
    private Route way = Route.NONE;
    private double length, least;
    private boolean walked;
    private int idle;

    QuestLead(FeatureContext context) {
        values = context.service(Values.class);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        player = context.service(PlayerPosition.class);
        mark = context.own(context.service(WorldShapes.class).add(List.of()));
        mark.category(MarkerLook.HELPERS);
        others = context.own(context.service(WorldShapes.class).add(List.of()));
        others.category(MarkerLook.HELPERS);
        context.own(settings.onChange(CrimsonQuests.OTHERS, ignored -> update()));
        line = new WayLine(context);
        var paths = context.service(WalkedPaths.class);
        trail = paths.trail();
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
        begin(Aim.BOARD, book);
    }

    /** The player reads the board, so what is left to do is next. */
    void page(FactionQuestBook book) {
        begin(Aim.OPEN, book);
    }

    private void begin(Aim next, FactionQuestBook quests) {
        book = quests;
        if (aim != next) aim(null);
        aim = next;
        idle = 0;
        if (timer == null) timer = scheduler.every(SAMPLE_TICKS, this::sample);
        update();
        (ground() == ready ? begun : ready).rest();
    }

    private GuideLines.Line ground() {
        return aim == Aim.BOARD ? ready : begun;
    }

    private void rest() {
        ready.rest();
        begun.rest();
    }

    void end() {
        aim = Aim.NONE;
        aim(null);
        cancel();
        hide();
        rest();
    }

    private void cancel() {
        if (timer != null) timer.close();
        timer = null;
    }

    private void aim(QuestPlace next) {
        target = next;
        asked = List.of();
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
        if (++idle >= PATIENCE) end();
        else update();
    }

    /** After every change of the quests, and twice a second: ways load late. */
    void update() {
        if (aim == Aim.NONE) return;
        Vec3 feet = player.feet().orElse(null);
        boolean busy = values.get(Rescue.ACTIVE).orElse(false) || values.get(Matriarch.IN_BELLY).orElse(false);
        if (feet == null || busy) {
            hide();
            rest();
            if (busy) pause();
            return;
        }
        var places = places();
        if (places.isEmpty()) {
            end();
            return;
        }
        if (target != null && !places.contains(target)) {
            // Done or gone: the next one is a new lead, with its own time to follow it and to work out a round.
            aim(null);
            idle = 0;
        }
        var ground = ground();
        boolean waits = ground.waits();
        if (target == null) target = waits ? nearest(places, feet) : choose(places, feet);
        if (target == null) {
            // The next quest has its round in a moment: no other line comes in between.
            ground.lead(false);
            hide();
            return;
        }
        if (feet.distanceTo(target.point()) <= target.reach()) {
            end();
            return;
        }
        if (waits) pause();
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

    /** Open quests first, then minibosses that still give reputation today, without those known to be dead. */
    private List<QuestPlace> beside() {
        var places = new ArrayList<>(open());
        for (var boss : CrimsonBoss.values()) {
            var place = QuestPlace.of(boss);
            if (!book.kills.contains(boss) && !away(boss) && !places.contains(place)) places.add(place);
        }
        places.remove(target);
        return places;
    }

    /** The names of the few nearest, quests before bosses. */
    private void others(List<QuestPlace> places, Vec3 feet) {
        if (places.equals(open)) return;
        open = List.copyOf(places);
        var quests = open();
        others.set(places.stream().sorted(Comparator.comparing((QuestPlace p) -> !quests.contains(p))
                        .thenComparingDouble(p -> feet.distanceTo(p.point()))).limit(OTHERS)
                .map(p -> new Shape.Label(p.point().add(0, 2, 0), p.name(), OTHER_COLOR, true, true)).toList());
    }

    private List<QuestPlace> places() {
        if (aim == Aim.BOARD) {
            return book.faction == null || book.count(FactionQuest.State.READY) == 0 ? List.of()
                    : List.of(QuestPlace.board(book.faction));
        }
        return open();
    }

    private List<QuestPlace> open() {
        return book.quests.values().stream().filter(q -> q.state() == FactionQuest.State.TODO && !away(q))
                .map(QuestPlace::of).filter(Objects::nonNull).distinct().toList();
    }

    /** Whether the miniboss timers know that it is dead. */
    private boolean away(FactionQuest quest) {
        return quest.category() == FactionQuest.Category.Miniboss
                && CrimsonBoss.byName(quest.name()).filter(this::away).isPresent();
    }

    private boolean away(CrimsonBoss boss) {
        return values.get(CrimsonMinibosses.state(boss)).filter("waiting"::equals).isPresent();
    }

    /** The first of a round on foot, else the nearest. Null while the round is worked out. */
    private QuestPlace choose(List<QuestPlace> places, Vec3 feet) {
        if (places.size() == 1) return places.getFirst();
        if (!places.equals(asked)) {
            asked = places;
            round.over(places.stream().map(QuestPlace::point).toList(), List.of());
        }
        var order = round.from(feet);
        if (order == null && idle < WAIT) return null;
        if (order != null && !order.isEmpty()) return places.get(order.getFirst());
        return nearest(places, feet);
    }

    private static QuestPlace nearest(List<QuestPlace> places, Vec3 feet) {
        QuestPlace nearest = places.getFirst();
        for (var place : places)
            if (feet.distanceTo(place.point()) < feet.distanceTo(nearest.point())) nearest = place;
        return nearest;
    }

    /** While another guide leads: the place stays, and the time to follow begins again afterwards. */
    private void pause() {
        way = Route.NONE;
        walked = false;
        least = Double.POSITIVE_INFINITY;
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
