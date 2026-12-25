package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Critters without a name tag until you find them, by the body or item the game draws for them. Each lives in one
 * biome, and only there does its body mean the critter.
 */
final class SafariCamouflage {
    /** What gives a critter away to the eye: a head with this skin, a green shulker or its box, a bat. */
    enum Kind {
        ROCKMITE("Rockmite", SafariCritter.Biome.CAVERN, Set.of(),
                Set.of("texture:5dbaab74d1acd0abe9d04abe9928725de5d4495fcb63b647228caf6944c20800")),
        HIDEONFLOOR("Hideonfloor", SafariCritter.Biome.FOREST, Set.of("minecraft:shulker"), Set.of("minecraft:green_shulker_box")),
        BLOODBAT("Bloodbat", SafariCritter.Biome.HAUNTED, Set.of("minecraft:bat"), Set.of());

        final String critter;
        private final SafariCritter.Biome biome;
        private final Set<String> bodies, items;

        Kind(String critter, SafariCritter.Biome biome, Set<String> bodies, Set<String> items) {
            this.critter = critter;
            this.biome = biome;
            this.bodies = bodies;
            this.items = items;
        }

        static Kind in(SafariCritter.Biome biome) {
            for (var kind : values()) if (kind.biome == biome) return kind;
            return null;
        }
    }

    record Seen(String name, Box box) {}

    /** A body and an item this close are the same critter, and so is a tag above them. */
    private static final double SAME = 1.5, TAGGED = 3;

    private final Mobs mobs;
    private Kind kind;
    private List<Subscription> watches = List.of();
    private Map<Integer, Vec3> before = Map.of();
    private List<Seen> seen = List.of();

    SafariCamouflage(Mobs mobs) { this.mobs = mobs; }

    /** Looks for this kind, or for none with null. */
    void look(Kind next) {
        if (next == kind) return;
        close();
        kind = next;
        if (next == null) return;
        var open = new ArrayList<Subscription>();
        if (!next.bodies.isEmpty()) open.add(mobs.watchBodies(next.bodies));
        if (!next.items.isEmpty()) open.add(mobs.watchShown(next.items));
        watches = open;
    }

    void close() {
        watches.forEach(Subscription::close);
        watches = List.of();
        kind = null;
        before = Map.of();
        seen = List.of();
    }

    /** After each read of the mobs. One with its name tag showing is left to the tag's mark. */
    boolean read(List<SafariSight.Tag> tags) {
        if (kind == null) return false;
        var found = new ArrayList<Seen>();
        for (var body : mobs.bodies()) {
            if (!kind.bodies.contains(body.type()) || kind == Kind.HIDEONFLOOR && !body.variant().equals("green")) continue;
            add(found, body.box(), tags);
        }
        var places = new HashMap<Integer, Vec3>();
        for (var item : mobs.shownItems()) {
            if (!kind.items.contains(item.item())) continue;
            places.put(item.id(), item.position());
            // A mound at rest is the disguise. One that moves is the critter on its way, with its name above it.
            if (kind == Kind.ROCKMITE && !item.position().equals(before.get(item.id()))) continue;
            add(found, Box.around(item.position().add(0, -.5, 0), 1, 1), tags);
        }
        before = places;
        if (found.equals(seen)) return false;
        seen = List.copyOf(found);
        return true;
    }

    private void add(List<Seen> found, Box box, List<SafariSight.Tag> tags) {
        Vec3 at = box.center();
        for (var other : found) if (other.box.center().distanceTo(at) <= SAME) return;
        for (var tag : tags) {
            if (tag.name().equalsIgnoreCase(kind.critter) && tag.position().distanceTo(at) <= TAGGED) return;
        }
        // A little larger than the body, or the two surfaces flicker.
        found.add(new Seen(kind.critter, box.grow(.03)));
    }

    List<Seen> seen() { return seen; }
}
