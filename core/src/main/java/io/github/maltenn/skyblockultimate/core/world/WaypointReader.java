package io.github.maltenn.skyblockultimate.core.world;

import static io.github.maltenn.skyblockultimate.core.world.WaypointFormat.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.world.WaypointCodec.Read;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Group;
import io.github.maltenn.skyblockultimate.core.world.WaypointSet.Point;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** Per-read state. Counts include disabled points and empty groups. */
final class WaypointReader {
    private static final int MIN_ALPHA = 0x1A;
    static final int DEFAULT = 0xFF7AA2F7;
    private static final String NUMBER = "([+-]?\\d++(?:\\.\\d++)?)";
    private static final String SEP = "(?:\\s*+,\\s*+|\\s++)";
    private static final String LABEL = "(?:\\s++(.*))?";
    private static final Pattern XYZ = Pattern.compile(NUMBER + SEP + NUMBER + SEP + NUMBER + LABEL);
    private static final Pattern CHAT = Pattern.compile("(?i)x\\s*:\\s*" + NUMBER + "\\s*,\\s*y\\s*:\\s*"
            + NUMBER + "\\s*,\\s*z\\s*:\\s*" + NUMBER + LABEL);

    private final IslandNames islands;
    private final List<Group> groups = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();
    private int count;
    private int disabled;

    WaypointReader(IslandNames islands) {
        this.islands = islands;
    }

    private Read.Ok finish(String label) {
        if (disabled > 0) notes.add(disabled + (disabled == 1 ? " disabled point stays" : " disabled points stay") + " hidden");
        return new Read.Ok(label, groups, notes);
    }

    Read.Ok sbu(JsonObject root) {
        if (!"1".equals(root.get("v").toString())) throw new IllegalArgumentException("made by a newer version");
        categories(root.getAsJsonArray("groups"), SBU);
        return finish("sbu");
    }

    Read.Ok skyblocker(JsonElement root, boolean old) {
        if (old) {
            JsonObject routes = root.getAsJsonObject();
            checkGroups(routes.size());
            routes.entrySet().forEach(entry -> group(entry.getValue().getAsJsonObject(), entry.getKey(), SKYBLOCKER, true));
        } else {
            categories(root.getAsJsonArray(), SKYBLOCKER);
        }
        return finish(old ? "skyblocker (old ordered)" : "skyblocker");
    }

    Read.Ok skytils(JsonElement root) {
        if (root.isJsonArray()) {
            points(root.getAsJsonArray(), "Imported", Optional.empty(), SKYTILS, false, false);
        } else {
            categories(root.getAsJsonObject().getAsJsonArray("categories"), SKYTILS);
        }
        return finish("skytils");
    }

    Read.Ok coleweight(JsonArray array) {
        points(array, "Coleweight", Optional.empty(), COLEWEIGHT, true, false);
        return finish("coleweight");
    }

    private static void checkGroups(int size) {
        if (size > 64) throw new IllegalArgumentException("maximum 64 groups");
    }

    private void categories(JsonArray array, WaypointFormat format) {
        checkGroups(array.size());
        for (var entry : array) group(entry.getAsJsonObject(), "Imported", format, false);
    }

    private void group(JsonObject obj, String fallback, WaypointFormat format, boolean old) {
        String name = clean(label(obj), 28);
        if (name.isEmpty()) name = clean(fallback, 28);
        if (name.isEmpty()) name = "Imported";
        Optional<String> island = Optional.empty();
        if (!old && obj.has("island") && !obj.get("island").isJsonNull()) {
            String id = clean(obj.get("island").getAsString(), 64);
            if (!id.isEmpty()) {
                if (format == SBU && !id.matches("[a-z][a-z0-9_]*(?:/[A-Z0-9_]{1,16})?")) {
                    throw new IllegalArgumentException("invalid island id");
                }
                island = format == SBU ? Optional.of(id) : islands.ours(id);
                if (island.isEmpty()) notes.add(name + ": unknown island, using current island");
            }
        }
        boolean ordered = old || format != SKYTILS && obj.has("ordered") && obj.get("ordered").getAsBoolean();
        points(obj.getAsJsonArray(format == SBU ? "points" : "waypoints"), name, island, format, ordered,
                old && off(obj, "enabled"));
    }

    private void points(JsonArray array, String name, Optional<String> island, WaypointFormat format,
            boolean ordered, boolean hidden) {
        if (array.isEmpty()) {
            notes.add("Skipped empty group " + name);
            return;
        }
        if (count + array.size() > 1000) throw new IllegalArgumentException("maximum 1000 points");
        var points = new ArrayList<Point>();
        int skipped = 0;
        for (var element : array) {
            count++;
            try {
                JsonObject obj = element.getAsJsonObject();
                if (format == SKYTILS && !obj.has("name")) throw new IllegalArgumentException();
                boolean off = hidden || format == SKYBLOCKER && off(obj, "shouldRender") || format == SKYTILS && off(obj, "enabled")
                        || format == SBU && obj.has("hidden") && obj.get("hidden").getAsBoolean();
                if (off) skipped++;
                String label = switch (format) {
                    case SKYBLOCKER -> component(obj.get("name"));
                    case COLEWEIGHT -> obj.has("options") ? label(obj.getAsJsonObject("options")) : "";
                    default -> label(obj);
                };
                JsonArray pos = format == SKYBLOCKER ? obj.getAsJsonArray("pos") : null;
                if (format == SKYBLOCKER && pos.size() != 3) throw new IllegalArgumentException();
                boolean integer = format == SBU || format == SKYBLOCKER;
                int x = coordinate(pos == null ? obj.get("x") : pos.get(0), false, integer);
                int y = coordinate(pos == null ? obj.get("y") : pos.get(1), true, integer);
                int z = coordinate(pos == null ? obj.get("z") : pos.get(2), false, integer);
                points.add(new Point(pointName(label, ordered, points.size() + 1), x, y, z, color(obj, format),
                        format == SBU ? mark(obj) : null, !off));
            } catch (RuntimeException ex) {
                throw new IllegalArgumentException("invalid point " + count);
            }
        }
        // A group that is off as a whole was still shared to be used. Importing it must show something.
        if (skipped == points.size()) points.replaceAll(p -> new Point(p.name(), p.x(), p.y(), p.z(), p.argb(), p.mark(), true));
        else disabled += skipped;
        groups.add(new Group(name, island, ordered || format == SKYTILS && numbered(points), points));
    }

    /** Always named in our own exports that carry one. A newer mark shows in full instead of losing the place. */
    private static Waypoint.Mark mark(JsonObject obj) {
        if (!obj.has("mark")) return null;
        for (var mark : Waypoint.Mark.values()) {
            if (mark.name().equalsIgnoreCase(obj.get("mark").getAsString())) return mark;
        }
        return Waypoint.Mark.FULL;
    }

    private static boolean off(JsonObject obj, String key) {
        return obj.has(key) && !obj.get(key).getAsBoolean();
    }

    private static boolean numbered(List<Point> points) {
        var seen = new HashSet<String>();
        for (Point p : points) {
            if (!p.name().matches("0*[1-9][0-9]*") || !seen.add(p.name().replaceFirst("^0+", ""))) return false;
        }
        return true;
    }

    private static String label(JsonObject obj) {
        if (!obj.has("name")) return "";
        var value = obj.getAsJsonPrimitive("name");
        if (value.isBoolean()) throw new IllegalArgumentException("invalid name");
        return value.getAsString();
    }

    private static String clean(String name, int limit) {
        return WaypointSet.cut(name.replaceAll("(?s)§.|\\p{Cc}", "").strip(), limit);
    }

    private static String pointName(String label, boolean ordered, int index) {
        String name = clean(label, 32);
        return name.isEmpty() ? (ordered ? "" : "Point ") + index : name;
    }

    private static String component(JsonElement element) {
        var text = new StringBuilder();
        if (element != null) append(element, text, 1);
        return text.toString();
    }

    private static void append(JsonElement element, StringBuilder text, int depth) {
        if (depth > 8 || text.length() >= 256) return;
        if (element.isJsonPrimitive()) {
            String part = element.getAsString();
            text.append(part, 0, Math.min(part.length(), 256 - text.length()));
        } else {
            var obj = element.getAsJsonObject();
            if (obj.has("text")) append(obj.get("text"), text, depth + 1);
            if (obj.has("extra")) {
                for (var child : obj.getAsJsonArray("extra")) {
                    if (text.length() >= 256) break;
                    append(child, text, depth + 1);
                }
            }
        }
    }

    private static double number(JsonElement element) {
        if (!element.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException();
        double n = element.getAsDouble();
        if (!Double.isFinite(n)) throw new IllegalArgumentException();
        return n;
    }

    private static int coordinate(JsonElement element, boolean vertical, boolean integer) {
        double value = number(element);
        if (integer && value != Math.floor(value)) throw new IllegalArgumentException();
        return block(value, vertical);
    }

    private static int block(double value, boolean vertical) {
        if (!(value >= (vertical ? -2048 : -30000000) && value <= (vertical ? 4096 : 30000000))) {
            throw new IllegalArgumentException();
        }
        return (int) Math.floor(value);
    }

    private static int channel(JsonElement value) {
        double n = number(value);
        if (n < 0 || n > 1) throw new IllegalArgumentException();
        return (int) Math.round(n * 255);
    }

    private static int color(JsonObject obj, WaypointFormat format) {
        int rgb = DEFAULT;
        if (format == SBU && obj.has("color")) {
            String hex = obj.get("color").getAsString();
            if (!hex.matches("[a-fA-F0-9]{8}")) throw new IllegalArgumentException();
            int argb = Integer.parseUnsignedInt(hex, 16);
            // The opacity is part of the marker, unless nobody could see it.
            if (argb >>> 24 >= MIN_ALPHA) return argb;
            rgb = argb;
        } else if (format == SKYTILS && obj.has("color")) {
            double value = number(obj.get("color"));
            if (value != Math.floor(value) || value < Integer.MIN_VALUE || value > 0xffffffffL) {
                throw new IllegalArgumentException();
            }
            rgb = (int) (long) value;
        } else if (format == SKYBLOCKER && obj.has("colorComponents")) {
            JsonArray c = obj.getAsJsonArray("colorComponents");
            if (c.size() != 3) throw new IllegalArgumentException();
            rgb = channel(c.get(0)) << 16 | channel(c.get(1)) << 8 | channel(c.get(2));
        } else if (format == COLEWEIGHT) {
            int shift = 16;
            for (String key : List.of("r", "g", "b")) {
                if (obj.has(key)) rgb = (rgb & ~(255 << shift)) | channel(obj.get(key)) << shift;
                shift -= 8;
            }
        }
        return 0xff000000 | rgb;
    }

    Read.Ok text(String input) {
        var points = new ArrayList<Point>();
        int line = 0;
        for (String part : input.split("\\R|;")) {
            line++;
            String row = part.strip();
            if (row.isEmpty()) continue;
            if (points.size() >= 1000) throw new IllegalArgumentException("maximum 1000 points");
            var m = XYZ.matcher(row);
            if (!m.matches()) m = CHAT.matcher(row);
            if (!m.matches()) throw new IllegalArgumentException("line " + line + " is not a coordinate");
            try {
                String name = pointName(m.group(4) == null ? "" : m.group(4), false, points.size() + 1);
                points.add(new Point(name, block(Double.parseDouble(m.group(1)), false),
                        block(Double.parseDouble(m.group(2)), true), block(Double.parseDouble(m.group(3)), false), DEFAULT));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("invalid point " + (points.size() + 1));
            }
        }
        if (points.isEmpty()) throw new IllegalArgumentException("no coordinates");
        groups.add(new Group("Imported", Optional.empty(), numbered(points), points));
        return finish("text");
    }
}
