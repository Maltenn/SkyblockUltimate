package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * A pack of dungeon waypoints as Odin saves it (a JSON file) or copies it (that JSON, zipped, in Base64). It is a player's own
 * pack: we ship none, and never open a link. Blocks count from the same terracotta corner as ours, but heights are the world's.
 */
final class OdinPack {
    static final String NAME = "Odin";
    /** For the text, and again for what it unpacks to. A file of a few thousand waypoints is about a megabyte. */
    static final int LIMIT = 2 * 1024 * 1024;
    private static final int MARKS = 10_000;
    /** How Base64 of zipped text begins. */
    private static final String ZIPPED = "H4sI";

    /**
     * @param marks waiting for the height of their rooms, each block once
     * @param rooms names that no room of ours has, with their number of waypoints
     * @param kinds types we do not know, whose waypoints come as notes
     */
    record Read(List<RoomMark> marks, SortedMap<String, Integer> rooms, SortedMap<String, Integer> kinds, int damaged) {}

    private OdinPack() {}

    static boolean is(String text) { return text.startsWith("{") || text.startsWith(ZIPPED); }

    static Read read(String text) {
        if (!(json(text) instanceof Map<?, ?> rooms)) throw new IllegalArgumentException("Not an Odin waypoint pack");
        var marks = new LinkedHashMap<List<Object>, RoomMark>();
        var unknown = new TreeMap<String, Integer>();
        var kinds = new TreeMap<String, Integer>();
        int damaged = 0, count = 0;
        for (var entry : rooms.entrySet()) {
            String room = (String) entry.getKey();
            if (!(entry.getValue() instanceof List<?> points)) {
                damaged++;
                continue;
            }
            count += points.size();
            if (count > MARKS) throw new IllegalArgumentException("More than " + MARKS + " waypoints");
            if (points.isEmpty()) continue;
            if (!RoomMarkBook.ROOMS.contains(room)) {
                unknown.merge(name(room), points.size(), Integer::sum);
                continue;
            }
            for (var point : points) {
                try {
                    var found = new TreeSet<String>();
                    var mark = mark(room, (Map<?, ?>) point, found);
                    marks.putIfAbsent(List.of(room, mark.position()), mark);
                    found.forEach(kind -> kinds.merge(kind, 1, Integer::sum));
                } catch (IllegalArgumentException | ClassCastException | NullPointerException bad) {
                    damaged++;
                }
            }
        }
        if (count == 0) throw new IllegalArgumentException("No waypoints in this pack");
        return new Read(List.copyOf(marks.values()), unknown, kinds, damaged);
    }

    private static Object json(String text) {
        try {
            if (text.length() > LIMIT) throw new IOException();
            if (text.startsWith("{")) return JsonText.read(text);
            var bytes = Base64.getDecoder().decode(text.replaceAll("\\s", ""));
            try (var input = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
                byte[] raw = input.readNBytes(LIMIT + 1);
                if (raw.length > LIMIT) throw new IOException();
                return JsonText.read(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(raw)).toString());
            }
        } catch (IOException | IllegalArgumentException damaged) {
            throw new IllegalArgumentException("Damaged or oversized Odin pack");
        }
    }

    private static RoomMark mark(String room, Map<?, ?> point, Set<String> unknown) {
        // Files from before Minecraft dropped its scrambled names hold those.
        var block = point.get("blockPos") instanceof Map<?, ?> map ? map : point;
        int x = whole(block, "x", "field_11175"), y = whole(block, "y", "field_11174"), z = whole(block, "z", "field_11173");
        String type = point.get("type") instanceof String word ? word
                : Boolean.TRUE.equals(point.get("secret")) ? "SECRET" : "NONE";
        String title = point.get("title") instanceof String word ? word : "";
        String kind = switch (type) {
            case "NONE", "NORMAL" -> "mark";
            case "ETHERWARP" -> RoomMark.WARP;
            case "SECRET" -> secret(room, new Vec3(x, y, z));
            default -> {
                unknown.add(name(type));
                yield "mark";
            }
        };
        if (title.isBlank() && !unknown.isEmpty()) title = name(type);
        if (title.isBlank() && kind.equals("mark") && type.equals("SECRET")) title = "Secret";
        // A spot to land on keeps our small tile, which grows while sneaking.
        boolean warp = kind.equals(RoomMark.WARP);
        var look = new RoomMarkLook(color(point.get("color")), warp ? "" : Boolean.TRUE.equals(point.get("filled")) ? "box" : "edges",
                warp ? "" : size(point.get("aabb")));
        return new RoomMark(room, kind, x, y, z, title, 0, RoomMark.WAITING, look, NAME);
    }

    /** Odin does not say what a secret is. Our own list does, where it has one at this place. */
    private static String secret(String room, Vec3 block) {
        for (var place : RoomSecrets.ROOMS.getOrDefault(room, List.of())) {
            if (RoomMark.KINDS.contains(place.kind()) && (!place.kind().equals("chest") || place.y() == block.y())
                    && new Vec3(place.x(), place.y(), place.z()).distanceTo(block) <= RoomMarkBook.reach(place.kind())) return place.kind();
        }
        return "mark";
    }

    private static int whole(Map<?, ?> map, String key, String old) {
        double value = (Double) (map.containsKey(key) ? map.get(key) : map.get(old));
        if (value != Math.rint(value) || Math.abs(value) > 1000) throw new IllegalArgumentException("Not a block");
        return (int) value;
    }

    /** "#RRGGBBAA". How see-through it was is left out. */
    private static int color(Object code) {
        return code instanceof String hex && hex.matches("#?[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")
                ? RoomMarkLook.color(hex.replace("#", "").substring(0, 6)) : -1;
    }

    private static String size(Object box) {
        double most = 0;
        if (box instanceof Map<?, ?> map) for (String axis : List.of("X", "Y", "Z"))
            if (map.get("min" + axis) instanceof Double min && map.get("max" + axis) instanceof Double max) most = Math.max(most, max - min);
        return most == 0 ? "normal" : most <= .6 ? "small" : most >= 1.3 ? "large" : "normal";
    }

    /** Somebody else's word, made fit for a chat line. */
    private static String name(String text) {
        String clean = RoomMark.clean(text, 24);
        return clean.isEmpty() ? "?" : clean;
    }
}
