package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.List;
import java.util.Set;

/** Trevor himself, coloured by what he offers. Reads bodies only while the player is near him. */
final class TrevorPost {
    /** NotEnoughUpdates-REPO items/TREVOR_NPC.json, island farming_1. */
    static final Vec3 PLACE = new Vec3(281, 104, -543);
    private static final String BODY = "minecraft:player";
    private static final double READ = 24;
    private static final double SHOW = 15;
    static final int READY = 0xFF9ECE6A, WAIT = 0xFF7DCFFF, HUNT = 0xFFF7768E;

    private final Mobs mobs;
    private final WorldShapes.Handle shapes;
    private Subscription need, watch;

    TrevorPost(Mobs mobs, WorldShapes.Handle shapes) {
        this.mobs = mobs;
        this.shapes = shapes;
    }

    void near(Vec3 feet) {
        boolean near = feet != null && feet.distanceTo(PLACE) <= READ;
        if (near && need == null) {
            need = mobs.need();
            watch = mobs.watchBodies(Set.of(BODY));
        } else if (!near) {
            close();
        }
    }

    void draw(boolean hunting, long wait) {
        if (need == null) return;
        BodySeen trevor = null;
        double nearest = 4;
        for (var body : mobs.bodies()) {
            double distance = body.position().distanceTo(PLACE);
            if (body.type().equals(BODY) && body.variant().equals("npc") && distance <= nearest) {
                trevor = body;
                nearest = distance;
            }
        }
        Vec3 feet = mobs.player().orElse(null);
        if (trevor == null || feet == null || trevor.position().distanceTo(feet) > SHOW) {
            shapes.set(List.of());
            return;
        }
        int color = hunting ? HUNT : wait > 0 ? WAIT : READY;
        String text = hunting ? "Hunt running" : wait > 0 ? "Ready in " + wait + "s" : "Ready";
        shapes.set(List.of(new Shape.Outline(trevor.box(), color, false, false),
                new Shape.Label(trevor.position().add(0, 2.9, 0), text, color, false, false)));
    }

    void close() {
        if (need == null) return;
        watch.close();
        need.close();
        need = watch = null;
        shapes.set(List.of());
    }
}
