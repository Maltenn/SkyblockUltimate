package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Tracker labels are key-addressed, so keep a bounded index on the same profile. */
final class MetalSpots {
    private static final int LIMIT = 200;
    // Private tracker serialization, never matched against game text.
    private static final Pattern KEY = Pattern.compile("(Diamond|Gold|Emerald|Lapis)\\|(-?\\d{1,4}),(-?\\d{1,4}),(-?\\d{1,4})");
    private final Tracker tracker;

    MetalSpots(Tracker tracker) {
        this.tracker = tracker;
    }

    record Anchor(String gem, Vec3 block) {}

    static final String PATH = "/data/mining/metal_chests.csv";
    /** From each Keeper to the centre of the Mines of Divan, and from there to the places a chest can be. */
    private static final Map<String, Vec3> KEEPERS = new HashMap<>();
    private static final List<Vec3> CHESTS = new ArrayList<>();
    private static final int INVALID = load();

    static int invalidRows() { return INVALID; }

    static int bundled() { return CHESTS.size(); }

    private static int load() {
        int errors = 0;
        try (var input = MetalSpots.class.getResourceAsStream(PATH)) {
            if (input == null) return 1;
            for (String row : new String(input.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (row.isBlank() || row.startsWith("#") || row.equals("what,x,y,z,note")) continue;
                String[] f = row.split(",", -1);
                try {
                    Vec3 offset = new Vec3(Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]));
                    if (f[0].equals("chest")) CHESTS.add(offset);
                    else KEEPERS.put(f[0], offset);
                } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException ignored) {
                    errors++;
                }
            }
        } catch (IOException ignored) {
            errors++;
        }
        return errors;
    }

    /** The centre every Keeper in view agrees on. Null without one, or when they do not agree. */
    static Vec3 centre(List<NameTag> tags) {
        Vec3 centre = null;
        for (NameTag tag : tags) {
            var keeper = MiningPatterns.KEEPER.compiled().matcher(tag.text().strip());
            if (!keeper.matches()) continue;
            Vec3 way = KEEPERS.get(keeper.group("gem"));
            if (way == null) continue;
            Vec3 p = tag.position();
            Vec3 found = new Vec3(Math.floor(p.x()) + way.x(), Math.floor(p.y()) + way.y(), Math.floor(p.z()) + way.z());
            if (centre != null && !centre.equals(found)) return null;
            centre = found;
        }
        return centre;
    }

    /** The player's own finds first, then the bundled places that are not one of them. */
    static List<Vec3> with(List<Vec3> own, Vec3 centre) {
        if (centre == null) return own;
        List<Vec3> places = new ArrayList<>();
        for (Vec3 chest : CHESTS) {
            places.add(centre.add(chest.x(), chest.y() + MetalSolver.REFERENCE_ABOVE_CHEST, chest.z()));
        }
        // A find replaces one place only: two chests can be a block apart.
        for (Vec3 find : own) {
            places.stream().filter(p -> p.distanceTo(find) < 2)
                    .min(Comparator.comparingDouble(find::distanceTo)).ifPresent(places::remove);
        }
        places.addAll(0, own);
        return places;
    }

    static Anchor nearest(List<Mob> mobs, Vec3 feet) {
        Anchor result = null;
        double closest = Double.POSITIVE_INFINITY;
        for (Mob mob : mobs) {
            var keeper = MiningPatterns.KEEPER.compiled().matcher(mob.name());
            if (!keeper.matches()) continue;
            Vec3 p = mob.position();
            double distance = p.distanceTo(feet);
            if (distance >= closest) continue;
            closest = distance;
            result = new Anchor(keeper.group("gem"),
                    new Vec3(Math.floor(p.x()), Math.floor(p.y()), Math.floor(p.z())));
        }
        return result;
    }

    private int count(String key) {
        try {
            return Math.max(0, Integer.parseInt(tracker.label(key).orElse("0")));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private Set<String> keys() {
        Set<String> keys = new LinkedHashSet<>();
        for (String key : tracker.label("spots").orElse("").split(";", LIMIT + 1)) {
            if (KEY.matcher(key).matches() && count(key) > 0) keys.add(key);
            if (keys.size() == LIMIT) break;
        }
        return keys;
    }

    void learn(Anchor anchor, Vec3 chest) {
        Vec3 p = anchor.block;
        String key = anchor.gem + "|" + (int) (chest.x() - p.x()) + "," + (int) (chest.y() - p.y())
                + "," + (int) (chest.z() - p.z());
        Set<String> keys = keys();
        if (!keys.contains(key) && keys.size() >= LIMIT) return;
        if (keys.add(key)) tracker.setLabel("spots", String.join(";", keys));
        tracker.setLabel(key, Integer.toString(Math.min(Integer.MAX_VALUE - 1, count(key)) + 1));
    }

    List<Vec3> targets(Anchor anchor) {
        List<Vec3> targets = new ArrayList<>();
        for (String key : keys()) {
            var m = KEY.matcher(key);
            if (m.matches() && anchor.gem.equals(m.group(1))) {
                targets.add(anchor.block.add(Integer.parseInt(m.group(2)),
                        Integer.parseInt(m.group(3)) + MetalSolver.REFERENCE_ABOVE_CHEST,
                        Integer.parseInt(m.group(4))));
            }
        }
        return targets;
    }
}
