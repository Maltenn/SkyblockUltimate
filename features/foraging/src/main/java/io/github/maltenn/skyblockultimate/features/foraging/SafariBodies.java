package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.foraging.SafariCritter.Biome;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Critters the client draws without a name tag, told apart by their biome, what they look like and how they
 * move. The signs come from Skyblocker (LGPL-3.0-or-later), SafariGlowAdder.java.
 */
final class SafariBodies {
    /** The skin of the mound a Rockmite sits in. */
    static final String MOUND = "texture:5dbaab74d1acd0abe9d04abe9928725de5d4495fcb63b647228caf6944c20800";
    static final String NEST = "minecraft:bee_nest";
    private static final String GREEN_BOX = "minecraft:green_shulker_box";
    /** Skins are Gimmiegolds and thrown capsules, purple boxes are Hideonwalls on the move. */
    private static final Set<String> NO_DUPLICO = Set.of("minecraft:player_head", "minecraft:purple_shulker_box",
            "minecraft:string", "CRITTER_CAPSULE", "MASTERFUL_CRITTER_CAPSULE");
    private static final int DUPLICO_GLIDE = 3;
    private static final int NESTS_WIDE = 32, NESTS_HIGH = 12;

    /** What one body is, at its feet. */
    record Body(int id, String name, String label, Vec3 position) {}

    private final Mobs mobs;
    private final List<Subscription> demand = new ArrayList<>();
    /** Nests already looked into on this Safari. */
    private final Set<Vec3> searched = new HashSet<>();
    private Biome watched;
    private boolean nestsWatched;

    SafariBodies(Mobs mobs) { this.mobs = mobs; }

    /** Asks only for what this biome can hold. */
    void watch(Biome biome, boolean nests) {
        nests &= biome == Biome.FOREST;
        if (biome == watched && nests == nestsWatched) return;
        release();
        watched = biome;
        nestsWatched = nests;
        if (biome == null) return;
        switch (biome) {
            case CAVERN -> demand.add(mobs.watchShown(Set.of(MOUND)));
            case FOREST -> {
                demand.add(mobs.watchShown(Set.of(GREEN_BOX)));
                demand.add(mobs.watchBodies(Set.of("minecraft:shulker")));
                if (nests) demand.add(mobs.watchBlocks(Set.of(NEST), NESTS_WIDE, NESTS_HIGH));
            }
            case HAUNTED -> {
                demand.add(mobs.watchShown(Set.of(Mobs.GLIDING)));
                demand.add(mobs.watchBodies(Set.of("minecraft:bat")));
            }
            case ICY -> { }
        }
    }

    void release() {
        demand.forEach(Subscription::close);
        demand.clear();
        watched = null;
        nestsWatched = false;
    }

    void forget() { searched.clear(); }

    boolean searched(Vec3 nest) { return watched == Biome.FOREST && searched.add(nest); }

    List<Body> visible() {
        if (demand.isEmpty()) return List.of();
        var found = new ArrayList<Body>();
        for (var item : mobs.shownItems()) {
            String name = switch (watched) {
                // Moving, it is the Rockmite itself or another head with the same skin.
                case CAVERN -> item.item().equals(MOUND) && item.glide() == 0 ? "Rockmite" : null;
                case FOREST -> item.item().equals(GREEN_BOX) ? "Hideonfloor" : null;
                case HAUNTED -> item.glide() == DUPLICO_GLIDE && !NO_DUPLICO.contains(item.item()) ? "Duplico" : null;
                case ICY -> null;
            };
            if (name != null) found.add(new Body(item.id(), name, watched == Biome.CAVERN ? "Rockmite mound" : name,
                    item.position()));
        }
        for (var body : mobs.bodies()) {
            if (watched == Biome.HAUNTED && body.type().equals("minecraft:bat"))
                found.add(new Body(body.id(), "Bloodbat", "Bloodbat", body.position()));
            if (watched == Biome.FOREST && body.type().equals("minecraft:shulker") && body.variant().equals("green"))
                found.add(new Body(body.id(), "Hideonfloor", "Hideonfloor", body.position()));
        }
        return List.copyOf(found);
    }

    /** Nests not looked into yet, by corner, nearest first. */
    List<Vec3> nests() {
        if (!nestsWatched) return List.of();
        return mobs.blocks().stream().filter(b -> b.block().equals(NEST) && b.entity().isEmpty())
                .map(b -> b.position()).filter(at -> !searched.contains(at)).toList();
    }
}
