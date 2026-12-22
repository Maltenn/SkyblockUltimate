package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** One collector tool at a time. Only fresh entity samples count as evidence for a skin. */
final class CreatureWatch {
    static final String HOOK = "LARVA_HOOK";
    static final String BOTTLE = "EMPTY_ODONATA_BOTTLE";
    private static final double HEAD_LIFT = 1.4, HAND_LIFT = 0.6, EYE_HEIGHT = 1.62, REACH = 4.5;
    private static final int STANDS = 3, READS = 3, GAP_MS = 5000;
    private static final double MOVEMENT = 0.3;
    static final int HOLD_TENTHS = 30;

    record Options(int range, int limit, int bottleRange, int degrees, boolean learn,
                   Set<String> larvas, Set<String> odonatas) {}
    record Mark(int id, Box box, double distance) {}
    record Reading(List<Mark> marks, Mark focus, int tenths, boolean completed, List<String> learned) {}

    private final LinkedHashSet<String> larvas = new LinkedHashSet<>();
    private final LinkedHashSet<String> odonatas = new LinkedHashSet<>();
    private final Map<String, Candidate> candidates = new HashMap<>();
    private final Set<Integer> completed = new HashSet<>();
    private String profile = "", tool = "";
    private Integer faced;
    private long since;

    void profile(String id) {
        if (profile.equals(id)) return;
        profile = id;
        reset();
        larvas.clear();
        odonatas.clear();
    }

    void reset() {
        stop();
        completed.clear();
    }

    void stop() {
        tool = "";
        candidates.clear();
        faced = null;
    }

    Optional<String> last(boolean larva) {
        var skins = larva ? larvas : odonatas;
        return skins.isEmpty() ? Optional.empty() : Optional.of(skins.getLast());
    }

    static Set<String> textures(String text) {
        Set<String> result = new HashSet<>();
        for (String token : text.toLowerCase(Locale.ROOT).split(",")) {
            String skin = token.strip();
            if (valid(skin)) result.add(skin);
        }
        return Set.copyOf(result);
    }

    private static boolean valid(String skin) {
        if (skin.isEmpty()) return false;
        for (int i = 0; i < skin.length(); i++)
            if (!HexFormat.isHexDigit(skin.charAt(i))) return false;
        return true;
    }

    Reading read(List<HeadStand> worn, List<HeadStand> held, Vec3 feet, Optional<Look> look,
                 String item, Options options, long now, boolean fresh) {
        if (!item.equals(tool)) {
            stop();
            tool = item;
        }
        boolean larva = HOOK.equals(tool);
        if (!larva && !BOTTLE.equals(tool)) return new Reading(List.of(), null, 0, false, List.of());
        var heads = larva ? worn : held;
        var known = larva ? larvas : odonatas;
        var other = larva ? odonatas : larvas;
        var configured = larva ? options.larvas : options.odonatas;
        var excluded = larva ? options.odonatas : options.larvas;
        List<Mark> marks = new ArrayList<>();
        Map<String, Map<Integer, Vec3>> groups = new HashMap<>();
        if (!options.learn) candidates.clear();
        for (HeadStand head : heads) {
            double distance = feet.distanceTo(head.position());
            if (distance > options.range) continue;
            String skin = head.texture().toLowerCase(Locale.ROOT);
            if (excluded.contains(skin) || other.contains(skin)) continue;
            if (configured.contains(skin) || known.contains(skin)) {
                marks.add(mark(head.id(), head.position(), distance, larva));
            } else if (fresh && options.learn && valid(skin)) {
                groups.computeIfAbsent(skin, ignored -> new HashMap<>()).put(head.id(), head.position());
            }
        }

        List<String> learned = new ArrayList<>();
        if (larva && !marks.isEmpty()) candidates.clear();
        else for (var entry : groups.entrySet()) {
            var positions = entry.getValue();
            if (positions.size() < STANDS) continue;
            String skin = entry.getKey();
            Candidate candidate = candidates.computeIfAbsent(skin, ignored -> new Candidate());
            if (candidate.confirm(positions, now, larva)) {
                candidates.remove(skin);
                known.add(skin);
                learned.add(skin);
                positions.forEach((id, pos) -> marks.add(mark(id, pos, feet.distanceTo(pos), larva)));
            }
        }

        marks.sort(Comparator.comparingDouble(Mark::distance).thenComparingInt(Mark::id));
        if (marks.size() > options.limit) marks.subList(options.limit, marks.size()).clear();
        Vec3 eye = feet.add(0, EYE_HEIGHT, 0);
        if (larva) {
            Mark nearest = null;
            double best = REACH;
            for (Mark m : marks) {
                double distance = m.box.center().distanceTo(eye);
                if (distance <= best && (nearest == null || distance < best)) {
                    nearest = m;
                    best = distance;
                }
            }
            return new Reading(marks, nearest, 0, false, learned);
        }
        Mark target = look.isEmpty() ? null : facing(marks, eye, look.get(), options);
        if (target == null) {
            faced = null;
            return new Reading(marks, null, 0, false, learned);
        }
        if (faced == null || faced != target.id) {
            faced = target.id;
            since = now;
        }
        int ticks = Math.clamp((now - since) / 100, 0, HOLD_TENTHS);
        return new Reading(marks, target, ticks, ticks == HOLD_TENTHS && completed.add(faced), learned);
    }

    private static Mark mark(int id, Vec3 pos, double distance, boolean larva) {
        Box box = larva ? Box.around(pos.add(0, HEAD_LIFT, 0), .7, .7)
                : Box.around(pos.add(0, HAND_LIFT, 0), 1, .9);
        return new Mark(id, box, distance);
    }

    private static Mark facing(List<Mark> marks, Vec3 eye, Look look, Options options) {
        double yaw = Math.toRadians(look.yaw()), pitch = Math.toRadians(look.pitch());
        double x = -Math.sin(yaw) * Math.cos(pitch), y = -Math.sin(pitch), z = Math.cos(yaw) * Math.cos(pitch);
        double threshold = Math.cos(Math.toRadians(options.degrees));
        for (Mark m : marks) {
            Vec3 p = m.box.center();
            double length = p.distanceTo(eye);
            if (length == 0 || length > options.bottleRange) continue;
            double dot = (p.x() - eye.x()) * x + (p.y() - eye.y()) * y + (p.z() - eye.z()) * z;
            if (dot >= length * threshold) return m;
        }
        return null;
    }

    private static final class Candidate {
        private int reads;
        private long last;
        private boolean moved;
        private final Map<Integer, Vec3> anchors = new HashMap<>();

        boolean confirm(Map<Integer, Vec3> positions, long now, boolean larva) {
            if (!larva && !moved) {
                // Keep the first position of each continuing stand so slow flight also counts.
                anchors.keySet().retainAll(positions.keySet());
                for (var entry : positions.entrySet()) {
                    Vec3 start = anchors.putIfAbsent(entry.getKey(), entry.getValue());
                    if (start != null && start.distanceTo(entry.getValue()) >= MOVEMENT) {
                        moved = true;
                        anchors.clear();
                        break;
                    }
                }
            }
            if (reads == 0 || now - last >= GAP_MS) {
                last = now;
                reads++;
            }
            return reads >= READS && (larva || moved);
        }
    }
}
