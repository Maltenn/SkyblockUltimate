package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

final class GuideLineInput {
    sealed interface Request {}
    record Off() implements Request {}
    record Status() implements Request {}
    record Problem(String message) implements Request {}
    record Target(int x, OptionalInt y, int z, String name) implements Request {
        String coordinates() {
            return x + " " + (y.isPresent() ? y.getAsInt() + " " : "") + z;
        }

        String label() {
            return name.isBlank() ? coordinates() : name;
        }
    }

    record Resolution(Request request, String source) {}

    static Request parse(String text, Optional<Vec3> feet, List<Waypoint> saved) {
        return resolve(text, feet, saved).request();
    }

    static Resolution resolve(String text, Optional<Vec3> feet, List<Waypoint> saved) {
        String input = text.strip();
        Request request = command(input, feet);
        if (request != null) return new Resolution(request, "command");
        for (Waypoint w : saved) {
            if (w.name().equalsIgnoreCase(input)) {
                return new Resolution(checked(w.x(), OptionalInt.of(w.y()), w.z(), w.name()), "waypoint");
            }
        }
        return new Resolution(new Problem("No waypoint called \""
                + ShareFill.clip(input, 24) + "\" here. Try /sbu line 100 70 -50"), "command");
    }

    private static Request command(String input, Optional<Vec3> feet) {
        if (input.isEmpty()) return new Status();
        if (input.equalsIgnoreCase("off") || input.equalsIgnoreCase("stop")
                || input.equalsIgnoreCase("clear")) return new Off();
        String[] parts = input.split("[,\\s]+", 4);
        if (parts.length >= 2 && number(parts[0]) && number(parts[1])) {
            int axes = parts.length >= 3 && number(parts[2]) ? 3 : 2;
            for (int i = 0; i < axes; i++) {
                if (parts[i].startsWith("~") && feet.isEmpty()) return new Problem("Position unknown, try again");
            }
            Vec3 origin = feet.orElse(new Vec3(0, 0, 0));
            int x = block(parts[0], origin.x());
            OptionalInt y = axes == 3 ? OptionalInt.of(block(parts[1], origin.y())) : OptionalInt.empty();
            int z = block(parts[axes - 1], origin.z());
            if (axes == 2 && parts.length > 3) parts = input.split("[,\\s]+", 3);
            String name = parts.length > axes ? parts[axes].strip() : "";
            return checked(x, y, z, name.substring(0, Math.min(24, name.length())));
        }
        return new CoordinateParser(true).parse(input)
                .map(p -> new Target(p.x(), OptionalInt.of(p.y()), p.z(), p.note())).orElse(null);
    }

    private static boolean number(String token) {
        return token.equals("~") || token.matches("~?[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)");
    }

    private static int block(String token, double origin) {
        if (token.equals("~")) return (int) Math.floor(origin);
        boolean relative = token.startsWith("~");
        double offset = Double.parseDouble(relative ? token.substring(1) : token);
        return (int) Math.floor(offset + (relative ? Math.floor(origin) : 0));
    }

    private static Request checked(int x, OptionalInt y, int z, String name) {
        int limit = CoordinateParser.MAX_HORIZONTAL;
        if (x < -limit || x > limit || z < -limit || z > limit || y.orElse(0) < -64 || y.orElse(0) > 319) {
            return new Problem("Those coordinates are outside the world");
        }
        return new Target(x, y, z, name);
    }
}
