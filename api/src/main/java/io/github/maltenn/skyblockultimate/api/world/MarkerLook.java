package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/**
 * Resolved appearance of existing markers. Only restyles or hides shapes, never adds one,
 * reveals new information or sends anything. Distances and heights are in blocks.
 * @param opacity percentage of original alpha, for everything but labels
 * @param fadeNear body fade radius
 * @param fadeFar start of fade to the distance limit
 * @param maxDistance visibility limit, zero for unlimited
 * @param beam allow existing beams
 * @param beamHeight column height, zero for sky
 * @param beamHideNear minimum beam distance
 * @param box keep, outline, filled or off
 * @param labels allow existing labels
 * @param distanceText keep, on or off
 * @param labelSize label scale multiplier
 * @param labelFar distance beyond which the text shrinks, to half its size
 * @param labelHideNear minimum label distance
 * @param throughWalls keep, always or never for depth overrides
 * @param labelOpacity percentage of original alpha, for labels
 * @param labelShadow draw a dark outline around the letters of labels
 * @param lineWidth thickness of outlines and lines, {@link #LINE_WIDTH} for the usual one
 */
@Experimental
public record MarkerLook(int opacity, int fadeNear, int fadeFar, int maxDistance, boolean beam,
        int beamHeight, int beamHideNear, String box, boolean labels, String distanceText,
        double labelSize, int labelFar, int labelHideNear, String throughWalls, int labelOpacity, boolean labelShadow,
        double lineWidth) {
    /** The usual thickness of outlines and lines. */
    public static final double LINE_WIDTH = 2.5;
    /** Preserve each feature's drawing. */
    public static final MarkerLook KEEP = new MarkerLook(100, 0, 0, 0, true, 0, 0, "keep",
            true, "keep", 1.0, 32, 0, "keep");
    /** Saved places. */
    public static final String PERSONAL = "personal";
    /** Ordered and mirrored routes. */
    public static final String ROUTE = "route";
    /** Race courses. */
    public static final String RACE = "race";
    /** Burrows and shared digs. */
    public static final String DIANA = "diana";
    /** Chat coordinates and guides. */
    public static final String SHARED = "shared";
    /** Other place markers. */
    public static final String HELPERS = "helpers";
    /** Category ids in display order. */
    public static final List<String> CATEGORIES = List.of(PERSONAL, ROUTE, RACE, DIANA, SHARED, HELPERS);

    /** The look before labels had their own opacity and outline, and lines a width. */
    public MarkerLook(int opacity, int fadeNear, int fadeFar, int maxDistance, boolean beam,
            int beamHeight, int beamHideNear, String box, boolean labels, String distanceText,
            double labelSize, int labelFar, int labelHideNear, String throughWalls) {
        this(opacity, fadeNear, fadeFar, maxDistance, beam, beamHeight, beamHideNear, box, labels, distanceText,
                labelSize, labelFar, labelHideNear, throughWalls, 100, true, LINE_WIDTH);
    }

    /** Whether this is a supported category id. */
    public static boolean category(String id) {
        return id != null && CATEGORIES.contains(id);
    }

    /** Reject invalid choices and out-of-range settings. */
    public MarkerLook {
        if (!(opacity >= 0 && opacity <= 100)) {
            throw new IllegalArgumentException("opacity");
        }
        if (!(fadeNear >= 0 && fadeNear <= 32)) {
            throw new IllegalArgumentException("fadeNear");
        }
        if (!(fadeFar >= 0 && fadeFar <= 1024)) {
            throw new IllegalArgumentException("fadeFar");
        }
        if (!(maxDistance >= 0 && maxDistance <= 1024)) {
            throw new IllegalArgumentException("maxDistance");
        }
        if (!(beamHeight >= 0 && beamHeight <= 320)) {
            throw new IllegalArgumentException("beamHeight");
        }
        if (!(beamHideNear >= 0 && beamHideNear <= 32)) {
            throw new IllegalArgumentException("beamHideNear");
        }
        if (!"keep".equals(box) && !"outline".equals(box) && !"filled".equals(box) && !"off".equals(box)) {
            throw new IllegalArgumentException("box");
        }
        if (!"keep".equals(distanceText) && !"on".equals(distanceText) && !"off".equals(distanceText)) {
            throw new IllegalArgumentException("distanceText");
        }
        if (!(labelSize >= 0.5 && labelSize <= 2)) {
            throw new IllegalArgumentException("labelSize");
        }
        if (!(labelFar >= 8 && labelFar <= 256)) {
            throw new IllegalArgumentException("labelFar");
        }
        if (!(labelHideNear >= 0 && labelHideNear <= 16)) {
            throw new IllegalArgumentException("labelHideNear");
        }
        if (!"keep".equals(throughWalls) && !"always".equals(throughWalls) && !"never".equals(throughWalls)) {
            throw new IllegalArgumentException("throughWalls");
        }
        if (!(labelOpacity >= 0 && labelOpacity <= 100)) {
            throw new IllegalArgumentException("labelOpacity");
        }
        if (!(lineWidth >= 0.5 && lineWidth <= 8)) {
            throw new IllegalArgumentException("lineWidth");
        }
    }
}
