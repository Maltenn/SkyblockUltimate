package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * What a figure is made of: boxes in parts that turn around their own pivot, as in the game's own models. All sizes are
 * in pixels, sixteen to a block. X goes to the figure's left, Y up from its feet and Z to where it looks.
 *
 * @param texture a picture in a mod's own resources, {@code modid:textures/figure/name.png}, or empty for plain colours
 * @param width of the picture in pixels
 * @param height of the picture in pixels
 * @param parts a parent stands before its children
 * @param rim thickness of a dark rim around the figure in pixels, 0 for none, so that it reads on any ground
 */
@Experimental
public record FigureModel(String texture, int width, int height, List<Part> parts, double rim) {
    private static final int MOST_BOXES = 128;

    public FigureModel {
        parts = List.copyOf(parts);
        if (!texture.isEmpty() && !texture.matches("[a-z0-9_.-]+:[a-z0-9_./-]+\\.png")) {
            throw new IllegalArgumentException("Not a picture: " + texture);
        }
        if (width < 1 || height < 1) throw new IllegalArgumentException("A picture needs a size");
        if (!(rim >= 0 && rim <= 4)) throw new IllegalArgumentException("rim is from 0 to 4: " + rim);
        Set<String> known = new HashSet<>();
        int boxes = 0;
        for (Part part : parts) {
            if (!part.parent().isEmpty() && !known.contains(part.parent())) {
                throw new IllegalArgumentException(part.name() + " stands before its parent " + part.parent());
            }
            if (!known.add(part.name())) throw new IllegalArgumentException("Twice: " + part.name());
            boxes += part.boxes().size();
        }
        if (boxes == 0 || boxes > MOST_BOXES) throw new IllegalArgumentException("1 to " + MOST_BOXES + " boxes: " + boxes);
    }

    /** Without a picture. */
    public static FigureModel plain(double rim, List<Part> parts) {
        return new FigureModel("", 1, 1, parts, rim);
    }

    /**
     * @param name how a {@link FigurePose} names it
     * @param parent the part it moves with, or empty for the figure itself
     * @param pivot the point it turns around, from the pivot of its parent
     */
    @Experimental
    public record Part(String name, String parent, Vec3 pivot, List<Cube> boxes) {
        public Part {
            if (name.isBlank()) throw new IllegalArgumentException("A part needs a name");
            Objects.requireNonNull(parent, "parent");
            Objects.requireNonNull(pivot, "pivot");
            boxes = List.copyOf(boxes);
        }
    }

    /**
     * One box.
     *
     * @param from its lowest corner, from the pivot of its part
     * @param u left edge of its place in the picture, laid out as the game lays out a model's box
     * @param v top edge of that place
     * @param argb its colour; with a picture, what the picture is tinted with
     * @param glows drawn as bright from every side and without a rim, for eyes and light
     */
    @Experimental
    public record Cube(Vec3 from, Vec3 size, int u, int v, int argb, boolean glows) {
        public Cube {
            Objects.requireNonNull(from, "from");
            if (!(size.x() >= 0 && size.y() >= 0 && size.z() >= 0)) throw new IllegalArgumentException("size: " + size);
        }

        public static Cube plain(Vec3 from, Vec3 size, int argb) {
            return new Cube(from, size, 0, 0, argb, false);
        }
    }
}
