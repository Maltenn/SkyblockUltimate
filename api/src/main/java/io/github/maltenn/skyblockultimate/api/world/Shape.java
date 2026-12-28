package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;

/**
 * Something drawn in the world. A closed set: features pick from these and {@code platform} draws
 * them (docs/architecture.md section 17). Colours are ARGB, as in the HUD.
 */
@Experimental
public sealed interface Shape {
    /**
     * A box outline, or a filled box when {@code filled}. {@code throughWalls} draws it on top of
     * blocks; never use it for a box that follows a mob (Hypixel's rules: nothing hidden is revealed).
     */
    record Outline(Box box, int argb, boolean filled, boolean throughWalls) implements Shape {
        public Outline {
            Objects.requireNonNull(box, "box");
        }
    }

    /**
     * A box that slides once from one place to another and then stays there, drawn at its exact place
     * each frame. Blocks in front always hide it.
     * @param startMillis wall clock time the slide begins
     * @param millis how long it takes, above 0
     */
    @Experimental
    record Slide(Box from, Box to, long startMillis, int millis, int argb, boolean filled) implements Shape {
        public Slide {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
            if (millis <= 0) throw new IllegalArgumentException("A slide takes time: " + millis);
        }

        /** The box at this time: fast at first, then settling. */
        public Box at(long nowMillis) {
            if (nowMillis - startMillis >= millis) return to;
            double left = 1 - Math.max(0, nowMillis - startMillis) / (double) millis;
            double done = 1 - left * left * left;
            return new Box(mix(from.min(), to.min(), done), mix(from.max(), to.max(), done));
        }

        private static Vec3 mix(Vec3 a, Vec3 b, double t) {
            return new Vec3(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t, a.z() + (b.z() - a.z()) * t);
        }
    }

    /**
     * A line between two points.
     * @param ground null for a plain line. Else it is a step of a way over the ground, a little above it, drawn the
     *     way the player chose for guide lines: walked and ready-made ground stay apart, a leap is thin
     */
    record Line(Vec3 from, Vec3 to, int argb, boolean throughWalls, WalkedPaths.Ground ground) implements Shape {
        public Line {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
        }

        public Line(Vec3 from, Vec3 to, int argb, boolean throughWalls) {
            this(from, to, argb, throughWalls, null);
        }
    }

    /**
     * A round area: a flat, lightly filled disc, or with {@code sphere} the outline of a ball.
     * Blocks in front always hide it.
     */
    record Round(Vec3 center, double radius, int argb, boolean sphere) implements Shape {
        public Round {
            Objects.requireNonNull(center, "center");
            if (!(radius > 0) || radius > 64) throw new IllegalArgumentException("radius must be above 0 and at most 64: " + radius);
        }
    }

    /** A vertical beam from {@code base} up to the sky, like a beacon's, to find a place from afar. */
    record Beam(Vec3 base, int argb) implements Shape {
        public Beam {
            Objects.requireNonNull(base, "base");
        }
    }

    /** Text that always faces the player; with {@code showDistance} the distance follows it. */
    record Label(Vec3 position, String text, int argb, boolean throughWalls, boolean showDistance) implements Shape {
        public Label {
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(text, "text");
        }

        /** A word just above a box, hidden by blocks in front. */
        public static Label over(Box box, String text, int argb) {
            Vec3 center = box.center();
            return new Label(new Vec3(center.x(), box.max().y() + .3, center.z()), text, argb, false, false);
        }
    }

    /**
     * A SkyBlock item's picture above a short text, both facing the player and the same size on screen as a
     * {@link Label}. Blocks in front always hide it.
     * @param mark the text under the picture, in the colour of {@code plain}
     * @param plain where it is, and the label shown instead while the picture is not known
     */
    @Experimental
    record Icon(String itemId, String mark, Label plain) implements Shape {
        public Icon {
            Objects.requireNonNull(itemId, "itemId");
            Objects.requireNonNull(mark, "mark");
            if (plain.throughWalls()) throw new IllegalArgumentException("an icon never shows through walls");
        }

        /** The label under the picture. */
        public Label marked() {
            return new Label(plain.position(), mark, plain.argb(), false, plain.showDistance());
        }
    }

    /**
     * Text over a moving entity, at the place it is drawn at in each frame, so it does not lag behind. Nothing is
     * drawn when the entity is gone or invisible, and blocks in front always hide it.
     * @param entityId an id the platform reported, such as {@link ReeledItem#id()}
     * @param up blocks above its feet
     */
    @Experimental
    record Tag(int entityId, double up, String text, int argb) implements Shape {
        public Tag {
            Objects.requireNonNull(text, "text");
        }
    }

    /**
     * A small bar that always faces the player, in the mod's own look, with an optional short text at
     * its right end. For a mob in plain sight: blocks in front always hide it.
     * @param fill how much of it is full, 0 to 1
     * @param argb colour of the full part and the text
     * @param marked larger, with an outline in the accent colour, for the one that matters now
     */
    @Experimental
    record Bar(Vec3 position, double fill, int argb, String text, boolean marked) implements Shape {
        public Bar {
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(text, "text");
            if (!(fill >= 0 && fill <= 1)) throw new IllegalArgumentException("fill is from 0 to 1: " + fill);
        }
    }

    /**
     * The path of something thrown from the eyes, worked out again every frame so it stays with the
     * crosshair while the player turns. {@code drops} holds how far the path has fallen after 0, 1, 2…
     * blocks along the look; it is drawn from block 2 up to {@code reach}. Blocks in front hide it.
     */
    record Arc(List<Double> drops, double reach, int argb) implements Shape {
        public Arc {
            drops = List.copyOf(drops);
            if (drops.size() < 2 || drops.size() > 129) throw new IllegalArgumentException("2 to 129 drops");
            if (!(reach >= 0) || reach > drops.size() - 1) throw new IllegalArgumentException("reach outside the drops: " + reach);
        }

        /** The fall after {@code along} blocks, between the two nearest entries. */
        public double drop(double along) {
            double at = Math.clamp(along, 0, drops.size() - 1);
            int i = Math.min((int) at, drops.size() - 2);
            return drops.get(i) + (drops.get(i + 1) - drops.get(i)) * (at - i);
        }
    }

    /**
     * A line from just ahead of the player's body, at chest height, towards a point. The near end is worked out
     * again every frame, so it does not lag behind at speed or on a mount.
     * @param level the far end keeps the near end's height, for a target whose height is not known
     * @param ground null for a plain line, else what the ground up to {@code to} is made of, as for a {@link Line}
     */
    @Experimental
    record Guide(Vec3 to, boolean level, int argb, boolean throughWalls, WalkedPaths.Ground ground) implements Shape {
        public Guide {
            Objects.requireNonNull(to, "to");
        }

        public Guide(Vec3 to, boolean level, int argb, boolean throughWalls) {
            this(to, level, argb, throughWalls, null);
        }

        /** The near end for a player at {@code feet}: clear of the crosshair, and never past a close target. */
        public Vec3 start(Vec3 feet) {
            double dx = to.x() - feet.x(), dz = to.z() - feet.z();
            double horizontal = Math.hypot(dx, dz);
            double fraction = horizontal <= 3 ? .5 : 1.5 / horizontal;
            return feet.add(dx * fraction, 1, dz * fraction);
        }

        public Vec3 end(Vec3 feet) {
            return level ? new Vec3(to.x(), feet.y() + 1, to.z()) : to;
        }
    }

    /** A flat, evenly filled piece without an edge, seen from both sides. Corners in order around it.
     * Blocks in front always hide it. */
    @Experimental
    record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb) implements Shape {
        public Quad {
            Objects.requireNonNull(a, "a");
            Objects.requireNonNull(b, "b");
            Objects.requireNonNull(c, "c");
            Objects.requireNonNull(d, "d");
        }
    }

    /**
     * See-through copies of one block, in the game's own texture, with thin edges. Where the game cannot draw
     * the block the boxes are filled instead. Blocks in front always hide it.
     * @param state the block as in a command, {@code minecraft:oak_stairs[facing=east]}; "" for boxes only
     * @param corners integer block corners
     * @param opacity how solid the texture looks, 0 to 1
     * @param boxes the block's parts inside its cell, 0 to 1 on each axis
     * @param argb the edges, and the filling when there is no texture
     */
    @Experimental
    record Ghost(String state, List<Vec3> corners, double opacity, List<Box> boxes, int argb) implements Shape {
        public Ghost {
            Objects.requireNonNull(state, "state");
            corners = List.copyOf(corners);
            boxes = List.copyOf(boxes);
            if (!(opacity >= 0 && opacity <= 1)) throw new IllegalArgumentException("opacity is from 0 to 1: " + opacity);
        }
    }

    /**
     * See-through copies of one player head, as it looks standing on the ground, with a thin edge. Until its
     * skin has loaded, or where the game cannot draw it, the box is filled instead. Blocks in front always hide it.
     * @param texture the skin's hash, as in {@link HeadStand#texture()}
     * @param corners the corners of the blocks they stand in; half a block more puts one between two
     * @param opacity how solid it looks, 0 to 1
     * @param argb the edge, and the filling when there is no picture
     */
    @Experimental
    record GhostHead(String texture, List<Vec3> corners, double opacity, int argb) implements Shape {
        /** The head inside its block. */
        public static final Box HEAD = new Box(new Vec3(.25, 0, .25), new Vec3(.75, .5, .75));

        public GhostHead {
            if (!texture.matches("[0-9a-f]{32,64}")) throw new IllegalArgumentException("Not a skin hash: " + texture);
            corners = List.copyOf(corners);
            if (!(opacity >= 0 && opacity <= 1)) throw new IllegalArgumentException("opacity is from 0 to 1: " + opacity);
        }
    }

    /** A line from the crosshair to a point, following the view every frame. Blocks in front hide it. */
    record Lead(Vec3 to, int argb) implements Shape {
        public Lead {
            Objects.requireNonNull(to, "to");
        }
    }
}
