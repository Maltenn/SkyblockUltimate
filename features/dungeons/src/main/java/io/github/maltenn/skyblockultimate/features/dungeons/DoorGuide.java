package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Door;
import io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind;
import io.github.maltenn.skyblockultimate.features.dungeons.KeyStands.KeyStand;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/** Immutable poll inputs. Identical snapshots can keep the previous draw list. */
record DoorGuide(List<Door> scanned, List<Door> mapped, List<KeyStand> stands, long wither, boolean blood,
                 Vec3 player, Options options, boolean done) {
    record Options(boolean doors, boolean keys, boolean labels, boolean line, long range,
                   String ready, String locked, String key) {}

    /** Every locked door, those from the map last. */
    List<Door> doors() {
        if (mapped.isEmpty()) return scanned;
        var all = new ArrayList<>(scanned);
        all.addAll(mapped);
        return all;
    }

    boolean ready(Kind kind) {
        return kind == Kind.WITHER ? wither > 0 : blood;
    }

    String step() {
        if (done) return "done";
        var doors = doors();
        if (blood && doors.stream().anyMatch(d -> d.kind() == Kind.BLOOD)) return "open_blood_door";
        if (wither > 0 && doors.stream().anyMatch(d -> d.kind() == Kind.WITHER)) return "open_wither_door";
        if (!stands.isEmpty()) return "pick_up_key";
        if (!doors.isEmpty() && wither == 0 && !blood) return "find_key";
        return "explore";
    }

    List<Shape> shapes() {
        if (done) return List.of();
        var shapes = new ArrayList<Shape>();
        var doors = doors();
        int ready = color(options.ready(), DoorKeys.COLOR_READY.defaultValue());
        int locked = color(options.locked(), DoorKeys.COLOR_LOCKED.defaultValue());
        if (options.doors()) {
            for (Door door : doors) {
                boolean open = ready(door.kind());
                int argb = open ? ready : locked;
                Box box = door.box().grow(0.02);
                shapes.add(new Shape.Outline(box, 0x40000000 | (argb & 0xffffff), true, true));
                boolean map = mapped.contains(door);
                // Only the faint box for a door from the map: nobody has seen its blocks yet.
                if (!map) shapes.add(new Shape.Outline(box, argb, false, true));
                if (options.labels()) {
                    Vec3 center = door.box().center();
                    Vec3 above = new Vec3(center.x(), door.box().max().y() + 0.6, center.z());
                    String prefix = door.kind() == Kind.BLOOD ? "Blood · " : "";
                    shapes.add(new Shape.Label(above, prefix + (open ? "Open" : "Need key") + (map ? " · map" : ""), argb, true, true));
                }
            }
        }
        if (options.keys()) {
            int key = color(options.key(), DoorKeys.COLOR_KEY.defaultValue());
            for (KeyStand stand : stands) {
                Box box = Box.around(stand.position(), 0.6, 1.0).grow(0.1);
                shapes.add(new Shape.Outline(box, key, false, false));
                String name = stand.kind() == Kind.WITHER ? "Wither Key" : "Blood Key";
                shapes.add(new Shape.Label(stand.position().add(0, 1.3, 0), name, key, false, false));
            }
        }
        if (options.line()) {
            doors.stream().filter(d -> ready(d.kind())).min(DoorBook.byDistance(player))
                    .map(d -> d.box().center()).filter(to -> player.distanceTo(to) <= options.range())
                    .ifPresent(to -> shapes.add(new Shape.Line(player.add(0, 1, 0), to, ready, true)));
        }
        return List.copyOf(shapes);
    }

    private static int color(String text, String fallback) {
        if (text.length() != 6 || !text.chars().allMatch(HexFormat::isHexDigit)) text = fallback;
        return 0xff000000 | Integer.parseInt(text, 16);
    }
}
