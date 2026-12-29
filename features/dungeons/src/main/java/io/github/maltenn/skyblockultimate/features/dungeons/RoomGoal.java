package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;

/** A secret that is still open, in the room's own blocks and in the world. */
record RoomGoal(RoomRoute.Step step, Vec3 block) {
    String kind() { return step.kind(); }
    /** Levers only open things, so nobody is led to one for its own sake. */
    boolean lever() { return kind().equals("lever"); }
    /** Not a secret: where the way out of the room is. */
    boolean door() { return kind().equals(RoomRoute.DOOR); }
    Vec3 centre() { return block.add(.5, .5, .5); }
}
