package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftBerberis.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.ArrayList;
import java.util.List;

final class BerberisDisplay {
    private static final int GOLD = 0xFFF0C541;
    private static final int WHITE = 0x99FFFFFF;
    private static final int[] COLORS = {0xFF55E07A, 0xCCF0C541, 0x99E0525F};
    private static final ValueKey<Boolean> SHOW = ValueKey.of("world.berberis_card", Boolean.class);

    private final WorldShapes.Handle shapes;
    private final ValuePublisher<Boolean> active, show;
    private final ValuePublisher<Long> gathered, target, spots, bushes;
    private final ValuePublisher<Double> rate, distance;
    private List<Shape> drawn = List.of();
    private BerberisFields.Field field;
    private Vec3 current, broken;
    private int index, length;
    private long count, listed;
    private double hourly, metres = -1;
    private boolean visible;

    BerberisDisplay(FeatureContext context, Values values) {
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(RiftBerberis.MARK);
        shapes.meaning(0x55E07A, Tone.SUCCESS);
        active = context.own(values.publish(ACTIVE));
        show = context.own(values.publish(SHOW));
        gathered = context.own(values.publish(GATHERED));
        rate = context.own(values.publish(PER_HOUR));
        distance = context.own(values.publish(DISTANCE));
        target = context.own(values.publish(TARGET));
        spots = context.own(values.publish(SPOTS));
        bushes = context.own(values.publish(FIELD));
        context.own(context.service(Hud.class).add(widget()));
        active.set(false);
    }

    void active(boolean takingPart) {
        active.set(takingPart);
        if (!takingPart) {
            update(null, null, null, 0, false);
            totals(0, 0);
        }
    }

    void totals(long n, double perHour) {
        if (n != count) {
            count = n;
            if (n > 0) gathered.set(n);
            else gathered.clear();
        }
        if (hourly != perHour) {
            hourly = perHour;
            if (hourly > 0) rate.set(hourly);
            else rate.clear();
        }
    }

    /** @param known how many bushes the field here is listed with, 0 when none is or the player learned it */
    void update(Vec3 feet, BerberisFields.Field guide, BerberisMarker markers, long known, boolean hud) {
        int next = guide == null ? 0 : guide.index() + 1;
        int size = guide == null ? 0 : guide.size();
        Vec3 spot = guide == null ? null : guide.target(0);
        Vec3 last = guide == null ? null : guide.broken();
        boolean dirty = markers == null || markers.changed();
        if (dirty || field != guide || current != spot || broken != last || index != next || length != size) {
            field = guide;
            current = spot;
            broken = last;
            draw(markers);
        }
        if (next != index) {
            index = next;
            if (next == 0) target.clear();
            else target.set((long) next);
        }
        if (size != length) {
            length = size;
            if (size == 0) spots.clear();
            else spots.set((long) size);
        }
        if (known != listed) {
            listed = known;
            if (known == 0) bushes.clear();
            else bushes.set(known);
        }
        double nearest = spot == null ? -1 : distance(feet, spot);
        if (feet != null && guide == null) {
            for (int i = 0; i < BerberisMarker.LIMIT; i++) {
                var trail = markers.get(i);
                if (trail == null || trail.settled() == null) continue;
                double d = distance(feet, trail.settled());
                if (nearest < 0 || d < nearest) nearest = d;
            }
        }
        if (nearest < 0 && metres >= 0) {
            metres = -1;
            distance.clear();
        } else if (nearest >= 0 && Math.abs(nearest - metres) >= .5) {
            metres = nearest;
            distance.set(nearest);
        }
        boolean wanted = hud && (count > 0 || nearest >= 0 || known > 0);
        if (visible != wanted) {
            visible = wanted;
            if (wanted) show.set(true);
            else show.clear();
        }
    }

    static double distance(Vec3 feet, Vec3 p) {
        double x = p.x() + .5 - feet.x(), y = p.y() + .5 - feet.y(), z = p.z() + .5 - feet.z();
        return Math.sqrt(x * x + y * y + z * z);
    }

    private void draw(BerberisMarker markers) {
        var list = new ArrayList<Shape>();
        var words = new ArrayList<Shape.Label>();
        if (field != null) {
            Vec3 from = broken;
            for (int i = 0; i < COLORS.length && field.target(i) != null; i++) {
                Vec3 p = field.target(i);
                mark(list, p, COLORS[i], i == 0, i == 0, from);
                if (i > 0) words.add(new Shape.Label(p.add(.5, 1.25, .5), Integer.toString(i + 1), COLORS[i], false, false));
                from = p;
            }
        }
        if (markers != null) {
            for (int i = 0; i < BerberisMarker.LIMIT; i++) {
                var trail = markers.get(i);
                if (trail == null) continue;
                var p = trail.corner();
                if (field != null && field.nearby(p)) continue;
                boolean still = trail.settled() != null;
                mark(list, p, still ? GOLD : WHITE, still && !trail.guessed(), still, still ? null : trail.previous());
            }
        }
        if (!drawn.equals(list)) {
            drawn = List.copyOf(list);
            shapes.set(drawn, words);
        }
    }

    private static void mark(List<Shape> list, Vec3 p, int color, boolean fill, boolean label, Vec3 from) {
        list.add(new Shape.Outline(Box.block((int) p.x(), (int) p.y(), (int) p.z()), color, fill, false));
        if (label) list.add(new Shape.Label(p.add(.5, 1.25, .5), "Berberis", color, false, true));
        if (from != null) list.add(new Shape.Line(from.add(.5, .5, .5), p.add(.5, .5, .5), color, false));
    }

    static HudWidget widget() {
        return HudWidget.builder("world.rift_berberis").hiddenByDefault().name("Wilted Berberis")
                .placement(Placement.below(Id.of("world.rift_time"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(SHOW).orElse(false)).content(BerberisDisplay::card)
                .preview(SHOW, true).preview(GATHERED, 12L).preview(PER_HOUR, 240.0)
                .preview(TARGET, 4L).preview(SPOTS, 9L).preview(DISTANCE, 3.0).build();
    }

    static Element card(ValueReader v) {
        if (!v.get(SHOW).orElse(false)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        v.get(GATHERED).ifPresent(n -> {
            long r = Math.round(v.get(PER_HOUR).orElse(0.0));
            rows.add(Ui.row("Gathered", n + Ui.perHour(r, Long.toString(r))));
        });
        v.get(TARGET).ifPresent(i -> v.get(SPOTS).ifPresent(n -> rows.add(Ui.row("Spot", i + "/" + n))));
        v.get(FIELD).ifPresent(n -> rows.add(Ui.row("Field", "~" + n + " bushes")));
        v.get(DISTANCE).map(Math::round).filter(m -> m > 0).ifPresent(m -> rows.add(Ui.row("Next", m + " m")));
        return rows.isEmpty() ? Element.EMPTY : Ui.card("Wilted Berberis", rows.toArray(Element[]::new));
    }
}
