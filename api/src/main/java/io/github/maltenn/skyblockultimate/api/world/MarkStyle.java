package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.List;

/**
 * How much a mark in the world says: an outline, one that shows through walls, and whether its name stands over it. A
 * feature declares one such choice per kind of thing it marks and hands it to {@link WorldShapes.Handle#style}. It then
 * always gives the outline and the name: what the player did not choose is left out when the mark is drawn. The
 * walkthrough of all marks ({@code /sbu marks}) lists every such setting.
 *
 * <p>The default is {@link #OUTLINE}, except for what the player must not miss or cannot tell by its look (docs/marks.md).
 */
@Experimental
public final class MarkStyle {
    /** An outline, only where the thing itself is in sight. */
    public static final String OUTLINE = "outline";
    /** The outline is seen through blocks too. */
    public static final String WALLS = "walls";
    /** Outline and name, where the thing is in sight. */
    public static final String NAME = "name";
    /** Outline and name, both through blocks. */
    public static final String BOTH = "both";

    private static final List<String> SEEN = List.of(OUTLINE, NAME);
    private static final List<String> PLACE = List.of(OUTLINE, WALLS, NAME, BOTH);

    private MarkStyle() {}

    /**
     * For anything that must not be shown through walls: mobs, players, and things the game has not told the player of
     * (docs/research/hypixel-rules.md, section 5).
     */
    public static Setting<String> seen(String id, String standard) {
        return Setting.choice(id, standard, SEEN.toArray(String[]::new)).main();
    }

    /** For a fixed public place, or one that the game or the player gave: the feature gives it through walls. */
    public static Setting<String> place(String id, String standard) {
        return Setting.choice(id, standard, PLACE.toArray(String[]::new)).main();
    }

    /** Whether a setting is such a choice. */
    public static boolean is(Setting<?> setting) {
        return setting.kind() == Setting.Kind.CHOICE && (setting.choices().equals(SEEN) || setting.choices().equals(PLACE));
    }

    /** Whether this kind of thing may show through walls at all. */
    public static boolean mayShowThroughWalls(Setting<?> setting) {
        return setting.choices().contains(WALLS);
    }

    /** The style with a name or without, through walls or not. */
    public static String of(boolean named, boolean throughWalls) {
        return named ? throughWalls ? BOTH : NAME : throughWalls ? WALLS : OUTLINE;
    }

    public static boolean named(String style) {
        return style.equals(NAME) || style.equals(BOTH);
    }

    public static boolean throughWalls(String style) {
        return style.equals(WALLS) || style.equals(BOTH);
    }
}
