package io.github.maltenn.skyblockultimate.core.walk;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.walk.WalkTape.Step;
import io.github.maltenn.skyblockultimate.core.walk.WalkTape.Stretch;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** The stops that come with the mod, and the file a route is recorded into: one per island, all its stretches. */
public final class WalkFile {
    private static final int FORMAT = 1;

    private WalkFile() {}

    /** The place to begin, then the souls in order, as the middles of their blocks. The first is at foot height. */
    public static List<Vec3> stops(String island) throws IOException {
        try (var in = WalkFile.class.getResourceAsStream("/skyblockultimate/walk/" + island + ".tsv")) {
            if (in == null) throw new IOException("No route for " + island);
            List<Vec3> stops = new ArrayList<>();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] at = line.split("\t");
                stops.add(new Vec3(Integer.parseInt(at[0]) + .5, Integer.parseInt(at[1]) + (stops.isEmpty() ? 0 : .5),
                        Integer.parseInt(at[2]) + .5));
            }
            return List.copyOf(stops);
        }
    }

    /** @param game Minecraft's version, @param mod ours */
    public static byte[] write(String island, String game, String mod, Collection<Stretch> stretches) {
        var root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("island", island);
        root.addProperty("minecraft", game);
        root.addProperty("mod", mod);
        root.addProperty("steps", "tick, x, y, z in hundredths of a block, yaw, pitch in tenths of a degree, "
                + "1 on ground + 2 sneaking + 4 in water + 8 nothing below + 16 on a ladder");
        var all = new JsonArray();
        for (Stretch stretch : stretches) {
            var each = new JsonObject();
            each.addProperty("number", stretch.number());
            each.add("from", place(stretch.from()));
            each.add("to", place(stretch.to()));
            each.addProperty("speed", stretch.speed());
            var steps = new JsonArray();
            for (Step s : stretch.steps()) {
                var step = new JsonArray();
                for (int part : new int[] {s.tick(), s.x(), s.y(), s.z(), s.yaw(), s.pitch(), s.flags()}) step.add(part);
                steps.add(step);
            }
            each.add("steps", steps);
            all.add(each);
        }
        root.add("stretches", all);
        return root.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Throws an unchecked exception for anything that is not such a file. */
    public static List<Stretch> read(byte[] content) {
        var root = JsonParser.parseString(new String(content, StandardCharsets.UTF_8)).getAsJsonObject();
        if (root.get("format").getAsInt() != FORMAT) throw new IllegalArgumentException("Another format");
        List<Stretch> all = new ArrayList<>();
        for (var element : root.getAsJsonArray("stretches")) {
            var each = element.getAsJsonObject();
            List<Step> steps = new ArrayList<>();
            for (var part : each.getAsJsonArray("steps")) {
                var s = part.getAsJsonArray();
                steps.add(new Step(s.get(0).getAsInt(), s.get(1).getAsInt(), s.get(2).getAsInt(), s.get(3).getAsInt(),
                        s.get(4).getAsInt(), s.get(5).getAsInt(), s.get(6).getAsInt()));
            }
            all.add(new Stretch(each.get("number").getAsInt(), place(each.getAsJsonArray("from")),
                    place(each.getAsJsonArray("to")), each.get("speed").getAsInt(), steps));
        }
        return all;
    }

    private static JsonArray place(Vec3 at) {
        var out = new JsonArray();
        out.add(at.x());
        out.add(at.y());
        out.add(at.z());
        return out;
    }

    private static Vec3 place(JsonArray at) {
        return new Vec3(at.get(0).getAsDouble(), at.get(1).getAsDouble(), at.get(2).getAsDouble());
    }
}
