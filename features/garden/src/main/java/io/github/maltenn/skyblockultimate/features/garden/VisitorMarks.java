package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class VisitorMarks {
    static final Box BARN = new Box(new Vec3(-32.5, 70, -46.5), new Vec3(35.5, 100, -4.5)).grow(4);
    private final Map<String, Vec3> desks = new LinkedHashMap<>();

    record Mark(String name, Vec3 top, Optional<Box> body, Set<Integer> clickTags) {}

    private static boolean inside(Vec3 p) {
        Vec3 a = BARN.min(), b = BARN.max();
        return a.x() <= p.x() && p.x() <= b.x() && a.y() <= p.y() && p.y() <= b.y()
                && a.z() <= p.z() && p.z() <= b.z();
    }

    void learn(Collection<String> waiting, List<NameTag> tags) {
        for (var tag : tags) {
            if (!inside(tag.position()) || VisitorWorldPatterns.CLICK.compiled().matcher(tag.text()).matches()) continue;
            String name = GardenTab.name(tag.text());
            if (name.isEmpty() || waiting.stream().anyMatch(name::equalsIgnoreCase)) continue;
            desks.put(name.toLowerCase(Locale.ROOT), tag.position());
            if (desks.size() > 8) desks.remove(desks.keySet().iterator().next());
        }
    }

    void forget() {
        desks.clear();
    }

    List<Mark> scan(Collection<String> waiting, List<Mob> mobs, List<NameTag> tags) {
        List<Mark> marks = new ArrayList<>();
        var local = tags.stream().filter(tag -> inside(tag.position())).toList();
        for (String name : waiting) {
            List<Mark> candidates = new ArrayList<>();
            // The reader also returns loose tags as boxless mobs. Count each stand just once.
            var bodies = mobs.stream().filter(m -> m.box().isPresent() && inside(m.position()))
                    .filter(m -> m.lines().stream().map(GardenTab::name).anyMatch(name::equalsIgnoreCase)).toList();
            Set<Integer> paired = new HashSet<>();
            for (var tag : local) {
                if (!GardenTab.name(tag.text()).equalsIgnoreCase(name)) continue;
                var body = bodies.stream().filter(m -> above(tag.position(), m.box().orElseThrow()))
                        .min(Comparator.comparingDouble(m -> m.position().distanceTo(tag.position())));
                body.ifPresent(m -> paired.add(m.id()));
                add(candidates, name, tag.position(), body.flatMap(Mob::box), clicks(tag.position(), local));
            }
            for (var mob : bodies) {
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
                    && Math.hypot(name.x() - p.x(), name.z() - p.z()) <= .6
                    && VisitorWorldPatterns.CLICK.compiled().matcher(tag.text()).matches()) ids.add(tag.id());
        }
        return Set.copyOf(ids);
    }
}
