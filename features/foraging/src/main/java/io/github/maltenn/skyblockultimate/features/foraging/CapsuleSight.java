package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

final class CapsuleSight {
    record Throw(Vec3 eye, Vec3 look, long atMillis) {
        double distance(Vec3 point) {
            double x = point.x() - eye.x(), y = point.y() - eye.y(), z = point.z() - eye.z();
            double dot = x * look.x() + y * look.y() + z * look.z();
            if (dot <= 0) return Double.POSITIVE_INFINITY;
            double lengthSquared = look.x() * look.x() + look.y() * look.y() + look.z() * look.z();
            return x * x + y * y + z * z - dot * dot / lengthSquared;
        }
    }

    /** A critter with its body, or the space under its tag when the body could not be read. */
    record Critter(String name, Box box) {}

    private record Seen(String name, Vec3 point, long time, Optional<Mob> body) {}
    private final LinkedHashMap<Integer, Seen> recent = new LinkedHashMap<>();
    private long nextExpiry = Long.MAX_VALUE;
    /** The critter a tag names, or null. */
    private final TextMemo<String> names = new TextMemo<>(text -> {
        var match = CapsulePatterns.TAG.compiled().matcher(text);
        return match.matches() ? match.group("name").strip() : null;
    });

    void see(List<NameTag> tags, long now) {
        see(tags, List.of(), now);
    }

    void see(List<NameTag> tags, List<Mob> bodies, long now) {
        prune(now);
        names.begin(CapsulePatterns.TAG.compiled());
        for (int i = 0; i < tags.size(); i++) {
            var tag = tags.get(i);
            String text = tag.text();
            if (text.isEmpty() || Character.getType(text.codePointAt(0)) != Character.PRIVATE_USE) continue;
            String name = names.get(text);
            if (name == null) continue;
            Optional<Mob> body = Optional.empty();
            double nearest = 2.5;
            for (var mob : bodies) {
                double distance = tag.position().distanceTo(mob.position());
                if (distance < nearest && mob.box().isPresent() && belongs(name, mob.name())
                        && Math.hypot(tag.position().x() - mob.position().x(),
                                tag.position().z() - mob.position().z()) <= .6) {
                    nearest = distance;
                    body = Optional.of(mob);
                }
            }
            recent.putLast(tag.id(), new Seen(name, tag.position(), now, body));
            nextExpiry = Math.min(nextExpiry, now + 3000);
            if (recent.size() > 64) recent.pollFirstEntry();
        }
    }

    private void prune(long now) {
        if (now <= nextExpiry) return;
        while (!recent.isEmpty() && now - recent.firstEntry().getValue().time > 3000) recent.pollFirstEntry();
        nextExpiry = recent.isEmpty() ? Long.MAX_VALUE : recent.firstEntry().getValue().time + 3000;
    }

    private static boolean belongs(String name, String kind) {
        int start = name.length() - kind.length();
        return !kind.isBlank() && (start == 0 || start > 0 && name.charAt(start - 1) == ' ')
                && name.regionMatches(true, start, kind, 0, kind.length());
    }

    Optional<Vec3> find(String kind, Optional<Throw> thrown, Optional<Vec3> player, long now) {
        prune(now);
        Throw ray = thrown.filter(t -> now >= t.atMillis && now - t.atMillis <= 5000).orElse(null);
        Vec3 best = null;
        double score = Double.POSITIVE_INFINITY;
        for (Seen seen : recent.values()) {
            if (!belongs(seen.name, kind)) continue;
            double distance = ray != null ? ray.distance(seen.point)
                    : player.isPresent() ? player.get().distanceTo(seen.point) : Double.POSITIVE_INFINITY;
            if (distance < score) {
                best = seen.point;
                score = distance;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Critters read since this moment. */
    List<Critter> latest(long since) {
        var result = new ArrayList<Critter>();
        for (Seen seen : recent.values()) {
            if (seen.time < since) continue;
            String name = seen.name.regionMatches(true, 0, "SPARKLING ", 0, 10) ? seen.name.substring(10).strip() : seen.name;
            result.add(new Critter(name, seen.body.flatMap(Mob::box).orElseGet(() -> under(seen.point))));
        }
        return result;
    }

    private static Box under(Vec3 tag) {
        return Box.around(tag.add(0, -1, 0), .6, .6);
    }

    Box box(String kind, Vec3 point) {
        for (Seen seen : recent.values()) {
            if (seen.point.equals(point) && seen.body.isPresent()) {
                Mob mob = seen.body.get();
                if (kind.equalsIgnoreCase(mob.name())) return mob.box().orElseThrow();
            }
        }
        return under(point);
    }
}
