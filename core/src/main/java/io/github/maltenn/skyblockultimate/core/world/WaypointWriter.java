package io.github.maltenn.skyblockultimate.core.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Group;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Point;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.function.Function;

/** Build only the fields understood by the receiving format. */
final class WaypointWriter {
    private WaypointWriter() {}

    static JsonObject sbu(List<Group> groups) {
        var root = new JsonObject();
        root.addProperty("v", 1);
        var array = new JsonArray();
        for (Group group : groups) {
            var entry = header(group, Function.identity());
            entry.addProperty("ordered", group.ordered());
            var points = new JsonArray();
            for (Point p : group.points()) {
                var point = xyz(p);
                point.addProperty("name", p.name());
                point.addProperty("color", String.format(Locale.ROOT, "%08X", p.argb()));
                if (p.mark() != null) {
                    point.addProperty("mark", p.mark().name().toLowerCase(Locale.ROOT));
                }
                if (!p.shown()) point.addProperty("hidden", true);
                points.add(point);
            }
            entry.add("points", points);
            array.add(entry);
        }
        root.add("groups", array);
        return root;
    }

    static JsonArray skyblocker(List<Group> groups, IslandNames islands) {
        var array = new JsonArray();
        for (Group group : groups) {
            var entry = header(group, islands::foreign);
            entry.addProperty("ordered", group.ordered());
            var points = new JsonArray();
            for (Point p : group.points()) {
                var point = new JsonObject();
                var pos = new JsonArray();
                pos.add(p.x());
                pos.add(p.y());
                pos.add(p.z());
                point.add("pos", pos);
                point.addProperty("name", p.name());
                var color = new JsonArray();
                for (int shift = 16; shift >= 0; shift -= 8) color.add(channel(p, shift));
                point.add("colorComponents", color);
                point.addProperty("alpha", (p.argb() >>> 24) / 255f);
                point.addProperty("shouldRender", p.shown());
                points.add(point);
            }
            entry.add("waypoints", points);
            array.add(entry);
        }
        return array;
    }

    static JsonObject skytils(List<Group> groups, IslandNames islands) {
        var root = new JsonObject();
        var array = new JsonArray();
        for (Group group : groups) {
            var entry = header(group, islands::foreign);
            var points = new JsonArray();
            for (Point p : group.points()) {
                var point = xyz(p);
                point.addProperty("name", group.ordered() ? Integer.toString(points.size() + 1) : p.name());
                point.addProperty("enabled", p.shown());
                point.addProperty("color", p.argb());
                points.add(point);
            }
            entry.add("waypoints", points);
            array.add(entry);
        }
        root.add("categories", array);
        return root;
    }

    static JsonArray coleweight(List<Group> groups) {
        var array = new JsonArray();
        for (Group group : groups) {
            for (Point p : group.points()) {
                var point = xyz(p);
                point.addProperty("r", channel(p, 16));
                point.addProperty("g", channel(p, 8));
                point.addProperty("b", channel(p, 0));
                var options = new JsonObject();
                options.addProperty("name", Integer.toString(array.size() + 1));
                point.add("options", options);
                array.add(point);
            }
        }
        return array;
    }

    static String text(List<Group> groups) {
        var lines = new StringJoiner("\n");
        for (Group group : groups) {
            for (Point p : group.points()) {
                // The reader also splits at semicolons ("1 2 3;4 5 6"), so a name may not hold one.
                lines.add(p.x() + " " + p.y() + " " + p.z() + " " + p.name().replace(';', ','));
            }
        }
        return lines.toString();
    }

    private static JsonObject header(Group group, Function<String, String> map) {
        var obj = new JsonObject();
        obj.addProperty("name", group.name());
        group.island().ifPresent(id -> obj.addProperty("island", map.apply(id)));
        return obj;
    }

    private static JsonObject xyz(Point p) {
        var point = new JsonObject();
        point.addProperty("x", p.x());
        point.addProperty("y", p.y());
        point.addProperty("z", p.z());
        return point;
    }

    private static float channel(Point p, int shift) {
        return ((p.argb() >>> shift) & 255) / 255f;
    }
}
