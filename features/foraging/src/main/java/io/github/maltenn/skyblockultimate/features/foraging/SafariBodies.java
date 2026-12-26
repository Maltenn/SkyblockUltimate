package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.foraging.SafariCritter.Biome;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Critters the client draws without a name tag, told apart by their biome, what they look like and how they
 * move. The signs come from Skyblocker (LGPL-3.0-or-later), SafariGlowAdder.java.
 *
 * <p>Duplico is left out on purpose: Skyblocker tells it by how many ticks its display takes to move, which
 * no player can see. Finding it is the game's puzzle.
 */
final class SafariBodies {
    /** The skin of the mound a Rockmite sits in. */
    static final String MOUND = "texture:5dbaab74d1acd0abe9d04abe9928725de5d4495fcb63b647228caf6944c20800";
    private static final String GREEN_BOX = "minecraft:green_shulker_box";

    /** A shulker and its box this close are one critter. */
    private static final double ONE = 1.5;

    /** What one body is, at its feet. */
    record Body(int id, String name, String label, Vec3 position) {}

    private final Mobs mobs;
    private final List<Subscription> demand = new ArrayList<>();
    private Biome watched;

    SafariBodies(Mobs mobs) { this.mobs = mobs; }

    /** Asks only for what this biome can hold. */
    void watch(Biome biome) {
        if (biome == watched) return;
        release();
        watched = biome;
        if (biome == null) return;
        switch (biome) {
            case CAVERN -> {
                demand.add(mobs.watchShown(Set.of(MOUND)));
                demand.add(mobs.watchBodies(Set.of(ScrappyMeals.BODY)));
            }
            case FOREST -> {
                demand.add(mobs.watchShown(Set.of(GREEN_BOX)));
                demand.add(mobs.watchBodies(Set.of("minecraft:shulker")));
            }
            case HAUNTED -> demand.add(mobs.watchBodies(Set.of("minecraft:bat", SafariScene.DOOMSPIRAL)));
            case ICY -> { }
        }
    }

    void release() {
        demand.forEach(Subscription::close);
        demand.clear();
        watched = null;
    }

    List<Body> visible() {
        if (demand.isEmpty()) return List.of();
        var found = new ArrayList<Body>();
        for (var item : mobs.shownItems()) {
            String name = switch (watched) {
                // Moving, it is the Rockmite itself or another head with the same skin.
                case CAVERN -> item.item().equals(MOUND) && item.glide() == 0 ? "Rockmite" : null;
                case FOREST -> item.item().equals(GREEN_BOX) ? "Hideonfloor" : null;
                case HAUNTED, ICY -> null;
            };
            if (name != null) add(found, new Body(item.id(), name, watched == Biome.CAVERN ? "Rockmite mound" : name,
                    item.position()));
        }
        for (var body : mobs.bodies()) {
            if (watched == Biome.HAUNTED && body.type().equals("minecraft:bat"))
                found.add(new Body(body.id(), "Bloodbat", "Bloodbat", body.position()));
            if (watched == Biome.FOREST && body.type().equals("minecraft:shulker") && body.variant().equals("green"))
                add(found, new Body(body.id(), "Hideonfloor", "Hideonfloor", body.position()));
        }
        return List.copyOf(found);
    }

    private static void add(List<Body> found, Body body) {
        if (found.stream().noneMatch(other -> other.position().distanceTo(body.position()) <= ONE)) found.add(body);
    }
}
