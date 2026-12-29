package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftTimite.*;
import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.Ore;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

final class TimiteDisplay {
    private final WorldShapes.Handle shapes;
    private final MotesDisplay numbers = new MotesDisplay();
    private Vec3 position;
    private String label = "";
    private List<TimiteOres.Warning> warnings = List.of();
    private final ValuePublisher<Boolean> active;
    private final ValuePublisher<Long> youngite;
    private final ValuePublisher<Long> timite;
    private final ValuePublisher<Long> obsolite;
    private final ValuePublisher<Long> motes;
    private final ValuePublisher<Long> motesPerHour;
    private final ValuePublisher<Long> highlite;
    private final ValuePublisher<Boolean> evolving;
    private final ValuePublisher<Long> evolveLeftTenths;
    private final ValuePublisher<Boolean> atTarget;
    private final ValuePublisher<Long> expiring;
    private final ValuePublisher<Long> nextExpiry;
    private final ValuePublisher<Long> oresPerHour;
    private final ValuePublisher<Long> timiteMs;
    private final ValuePublisher<Long> obsoliteMs;

    TimiteDisplay(FeatureContext context, Values values) {
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        active = context.own(values.publish(ACTIVE));
        youngite = context.own(values.publish(YOUNGITE));
        timite = context.own(values.publish(TIMITE));
        obsolite = context.own(values.publish(OBSOLITE));
        motes = context.own(values.publish(MOTES));
        motesPerHour = context.own(values.publish(MOTES_PER_HOUR));
        highlite = context.own(values.publish(HIGHLITE));
        evolving = context.own(values.publish(EVOLVING));
        evolveLeftTenths = context.own(values.publish(EVOLVE_LEFT_TENTHS));
        atTarget = context.own(values.publish(AT_TARGET));
        expiring = context.own(values.publish(EXPIRING));
        nextExpiry = context.own(values.publish(NEXT_EXPIRY));
        oresPerHour = context.own(values.publish(ORES_PER_HOUR));
        timiteMs = context.own(values.publish(TIMITE_MS));
        obsoliteMs = context.own(values.publish(OBSOLITE_MS));
    }

    private static void positive(ValuePublisher<Long> publisher, long n) {
        if (n > 0) publisher.set(n);
        else publisher.clear();
    }

    void clear() {
        draw(null, "", List.of());
        for (var publisher : List.of(active, youngite, timite, obsolite, motes, motesPerHour, highlite,
                evolving, evolveLeftTenths, atTarget, expiring, nextExpiry, oresPerHour, timiteMs, obsoliteMs))
            publisher.clear();
    }

    void totals(Tracker tracker) {
        var book = TimiteBook.session(tracker);
        positive(youngite, book.youngite());
        positive(timite, book.timite());
        positive(obsolite, book.obsolite());
        positive(highlite, book.highlite());
        positive(motes, Math.round(book.motes()));
        positive(motesPerHour, Math.round(tracker.perHour("motes")));
        positive(oresPerHour, Math.round(tracker.perHour("youngite") + tracker.perHour("timite")
                + tracker.perHour("obsolite")));
    }

    void times(TimiteClock clock) {
        positive(timiteMs, clock.learned(Ore.YOUNGITE));
        positive(obsoliteMs, clock.learned(Ore.TIMITE));
    }

    void update(boolean visible, TimiteClock clock, Ore target, long now, boolean countdown,
                List<TimiteOres.Warning> marks) {
        active.set(visible);
        long left = clock.left(now, target);
        if (clock.position() != null) {
            evolving.set(true);
            evolveLeftTenths.set(left);
            atTarget.set(clock.at(target));
        } else {
            evolving.clear();
            evolveLeftTenths.clear();
            atTarget.clear();
        }
        long first = Long.MAX_VALUE;
        for (var mark : marks) first = Math.min(first, mark.seconds());
        positive(expiring, marks.size());
        positive(nextExpiry, marks.isEmpty() ? 0 : first);
        draw(countdown ? clock.position() : null, countdown ? clock.cue(target, left) : "", marks);
    }

    private void draw(Vec3 p, String cue, List<TimiteOres.Warning> marks) {
        if (java.util.Objects.equals(position, p) && label.equals(cue) && warnings.equals(marks)) return;
        position = p;
        label = cue;
        warnings = marks;
        var list = new ArrayList<Shape>();
        if (p != null) list.add(new Shape.Label(p.add(.5, 1.35, .5), cue, 0xFF5A7BFF, false, false));
        for (var mark : marks) {
            Vec3 b = mark.position();
            int color = mark.ore() == Ore.TIMITE ? 0xFF5A7BFF : 0xFFB04FE0;
            list.add(new Shape.Outline(Box.block((int) b.x(), (int) b.y(), (int) b.z()), color, false, false));
            if (!b.equals(p)) list.add(new Shape.Label(b.add(.5, 1.25, .5), mark.text(), color, false, false));
        }
        shapes.set(List.copyOf(list));
    }

    HudWidget widget() {
        return HudWidget.builder("world.rift_timite").name("Timite")
                .placement(Placement.below(Id.of("world.rift_time"), 4)).takesTurns("world.rift_snake", 5).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(ACTIVE).orElse(false)).content(this::card)
                .preview(ACTIVE, true).preview(TIMITE, 12L).preview(OBSOLITE, 3L).preview(YOUNGITE, 40L)
                .preview(MOTES, 1200L).preview(MOTES_PER_HOUR, 3400L).preview(EVOLVE_LEFT_TENTHS, 14L).build();
    }

    private String rate(ValueReader v, ValueKey<Long> key) {
        long n = v.get(key).orElse(0L);
        return Ui.perHour(n, numbers.compact(n));
    }

    private Element card(ValueReader v) {
        if (!v.get(ACTIVE).orElse(false)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        // What to do with the gun first: a folded card keeps its first rows.
        if (v.get(AT_TARGET).orElse(false)) rows.add(Ui.row("Time Gun", "Stop", Tone.SUCCESS));
        else v.get(EVOLVE_LEFT_TENTHS).filter(n -> n > 0)
                .ifPresent(n -> rows.add(Ui.row("Keep aiming", TimiteClock.seconds(n))));
        v.get(EXPIRING).ifPresent(n -> v.get(NEXT_EXPIRY).ifPresent(s ->
                rows.add(Ui.row("Turning back", n + " · next " + s + "s"))));
        var mined = new StringJoiner(" · ");
        v.get(TIMITE).ifPresent(n -> mined.add("Timite " + n));
        v.get(OBSOLITE).ifPresent(n -> mined.add("Obsolite " + n));
        v.get(YOUNGITE).ifPresent(n -> mined.add("Youngite " + n));
        if (mined.length() > 0) rows.add(Ui.row("Mined", mined + rate(v, ORES_PER_HOUR)));
        v.get(MOTES).ifPresent(n -> rows.add(Ui.symbolRow("Motes", "+" + numbers.compact(n)
                + rate(v, MOTES_PER_HOUR))));
        v.get(HIGHLITE).ifPresent(n -> rows.add(Ui.row("Highlite", n + " craftable")));
        var times = new StringJoiner(" · ");
        v.get(TIMITE_MS).ifPresent(n -> times.add("Timite " + TimiteClock.seconds((n + 50) / 100)));
        v.get(OBSOLITE_MS).ifPresent(n -> times.add("Obsolite " + TimiteClock.seconds((n + 50) / 100)));
        if (times.length() > 0) rows.add(Ui.hint("Aim for · " + times));
        return rows.isEmpty() ? Element.EMPTY : Ui.card("Timite", rows.toArray(Element[]::new));
    }
}
