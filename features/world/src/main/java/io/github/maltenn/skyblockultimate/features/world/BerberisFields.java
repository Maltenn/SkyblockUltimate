package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Field membership uses horizontal distance. Breaks and sparks use exact block corners. */
final class BerberisFields {
    static final class Field {
        private Vec3 first;
        private final List<Vec3> burst = new ArrayList<>();
        private long lastGrowth;
        private long used;
        private BerberisBook.Order order;
        private int index;
        private Vec3 broken;

        Field(Vec3 first) { this.first = first; }

        int index() { return index; }
        int size() { return order == null ? 0 : order.spots().size(); }
        Vec3 broken() { return broken; }
        Vec3 target(int ahead) {
            return index + ahead < size() ? order.spots().get(index + ahead) : null;
        }

        private double horizontalSquared(Vec3 p) {
            double dx = first.x() - p.x(), dz = first.z() - p.z();
            return dx * dx + dz * dz;
        }

        boolean nearby(Vec3 p) { return horizontalSquared(p) <= 24 * 24; }
    }

    private final List<Field> fields = new ArrayList<>();
    private final BiConsumer<BerberisBook.Order, Boolean> learned;
    private long serial;
    private Field guiding;

    BerberisFields(String saved, BiConsumer<BerberisBook.Order, Boolean> learned) {
        this.learned = learned;
        for (var order : BerberisBook.decode(saved)) {
            var f = new Field(order.spots().getFirst());
            f.order = order;
            fields.add(f);
        }
    }

    String encode() {
        return BerberisBook.encode(fields.stream().filter(f -> f.order != null).map(f -> f.order).toList());
    }

    /** Whether the player already saw the field with this middle grow back. */
    boolean learned(Vec3 middle) {
        for (int i = 0; i < fields.size(); i++) {
            var order = fields.get(i).order;
            if (order == null) continue;
            double x = 0, z = 0;
            for (var spot : order.spots()) {
                x += spot.x();
                z += spot.z();
            }
            x = x / order.spots().size() - middle.x();
            z = z / order.spots().size() - middle.z();
            if (x * x + z * z <= BerberisSizes.APART * BerberisSizes.APART) return true;
        }
        return false;
    }

    void respawn(Vec3 spot, long now) {
        Field field = null;
        for (int i = 0; i < fields.size(); i++) {
            var candidate = fields.get(i);
            if (candidate.nearby(spot) && (field == null
                    || candidate.horizontalSquared(spot) < field.horizontalSquared(spot))) field = candidate;
        }
        if (field == null) {
            if (fields.size() == BerberisBook.FIELDS) {
                Field oldest = null;
                for (var f : fields) {
                    if (f != guiding && (oldest == null || f.used < oldest.used)) oldest = f;
                }
                fields.remove(oldest);
            }
            field = new Field(spot);
            fields.add(field);
        }
        if (now - field.lastGrowth > 3000) finish(field);
        field.lastGrowth = Math.max(field.lastGrowth, now);
        field.used = ++serial;
        // One extra spot records overflow so a partial sequence is never saved.
        if (field.burst.size() <= BerberisBook.SPOTS && !field.burst.contains(spot)) field.burst.add(spot);
    }

    void tick(long now) {
        for (int i = 0; i < fields.size(); i++) {
            var f = fields.get(i);
            if (now - f.lastGrowth >= 3000) finish(f);
        }
    }

    private void finish(Field f) {
        if (f.burst.isEmpty()) return;
        if (f.burst.size() >= 3 && f.burst.size() <= BerberisBook.SPOTS) {
            boolean first = f.order == null;
            var next = new BerberisBook.Order(f.burst, !first && f.order.spots().equals(f.burst));
            boolean changed = !next.equals(f.order);
            f.order = next;
            f.first = next.spots().getFirst();
            f.used = ++serial;
            f.index = 0;
            f.broken = null;
            if (changed) learned.accept(next, first);
        }
        f.burst.clear();
    }

    void sync(Vec3 spot, boolean broken) {
        for (int i = 0; i < fields.size(); i++) {
            var f = fields.get(i);
            if (f.order == null || (!broken && f.index == f.size())) continue;
            int k = f.order.spots().indexOf(spot);
            if (k < 0) continue;
            f.used = ++serial;
            f.index = broken ? k + 1 : k;
            if (broken) f.broken = spot;
            return;
        }
    }

    Field guide(Vec3 feet) {
        guiding = null;
        double best = 30;
        for (int i = 0; i < fields.size(); i++) {
            var f = fields.get(i);
            if (f.index >= f.size()) continue;
            double distance = f.first.distanceTo(feet);
            if (distance <= best) {
                guiding = f;
                best = distance;
            }
        }
        return guiding;
    }
}
