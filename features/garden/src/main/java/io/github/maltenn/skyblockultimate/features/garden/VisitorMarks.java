package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class VisitorMarks {
    static final Box BARN = new Box(new Vec3(-32.5, 70, -46.5), new Vec3(35.5, 100, -4.5)).grow(4);
    private final Map<String, Vec3> desks = new LinkedHashMap<>();
    private record Label(String name, boolean click) {}
    private final TextMemo<Label> labels = new TextMemo<>(text -> new Label(GardenTab.name(text),
            VisitorWorldPatterns.CLICK.compiled().matcher(text).matches()));

    private void begin() {
        labels.begin(GardenPatterns.NAME.compiled(), VisitorWorldPatterns.CLICK.compiled());
    }

    record Mark(String name, Vec3 top, Optional<Box> body, Set<Integer> clickTags) {}

    private static boolean inside(Vec3 p) {
        Vec3 a = BARN.min(), b = BARN.max();
        return a.x() <= p.x() && p.x() <= b.x() && a.y() <= p.y() && p.y() <= b.y()
                && a.z() <= p.z() && p.z() <= b.z();
    }

    void learn(Collection<String> waiting, List<NameTag> tags) {
        begin();
        var visitors = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        visitors.addAll(waiting);
        for (var tag : tags) {
            if (!inside(tag.position())) continue;
            var label = labels.get(tag.text());
            String name = label.name();
            if (label.click() || name.isEmpty() || visitors.contains(name)) continue;
            desks.put(name.toLowerCase(Locale.ROOT), tag.position());
            if (desks.size() > 8) desks.remove(desks.keySet().iterator().next());
        }
    }

    void forget() {
        desks.clear();
        labels.clear();
    }

    private static final class Matches {
        final List<Mob> bodies = new ArrayList<>();
        final List<NameTag> tags = new ArrayList<>();
    }

    List<Mark> scan(Collection<String> waiting, List<Mob> mobs, List<NameTag> tags) {
        begin();
        var byName = new TreeMap<String, Matches>(String.CASE_INSENSITIVE_ORDER);
        for (String name : waiting) byName.put(name, new Matches());
        // A loose stand also appears as a boxless mob. Index only real bodies, once per name.
        for (Mob mob : mobs) {
            if (mob.box().isEmpty() || !inside(mob.position())) continue;
            for (String line : mob.lines()) {
                var group = byName.get(labels.get(line).name());
                if (group != null && (group.bodies.isEmpty() || group.bodies.getLast() != mob)) {
                    group.bodies.add(mob);
                }
            }
        }
        List<NameTag> clicks = new ArrayList<>();
        for (NameTag tag : tags) {
            if (!inside(tag.position())) continue;
            var label = labels.get(tag.text());
            var group = byName.get(label.name());
            if (group != null) group.tags.add(tag);
            if (label.click()) clicks.add(tag);
        }
        List<Mark> marks = new ArrayList<>();
        for (String name : waiting) {
            var group = byName.get(name);
            if (group.tags.isEmpty() && group.bodies.isEmpty()) continue;
            List<Mark> candidates = new ArrayList<>();
            Set<Integer> paired = new HashSet<>();
            for (var tag : group.tags) {
                Mob closest = null;
                double distance = Double.POSITIVE_INFINITY;
                for (Mob mob : group.bodies) {
                    if (!above(tag.position(), mob.box().orElseThrow())) continue;
                    double next = mob.position().distanceTo(tag.position());
                    if (closest == null || next < distance) {
                        closest = mob;
                        distance = next;
                    }
                }
                if (closest != null) paired.add(closest.id());
                add(candidates, name, tag.position(), closest == null ? Optional.empty() : closest.box(),
                        clicks(tag.position(), clicks));
            }
            for (var mob : group.bodies) {
                if (!paired.contains(mob.id())) {
                    add(candidates, name, top(mob.box().orElseThrow()), mob.box(), Set.of());
                }
            }
            if (candidates.size() == 1) marks.add(candidates.getFirst());
        }
        return marks;
    }

    private void add(List<Mark> candidates, String name, Vec3 tag, Optional<Box> body, Set<Integer> clicks) {
        Vec3 desk = desks.get(name.toLowerCase(Locale.ROOT));
        if (desk != null && tag.distanceTo(desk) <= 1.5) return;
        candidates.add(new Mark(name, body.map(VisitorMarks::top).orElse(tag).add(0, .5, 0), body, clicks));
    }

    private static Vec3 top(Box box) {
        return new Vec3(box.center().x(), box.max().y(), box.center().z());
    }

    private static boolean above(Vec3 p, Box box) {
        Vec3 top = top(box);
        return Math.hypot(p.x() - top.x(), p.z() - top.z()) <= (box.max().x() - box.min().x()) / 2 + .4
                && p.y() >= top.y() - .6 && p.y() <= top.y() + 3.5;
    }

    private static Set<Integer> clicks(Vec3 name, List<NameTag> tags) {
        Set<Integer> ids = new HashSet<>();
        for (var tag : tags) {
            Vec3 p = tag.position();
            if (p.y() < name.y() && name.y() - p.y() <= 1.2
                    && Math.hypot(name.x() - p.x(), name.z() - p.z()) <= .6) ids.add(tag.id());
        }
        return Set.copyOf(ids);
    }
}
