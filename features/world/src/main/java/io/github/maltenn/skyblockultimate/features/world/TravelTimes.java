package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.LinkedHashMap;
import java.util.Map;

/** Flight and warp defaults, bounds and mature steps from SBO TravelTime.kt. */
final class TravelTimes {
    static final double START = 1.02;
    private record Estimate(double value, int count) {
        Estimate update(double error, double step, double low, double high) {
            double delta = Math.signum(error) * (count < 10 ? .1 : step);
            return new Estimate(Math.clamp(value + delta, low, high), count + 1);
        }
    }

    /** Flat ground unless told otherwise. */
    private HubTerrain terrain = HubTerrain.NONE;
    private Estimate flight = new Estimate(1, 0);
    private final Map<String, Estimate> warps = new LinkedHashMap<>();

    TravelTimes over(HubTerrain ground) {
        terrain = ground;
        return this;
    }

    double rate() { return .0061 * flight.value; }
    int flights() { return flight.count; }
    long trips() {
        long total = flights();
        for (Estimate warp : warps.values()) total += warp.count;
        return total;
    }

    double extra(String id) {
        Estimate known = warps.get(id);
        if (known != null) return known.value;
        return switch (id) {
            case "hub" -> .43;
            case "castle" -> .79;
            case "wizard", "wizard_tower" -> 1.43;
            default -> 1;
        };
    }

    double fly(Vec3 from, Vec3 to, boolean ignoreHeight) {
        return START + rate() * WarpPlanner.distance(from, to, ignoreHeight) + detour(from, to);
    }

    /** What the ground in between adds, at this player's speed. */
    double detour(Vec3 from, Vec3 to) {
        return flight.value * terrain.detour(from, to);
    }

    double warp(String id, Vec3 landing, Vec3 to) {
        return extra(id) + fly(landing, to, true);
    }

    boolean learnFly(double seconds, Vec3 from, Vec3 to) {
        if (WarpPlanner.distance(from, to, true) < 40) return false;
        flight = flight.update(seconds - fly(from, to, true), .02, .5, 3);
        return true;
    }

    void learnWarp(String id, double seconds, Vec3 landing, Vec3 to) {
        Estimate old = warps.getOrDefault(id, new Estimate(extra(id), 0));
        warps.put(id, old.update(seconds - warp(id, landing, to), .05, 0, 2.5));
    }

    String encode() {
        var out = new StringBuilder("fly ").append(flight.value).append(' ').append(flight.count);
        warps.forEach((id, e) -> out.append(';').append(id).append(' ').append(e.value).append(' ').append(e.count));
        return out.toString();
    }

    static TravelTimes decode(String encoded) {
        var times = new TravelTimes();
        for (String row : encoded.split(";")) {
            String[] fields = row.trim().split(" ");
            if (fields.length != 3) continue;
            try {
                double value = Double.parseDouble(fields[1]);
                int count = Integer.parseInt(fields[2]);
                if (!Double.isFinite(value) || count < 0 || count == Integer.MAX_VALUE) continue;
                if (fields[0].equals("fly")) {
                    if (value >= .5 && value <= 3) times.flight = new Estimate(value, count);
                } else if (value >= 0 && value <= 2.5 && fields[0].chars().allMatch(c -> c == '_' || Character.isLetterOrDigit(c))) {
                    times.warps.put(fields[0], new Estimate(value, count));
                }
            } catch (NumberFormatException ignored) {
                // Keep independent estimates even when one record was damaged.
            }
        }
        return times;
    }
}
