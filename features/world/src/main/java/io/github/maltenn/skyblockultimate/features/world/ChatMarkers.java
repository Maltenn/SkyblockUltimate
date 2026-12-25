package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.features.world.CoordinateParser.Found;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/** Ordered by refresh, oldest first. Replacing a caller in a group preserves the other callers. */
final class ChatMarkers {
    static final int MERGE_BLOCKS = 3;
    static final int FADE_MILLIS = 10_000;
    static final int ARRIVAL_GRACE_MILLIS = 3_000;
    static final int ARRIVAL_BLOCKS = 4;
    private static final Set<String> INSTANCED = Set.of("dungeon", "kuudra", "mineshaft");

    record Marker(String island, int x, int y, int z, List<String> senders, Channel channel, String note,
                  long createdMillis, long refreshedMillis) {
        Marker {
            senders = List.copyOf(senders);
        }

        String label() {
            String names = switch (senders.size()) {
                case 1 -> senders.getFirst();
                case 2 -> String.join(" + ", senders);
                default -> senders.getFirst() + " +" + (senders.size() - 1);
            };
            String text = note.isEmpty() ? names : names + ": " + note;
            if (text.length() <= 32) return text;
            int cut = Character.isHighSurrogate(text.charAt(30)) ? 30 : 31;
            return text.substring(0, cut) + "…";
        }

        Waypoint waypoint() {
            return new Waypoint(label(), x, y, z, channel.color);
        }

        Marker withSenders(List<String> names, long refreshed) {
            return new Marker(island, x, y, z, names, channel, note, createdMillis, refreshed);
        }
    }

    private final List<Marker> markers = new ArrayList<>();
    private long lifetime;
    private int cap;

    ChatMarkers(long seconds, int cap) {
        lifetime = seconds * 1000;
        this.cap = cap;
    }

    void configure(long seconds, int limit, long now) {
        lifetime = seconds * 1000;
        cap = limit;
        trim(now);
    }

    void clear() {
        markers.clear();
    }

    private void trim(long now) {
        markers.removeIf(m -> now - m.refreshedMillis >= lifetime);
        while (markers.size() > cap) markers.removeFirst();
    }

    List<Marker> current(long now) {
        trim(now);
        return List.copyOf(markers);
    }

    Optional<Marker> add(String island, String sender, Channel channel, Found point, List<Waypoint> others, long now) {
        trim(now);
        Vec3 center = new Vec3(point.x() + 0.5, point.y() + 0.5, point.z() + 0.5);
        for (Waypoint other : others) {
            if (center.distanceTo(other.center()) <= MERGE_BLOCKS) return Optional.empty();
        }

        for (int i = 0; i < markers.size(); i++) {
            Marker old = markers.get(i);
            if (old.senders.stream().noneMatch(sender::equalsIgnoreCase)) continue;
            List<String> names = new ArrayList<>(old.senders);
            names.removeIf(sender::equalsIgnoreCase);
            if (names.isEmpty()) markers.remove(i);
            else markers.set(i, old.withSenders(names, old.refreshedMillis));
            break;
        }

        Marker added = new Marker(island, point.x(), point.y(), point.z(), List.of(sender), channel,
                point.note(), now, now);
        for (int i = 0; i < markers.size(); i++) {
            Marker target = markers.get(i);
            if (!target.island.equals(island) || center.distanceTo(target.waypoint().center()) > MERGE_BLOCKS) continue;
            List<String> names = new ArrayList<>(target.senders);
            names.add(sender);
            added = target.withSenders(names, now);
            markers.remove(i);
            break;
        }
        markers.add(added);
        trim(now);
        return Optional.of(added);
    }

    /** What this player pointed at is over, if their note was about it. A place others called too keeps its marker. */
    boolean ended(String sender, Predicate<String> note) {
        return markers.removeIf(m -> m.senders.size() == 1 && m.senders.getFirst().equalsIgnoreCase(sender)
                && note.test(m.note));
    }

    double alpha(Marker marker, long now) {
        long remaining = lifetime - (now - marker.refreshedMillis);
        return 0.25 + 0.75 * Math.clamp((double) remaining / FADE_MILLIS, 0, 1);
    }

    List<Marker> refresh(String island, Optional<Vec3> feet, long now) {
        trim(now);
        List<Marker> reached = new ArrayList<>();
        markers.removeIf(m -> {
            if (!m.island.equals(island)) return INSTANCED.contains(m.island);
            if (feet.isEmpty() || now - m.createdMillis < ARRIVAL_GRACE_MILLIS) return false;
            Vec3 p = feet.get();
            if (Math.abs(m.y + 0.5 - p.y()) > 6
                    || Math.hypot(m.x + 0.5 - p.x(), m.z + 0.5 - p.z()) > ARRIVAL_BLOCKS) return false;
            reached.add(m);
            return true;
        });
        return reached;
    }
}
