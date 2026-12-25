package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One scan at a time. Keep tag parses independent of moving bodies and changing player position. */
final class JerryMarkerBook {
    /** Height of the column over a Golden Jerry. */
    static final double BEAM = 5;
    record Tag(String colour, int hits) {
        int argb() {
            return switch (colour) {
                case "green" -> 0xFF55FF55;
                case "blue" -> 0xFF5555FF;
                case "purple" -> 0xFFAA00AA;
                case "golden" -> 0xFFFFAA00;
                default -> throw new IllegalStateException(colour);
            };
        }
    }

    record Entry(Mob mob, Tag tag, double distance) {}
    private record Cached(List<String> lines, String line, Tag tag) {}
    private Map<Integer, Cached> cache = new HashMap<>();
    private Map<Integer, Cached> previous = new HashMap<>();
    private final List<Entry> entries = new ArrayList<>(4);
    boolean others;

    List<Entry> entries() {
        return entries;
    }

    void clear() {
        entries.clear();
        cache.clear();
        previous.clear();
    }

    void update(List<Mob> mobs, Vec3 feet) {
        entries.clear();
        var recycled = previous;
        previous = cache;
        cache = recycled;
        cache.clear();
        for (Mob mob : mobs) {
            if (!mob.name().contains("Jerry") || (!mob.ownedByPlayer() && !others)) continue;
            Tag tag = read(mob);
            if (tag == null) continue;
            entries.add(new Entry(mob, tag, feet == null ? Double.NaN : feet.distanceTo(mob.position())));
        }
        if (entries.size() > 1) entries.sort(Comparator.comparingDouble(Entry::distance));
        if (entries.size() > 4) entries.subList(4, entries.size()).clear();
    }

    private Tag read(Mob mob) {
        Cached old = previous.get(mob.id());
        if (old != null && (old.tag == null ? mob.lines().equals(old.lines) : mob.lines().contains(old.line))) {
            cache.put(mob.id(), old);
            return old.tag;
        }
        for (String line : mob.lines()) {
            if (!line.contains("Jerry")) continue;
            var match = JerryPatterns.TAG.compiled().matcher(line);
            if (!match.matches()) continue;
            String colour = JerryPatterns.colour(match.group("colour")).orElse(null);
            if (colour == null) continue;
            Tag tag = new Tag(colour, Integer.parseInt(match.group("hits")));
            cache.put(mob.id(), new Cached(mob.lines(), line, tag));
            return tag;
        }
        cache.put(mob.id(), new Cached(mob.lines(), null, null));
        return null;
    }

    Entry remove(int id) {
        cache.remove(id);
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).mob.id() == id) return entries.remove(i);
        }
        return null;
    }

    Entry nearest() {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).mob.ownedByPlayer()) return entries.get(i);
        }
        return null;
    }

    boolean moved(List<Entry> drawn) {
        if (drawn.size() != entries.size()) return true;
        for (int i = 0; i < entries.size(); i++) {
            Entry before = drawn.get(i);
            Entry now = entries.get(i);
            if (before.mob.id() != now.mob.id() || !before.tag.colour.equals(now.tag.colour)
                    || before.mob.ownedByPlayer() != now.mob.ownedByPlayer()
                    || before.mob.box().isPresent() != now.mob.box().isPresent()
                    || before.mob.position().distanceTo(now.mob.position()) >= 0.25) return true;
        }
        return false;
    }

    static String title(String colour) {
        return Character.toUpperCase(colour.charAt(0)) + colour.substring(1) + " Jerry";
    }

    List<Shape> shapes(Vec3 feet, boolean outline, boolean line, boolean label, boolean beam) {
        var shapes = new ArrayList<Shape>();
        Entry nearest = nearest();
        for (Entry entry : entries) {
            Mob mob = entry.mob;
            int colour = entry.tag.argb();
            if (outline) mob.box().ifPresent(box -> shapes.add(new Shape.Outline(box, colour, false, false)));
            if (!mob.ownedByPlayer()) continue;
            if (beam && entry.tag.colour.equals("golden")) {
                // Shape.Beam always shows through walls, and a tall column would stand above them.
                shapes.add(new Shape.Outline(Box.around(mob.position(), .3, BEAM),
                        0x59000000 | colour & 0xFFFFFF, true, false));
            }
            if (entry != nearest) continue;
            if (line && feet != null) {
                Vec3 end = mob.box().map(Box::center).orElseGet(() -> mob.position().add(0, 0.5, 0));
                shapes.add(new Shape.Line(feet.add(0, 1, 0), end, colour, false));
            }
            if (label) shapes.add(new Shape.Label(mob.position().add(0, 1.2, 0), title(entry.tag.colour), colour, false, true));
        }
        return shapes;
    }
}
