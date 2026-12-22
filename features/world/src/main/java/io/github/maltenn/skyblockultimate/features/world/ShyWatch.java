package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** One speech episode per visible cue id. Times are milliseconds. */
final class ShyWatch {
    private static final long GONE = 1500, REARM = 1000, WARNING_GAP = 1500, LOSS_WINDOW = 3000;
    record Cue(int id, Vec3 position, Optional<Mob> body, double distance, boolean facing) {
        Box box() {
            return body.flatMap(Mob::box).orElseGet(() -> Box.around(position.add(0, -1, 0), .8, 1.8));
        }
    }
    record Reading(Optional<Cue> warning, int dodges) {}

    private static final class Episode {
        long seen;
        Long awaySince;
        boolean visible, missing, faced, tracked, stolen;

        boolean observe(boolean facing, long now, boolean tracking) {
            seen = now;
            missing = false;
            if (!facing) {
                if (awaySince == null) awaySince = now;
                return false;
            }
            boolean entering = !faced || awaySince != null && now - awaySince >= REARM;
            faced = true;
            tracked |= tracking;
            awaySince = null;
            return entering;
        }
    }

    private final TextMemo<Boolean> speech = new TextMemo<>(line -> ShyPatterns.CUE.compiled().matcher(line).matches());
    private final Map<Integer, Episode> episodes = new HashMap<>();
    private long nextWarning = Long.MIN_VALUE;
    private Episode latest;
    private long lastFaced;
    private Episode pendingDodge;

    List<Cue> find(List<NameTag> tags, List<Mob> mobs, Vec3 feet, Optional<Look> look, long range, long degrees) {
        speech.begin(ShyPatterns.CUE.compiled());
        Map<Integer, NameTag> lines = new HashMap<>();
        for (NameTag tag : tags) {
            if (speech.get(tag.text())) lines.put(tag.id(), tag);
        }
        // A grouped line can also appear as a raw stand with a different entity id.
        // Preserve the stand id and position when we can identify that line.
        Map<Integer, Mob> owners = new HashMap<>();
        for (Mob mob : mobs) {
            List<String> grouped = mob.lines();
            for (int i = 0; i < grouped.size(); i++) {
                String line = grouped.get(i);
                if (!speech.get(line)) continue;
                NameTag tag = lines.get(mob.id());
                if (tag == null) {
                    tag = lines.values().stream().filter(t -> !owners.containsKey(t.id())
                            && t.text().strip().equals(line.strip()) && horizontal(t.position(), mob.position()) <= 1)
                            .min(Comparator.comparingDouble(t -> t.position().distanceTo(mob.position())))
                            .orElseGet(() -> new NameTag(mob.id(), line, mob.position()));
                    lines.put(tag.id(), tag);
                }
                owners.put(tag.id(), mob);
                break;
            }
        }
        if (lines.isEmpty()) return List.of();
        Vec3 eye = feet.add(0, 1.62, 0);
        List<Cue> cues = new ArrayList<>();
        for (NameTag tag : lines.values()) {
            double distance = feet.distanceTo(tag.position());
            if (distance > range) continue;
            Optional<Mob> body = Optional.ofNullable(owners.get(tag.id())).or(() -> mobs.stream()
                    .filter(m -> horizontal(tag.position(), m.position()) <= 3
                            && ShyPatterns.SHY.compiled().matcher(m.name()).matches())
                    .min(Comparator.comparingDouble(m -> horizontal(tag.position(), m.position()))));
            Vec3 target = body.flatMap(Mob::box).map(Box::center).orElseGet(() -> tag.position().add(0, -.5, 0));
            boolean facing = look.isEmpty() || faces(eye, target, look.get(), degrees);
            cues.add(new Cue(tag.id(), tag.position(), body, distance, facing));
        }
        cues.sort(Comparator.comparingDouble(Cue::distance).thenComparingInt(Cue::id));
        return cues;
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }

    static boolean faces(Vec3 eye, Vec3 target, Look look, long degrees) {
        double yaw = Math.toRadians(look.yaw()), pitch = Math.toRadians(look.pitch());
        double forward = (target.z() - eye.z()) * Math.cos(yaw) - (target.x() - eye.x()) * Math.sin(yaw);
        double dot = forward * Math.cos(pitch) - (target.y() - eye.y()) * Math.sin(pitch);
        return dot + 1e-10 >= eye.distanceTo(target) * Math.cos(Math.toRadians(degrees));
    }

    private int expire(List<Cue> cues, long now, boolean tracking) {
        if (episodes.isEmpty()) return 0;
        for (Cue cue : cues) {
            Episode episode = episodes.get(cue.id());
            if (episode != null) episode.visible = true;
        }
        int dodges = 0;
        var it = episodes.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Episode episode = entry.getValue();
            if (!tracking) episode.tracked = false;
            boolean absent = !episode.visible;
            episode.visible = false;
            boolean expired = (episode.missing || absent) && now - episode.seen >= GONE;
            episode.missing = absent;
            if (!expired) continue;
            it.remove();
            if (!episode.tracked || episode.stolen) continue;
            if (episode == latest) pendingDodge = episode;
            else dodges++;
        }
        return dodges;
    }

    Reading read(List<Cue> cues, long now, boolean tracking) {
        int dodges = expire(cues, now, tracking);
        Cue warning = null;
        Episode nearest = null;
        for (Cue cue : cues) {
            Episode episode = episodes.computeIfAbsent(cue.id(), ignored -> new Episode());
            if (tracking && cue.facing() && nearest == null) nearest = episode;
            if (episode.observe(cue.facing(), now, tracking) && now >= nextWarning) {
                warning = cue;
                nextWarning = now + WARNING_GAP;
            }
        }

        // A drop may arrive after the cue has gone. Only the most recently faced
        // episode can still receive it (nearest wins a simultaneous sighting).
        if (!tracking || nearest != null || now - lastFaced > LOSS_WINDOW) {
            if (tracking && pendingDodge != null && !pendingDodge.stolen) dodges++;
            pendingDodge = null;
            latest = nearest;
            if (nearest != null) lastFaced = now;
        }
        return new Reading(Optional.ofNullable(warning), dodges);
    }

    boolean loss(long now) {
        if (latest == null || now - lastFaced > LOSS_WINDOW || now < lastFaced) return false;
        latest.stolen = true;
        return true;
    }
}
